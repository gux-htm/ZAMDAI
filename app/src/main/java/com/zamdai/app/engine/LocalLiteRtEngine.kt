package com.zamdai.app.engine

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.zamdai.app.data.local.LocalModelEntity
import com.zamdai.app.data.preferences.GenerationSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

sealed interface LocalEngineStatus {
    data object Idle : LocalEngineStatus
    data class Loading(val modelId: String, val modelName: String, val backendLabel: String) : LocalEngineStatus
    data class Ready(
        val modelId: String,
        val modelName: String,
        val modelPath: String,
        val backendLabel: String,
    ) : LocalEngineStatus
    data class Error(val modelId: String?, val message: String) : LocalEngineStatus
}

/**
 * Application-scoped LiteRT-LM engine manager for running downloaded open-source .litertlm models
 * completely on-device (GPU with automatic CPU fallback) on a dedicated single-thread executor.
 */
class LocalLiteRtEngine(private val context: Context) {

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "zamdai-litert-thread").apply { isDaemon = true }
    }
    private val dispatcher = executor.asCoroutineDispatcher()
    private val engineScope = CoroutineScope(SupervisorJob() + dispatcher)
    private val mutex = Mutex()

    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var loadedModelId: String? = null
    private var loadedSystemPrompt: String? = null
    @Volatile private var isGenerating: Boolean = false

    private val _status = MutableStateFlow<LocalEngineStatus>(LocalEngineStatus.Idle)
    val status: StateFlow<LocalEngineStatus> = _status.asStateFlow()

    private fun resolveCacheDir(): String? {
        val dir = File(context.cacheDir, "litert-cache")
        if (!dir.isDirectory && !dir.mkdirs()) return null
        return if (dir.canWrite()) dir.absolutePath else null
    }

    suspend fun loadModel(
        model: LocalModelEntity,
        settings: GenerationSettings,
    ): Result<Unit> = withContext(dispatcher) {
        mutex.withLock {
            val file = File(model.localPath)
            if (!file.exists() || file.length() == 0L) {
                val msg = "Model file not found on device. Please download ${model.name} first."
                _status.value = LocalEngineStatus.Error(model.id, msg)
                return@withContext Result.failure(IllegalStateException(msg))
            }

            if (loadedModelId == model.id && engine != null) {
                return@withContext Result.success(Unit)
            }

            releaseInternal()

            val backendsToTry: List<Pair<Backend, String>> = if (settings.preferGpuBackend) {
                listOf(Backend.GPU() to "GPU", Backend.CPU() to "CPU")
            } else {
                listOf(Backend.CPU() to "CPU")
            }

            var lastError: Throwable? = null
            for ((backend, label) in backendsToTry) {
                _status.value = LocalEngineStatus.Loading(model.id, model.name, label)
                var candidateEngine: Engine? = null
                try {
                    val config = EngineConfig(
                        modelPath = file.absolutePath,
                        backend = backend,
                        cacheDir = resolveCacheDir(),
                        maxNumTokens = settings.contextTokens.coerceIn(1024, model.maxContextTokens),
                    )
                    candidateEngine = Engine(config).also { it.initialize() }
                    engine = candidateEngine
                    loadedModelId = model.id
                    loadedSystemPrompt = null
                    _status.value = LocalEngineStatus.Ready(
                        modelId = model.id,
                        modelName = model.name,
                        modelPath = file.absolutePath,
                        backendLabel = label,
                    )
                    Log.i(TAG, "Loaded LiteRT-LM model ${model.name} on $label")
                    return@withContext Result.success(Unit)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Log.w(TAG, "Failed to load ${model.name} on $label: ${e.message}", e)
                    lastError = e
                    // Never close an engine whose initialize() failed per LiteRT-LM contract
                    candidateEngine = null
                }
            }

            val errMessage = lastError?.localizedMessage
                ?: "Unable to initialize ${model.name} on this device."
            _status.value = LocalEngineStatus.Error(model.id, errMessage)
            Result.failure(lastError ?: IllegalStateException(errMessage))
        }
    }

    fun streamPrompt(
        prompt: String,
        systemPrompt: String,
        settings: GenerationSettings,
        resetConversation: Boolean = false,
    ): Flow<InferenceEvent> = flow {
        val startNs = System.nanoTime()
        var chunkCount = 0
        mutex.withLock {
            val activeEngine = engine
                ?: throw IllegalStateException("No on-device model is currently loaded.")
            if (resetConversation || conversation == null || loadedSystemPrompt != systemPrompt) {
                conversation?.close()
                conversation = activeEngine.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(systemPrompt.ifBlank { "You are a helpful private AI assistant." }),
                        samplerConfig = SamplerConfig(
                            topK = settings.topK.coerceIn(1, 100),
                            topP = settings.topP.toDouble().coerceIn(0.05, 1.0),
                            temperature = settings.temperature.toDouble().coerceIn(0.0, 2.0),
                        ),
                    ),
                )
                loadedSystemPrompt = systemPrompt
            }
        }

        val activeConversation = conversation
            ?: throw IllegalStateException("Unable to start LiteRT-LM conversation.")

        isGenerating = true
        try {
            val thinkState = ThinkTagParser()
            activeConversation.sendMessageAsync(prompt).collect { message ->
                val text = message.toString()
                if (text.isNotEmpty()) {
                    chunkCount++
                    thinkState.feed(text).forEach { event -> emit(event) }
                }
            }
            thinkState.flush().forEach { event -> emit(event) }
            val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
            emit(InferenceEvent.Completed(tokensPerSec = (chunkCount / elapsedSec).toFloat()))
        } catch (e: CancellationException) {
            runCatching { activeConversation.cancelProcess() }
            throw e
        } finally {
            isGenerating = false
        }
    }.flowOn(dispatcher)

    fun cancelActiveGeneration() {
        runCatching { conversation?.cancelProcess() }
    }

    suspend fun resetSession() = withContext(dispatcher) {
        mutex.withLock {
            while (isGenerating) {
                runCatching { conversation?.cancelProcess() }
                delay(80)
            }
            conversation?.close()
            conversation = null
            loadedSystemPrompt = null
        }
    }

    suspend fun unload() = withContext(dispatcher) {
        mutex.withLock {
            releaseInternal()
        }
    }

    private suspend fun releaseInternal() {
        while (isGenerating) {
            runCatching { conversation?.cancelProcess() }
            delay(80)
        }
        runCatching { conversation?.close() }
        conversation = null
        runCatching { engine?.close() }
        engine = null
        loadedModelId = null
        loadedSystemPrompt = null
        _status.value = LocalEngineStatus.Idle
    }

    companion object {
        private const val TAG = "LocalLiteRtEngine"
    }
}

/**
 * Splits inline `<think>...</think>` blocks emitted by open-source reasoning models (e.g. Qwen3)
 * into separate thinking vs. visible text stream events.
 */
internal class ThinkTagParser {
    private val buffer = StringBuilder()
    private var inThink = false

    fun feed(chunk: String): List<InferenceEvent> {
        buffer.append(chunk)
        val events = mutableListOf<InferenceEvent>()
        while (true) {
            if (!inThink) {
                val openIdx = buffer.indexOf("<think>")
                if (openIdx >= 0) {
                    if (openIdx > 0) {
                        events += InferenceEvent.TextDelta(buffer.substring(0, openIdx))
                    }
                    buffer.delete(0, openIdx + "<think>".length)
                    inThink = true
                } else {
                    val safeLen = (buffer.length - "<think>".length).coerceAtLeast(0)
                    if (safeLen > 0) {
                        events += InferenceEvent.TextDelta(buffer.substring(0, safeLen))
                        buffer.delete(0, safeLen)
                    }
                    break
                }
            } else {
                val closeIdx = buffer.indexOf("</think>")
                if (closeIdx >= 0) {
                    if (closeIdx > 0) {
                        events += InferenceEvent.ThinkingDelta(buffer.substring(0, closeIdx))
                    }
                    buffer.delete(0, closeIdx + "</think>".length)
                    inThink = false
                } else {
                    val safeLen = (buffer.length - "</think>".length).coerceAtLeast(0)
                    if (safeLen > 0) {
                        events += InferenceEvent.ThinkingDelta(buffer.substring(0, safeLen))
                        buffer.delete(0, safeLen)
                    }
                    break
                }
            }
        }
        return events
    }

    fun flush(): List<InferenceEvent> {
        if (buffer.isEmpty()) return emptyList()
        val remaining = buffer.toString()
        buffer.setLength(0)
        return listOf(
            if (inThink) InferenceEvent.ThinkingDelta(remaining)
            else InferenceEvent.TextDelta(remaining),
        )
    }
}
