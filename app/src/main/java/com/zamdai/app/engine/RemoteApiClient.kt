package com.zamdai.app.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.zamdai.app.data.local.ChatAttachment
import com.zamdai.app.data.local.RemoteProviderEntity
import com.zamdai.app.data.local.RemoteProviderType
import com.zamdai.app.data.preferences.GenerationSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.URI
import java.util.UUID
import java.util.concurrent.TimeUnit

data class ProviderChatMessage(
    val role: String, // "user" or "assistant"
    val content: String,
    val attachments: List<ChatAttachment> = emptyList(),
)

data class ProviderTestResult(
    val ok: Boolean,
    val message: String,
    val latencyMs: Long,
    val discoveredModels: List<String>,
)

data class GeneratedImageResult(
    val filePath: String,
    val width: Int,
    val height: Int,
    val revisedPrompt: String?,
)

/**
 * Multi-provider streaming HTTP/SSE client supporting:
 * - Anthropic Messages API (Claude)
 * - OpenAI-compatible APIs (OpenAI, OpenRouter, Groq, Ollama, LM Studio, Custom)
 * - Google Gemini REST API (user's own API key)
 * - OpenAI-compatible Image Generation (/images/generations)
 */
class RemoteApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun validateBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        val uri = runCatching { URI(trimmed) }.getOrNull()
        val scheme = uri?.scheme?.lowercase()
        if ((scheme != "http" && scheme != "https") || uri.host.isNullOrBlank()) {
            throw IllegalArgumentException("Base URL must start with http:// or https:// and include a host.")
        }
        return trimmed
    }

    suspend fun testConnection(
        provider: RemoteProviderEntity,
        apiKey: String?,
    ): ProviderTestResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        try {
            val baseUrl = validateBaseUrl(provider.baseUrl)
            val type = RemoteProviderType.entries.firstOrNull { it.name == provider.providerType }
                ?: RemoteProviderType.OPENAI_COMPATIBLE

            val request = when (type) {
                RemoteProviderType.ANTHROPIC -> {
                    val key = apiKey?.trim().orEmpty()
                    if (key.isEmpty()) {
                        return@withContext ProviderTestResult(
                            ok = false,
                            message = "Enter your Anthropic API key first.",
                            latencyMs = 0L,
                            discoveredModels = emptyList(),
                        )
                    }
                    Request.Builder()
                        .url("$baseUrl/v1/models")
                        .header("x-api-key", key)
                        .header("anthropic-version", "2023-06-01")
                        .get()
                        .build()
                }
                RemoteProviderType.GEMINI -> {
                    val key = apiKey?.trim().orEmpty()
                    if (key.isEmpty()) {
                        return@withContext ProviderTestResult(
                            ok = false,
                            message = "Enter your Gemini API key first.",
                            latencyMs = 0L,
                            discoveredModels = emptyList(),
                        )
                    }
                    Request.Builder()
                        .url("$baseUrl/models")
                        .header("x-goog-api-key", key)
                        .get()
                        .build()
                }
                else -> {
                    val req = Request.Builder()
                        .url("$baseUrl/models")
                        .get()
                    if (!apiKey.isNullOrBlank()) {
                        req.header("Authorization", "Bearer ${apiKey.trim()}")
                    }
                    req.build()
                }
            }

            client.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - startMs
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detail = extractErrorMessage(bodyStr).ifBlank { "HTTP ${response.code}" }
                    return@withContext ProviderTestResult(
                        ok = false,
                        message = detail,
                        latencyMs = latency,
                        discoveredModels = emptyList(),
                    )
                }
                val models = parseDiscoveredModels(type, bodyStr)
                val summary = if (models.isNotEmpty()) {
                    "Connected · ${models.size} models available (${latency}ms)"
                } else {
                    "Connected (${latency}ms)"
                }
                ProviderTestResult(
                    ok = true,
                    message = summary,
                    latencyMs = latency,
                    discoveredModels = models.ifEmpty { listOf(provider.defaultModel) },
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ProviderTestResult(
                ok = false,
                message = e.localizedMessage ?: "Connection failed.",
                latencyMs = System.currentTimeMillis() - startMs,
                discoveredModels = emptyList(),
            )
        }
    }

    fun streamChat(
        provider: RemoteProviderEntity,
        apiKey: String?,
        modelName: String,
        systemPrompt: String,
        messages: List<ProviderChatMessage>,
        settings: GenerationSettings,
    ): Flow<InferenceEvent> = flow {
        val baseUrl = validateBaseUrl(provider.baseUrl)
        val type = RemoteProviderType.entries.firstOrNull { it.name == provider.providerType }
            ?: RemoteProviderType.OPENAI_COMPATIBLE

        when (type) {
            RemoteProviderType.ANTHROPIC -> streamAnthropic(
                baseUrl = baseUrl,
                apiKey = apiKey,
                modelName = modelName,
                systemPrompt = systemPrompt,
                messages = messages,
                settings = settings,
                emitEvent = { emit(it) },
            )
            RemoteProviderType.GEMINI -> streamGemini(
                baseUrl = baseUrl,
                apiKey = apiKey,
                modelName = modelName,
                systemPrompt = systemPrompt,
                messages = messages,
                settings = settings,
                emitEvent = { emit(it) },
            )
            else -> streamOpenAiCompatible(
                baseUrl = baseUrl,
                apiKey = apiKey,
                modelName = modelName,
                systemPrompt = systemPrompt,
                messages = messages,
                settings = settings,
                emitEvent = { emit(it) },
            )
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun streamAnthropic(
        baseUrl: String,
        apiKey: String?,
        modelName: String,
        systemPrompt: String,
        messages: List<ProviderChatMessage>,
        settings: GenerationSettings,
        emitEvent: suspend (InferenceEvent) -> Unit,
    ) {
        val key = apiKey?.trim().orEmpty()
        if (key.isEmpty()) throw IllegalStateException("Anthropic API key is missing. Add it in Models → API Providers.")

        val payload = JSONObject().apply {
            put("model", modelName)
            put("max_tokens", settings.maxTokens.coerceIn(256, 8192))
            put("temperature", settings.temperature.toDouble().coerceIn(0.0, 1.0))
            put("stream", true)
            if (systemPrompt.isNotBlank()) {
                put("system", systemPrompt)
            }
            val msgArray = JSONArray()
            messages.forEach { msg ->
                val obj = JSONObject()
                obj.put("role", if (msg.role == "assistant") "assistant" else "user")
                val imageAttachments = msg.attachments.filter { it.isImage }
                if (imageAttachments.isEmpty()) {
                    obj.put("content", buildTextWithDocAttachments(msg))
                } else {
                    val blocks = JSONArray()
                    imageAttachments.forEach { att ->
                        encodeImageBase64(att.localPath)?.let { (mime, b64) ->
                            blocks.put(
                                JSONObject().apply {
                                    put("type", "image")
                                    put(
                                        "source",
                                        JSONObject().apply {
                                            put("type", "base64")
                                            put("media_type", mime)
                                            put("data", b64)
                                        },
                                    )
                                },
                            )
                        }
                    }
                    blocks.put(
                        JSONObject().apply {
                            put("type", "text")
                            put("text", buildTextWithDocAttachments(msg).ifBlank { "Describe this image." })
                        },
                    )
                    obj.put("content", blocks)
                }
                msgArray.put(obj)
            }
            put("messages", msgArray)
        }

        val request = Request.Builder()
            .url("$baseUrl/v1/messages")
            .header("x-api-key", key)
            .header("anthropic-version", "2023-06-01")
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val startNs = System.nanoTime()
        var chunks = 0
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty()
                throw IllegalStateException(extractErrorMessage(errBody).ifBlank { "Anthropic error HTTP ${response.code}" })
            }
            val stream = response.body?.byteStream() ?: throw IllegalStateException("Empty SSE stream.")
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data.isEmpty() || data == "[DONE]") continue
                    val json = runCatching { JSONObject(data) }.getOrNull() ?: continue
                    when (json.optString("type")) {
                        "content_block_delta" -> {
                            val delta = json.optJSONObject("delta") ?: continue
                            when (delta.optString("type")) {
                                "text_delta" -> {
                                    val text = delta.optString("text")
                                    if (text.isNotEmpty()) {
                                        chunks++
                                        emitEvent(InferenceEvent.TextDelta(text))
                                    }
                                }
                                "thinking_delta" -> {
                                    val thinking = delta.optString("thinking")
                                    if (thinking.isNotEmpty()) {
                                        emitEvent(InferenceEvent.ThinkingDelta(thinking))
                                    }
                                }
                            }
                        }
                        "error" -> {
                            val err = json.optJSONObject("error")?.optString("message") ?: "Anthropic stream error"
                            throw IllegalStateException(err)
                        }
                    }
                }
            }
        }
        val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
        emitEvent(InferenceEvent.Completed(tokensPerSec = (chunks / elapsedSec).toFloat()))
    }

    private suspend fun streamOpenAiCompatible(
        baseUrl: String,
        apiKey: String?,
        modelName: String,
        systemPrompt: String,
        messages: List<ProviderChatMessage>,
        settings: GenerationSettings,
        emitEvent: suspend (InferenceEvent) -> Unit,
    ) {
        val msgArray = JSONArray()
        if (systemPrompt.isNotBlank()) {
            msgArray.put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                },
            )
        }
        messages.forEach { msg ->
            val obj = JSONObject()
            obj.put("role", if (msg.role == "assistant") "assistant" else "user")
            val imageAttachments = msg.attachments.filter { it.isImage }
            if (imageAttachments.isEmpty()) {
                obj.put("content", buildTextWithDocAttachments(msg))
            } else {
                val parts = JSONArray()
                parts.put(
                    JSONObject().apply {
                        put("type", "text")
                        put("text", buildTextWithDocAttachments(msg).ifBlank { "Describe this image." })
                    },
                )
                imageAttachments.forEach { att ->
                    encodeImageBase64(att.localPath)?.let { (mime, b64) ->
                        parts.put(
                            JSONObject().apply {
                                put("type", "image_url")
                                put("image_url", JSONObject().put("url", "data:$mime;base64,$b64"))
                            },
                        )
                    }
                }
                obj.put("content", parts)
            }
            msgArray.put(obj)
        }

        val payload = JSONObject().apply {
            put("model", modelName)
            put("messages", msgArray)
            put("stream", true)
            put("temperature", settings.temperature.toDouble().coerceIn(0.0, 2.0))
            put("top_p", settings.topP.toDouble().coerceIn(0.05, 1.0))
            put("max_tokens", settings.maxTokens.coerceIn(256, 8192))
        }

        val reqBuilder = Request.Builder()
            .url("$baseUrl/chat/completions")
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(jsonMediaType))
        if (!apiKey.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
        }

        val startNs = System.nanoTime()
        var chunks = 0
        val thinkParser = ThinkTagParser()
        client.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty()
                throw IllegalStateException(extractErrorMessage(errBody).ifBlank { "API error HTTP ${response.code}" })
            }
            val stream = response.body?.byteStream() ?: throw IllegalStateException("Empty SSE stream.")
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data.isEmpty() || data == "[DONE]") continue
                    val json = runCatching { JSONObject(data) }.getOrNull() ?: continue
                    val choices = json.optJSONArray("choices") ?: continue
                    if (choices.length() == 0) continue
                    val delta = choices.optJSONObject(0)?.optJSONObject("delta") ?: continue

                    val reasoning = delta.optString("reasoning_content")
                        .ifEmpty { delta.optString("reasoning") }
                    if (reasoning.isNotEmpty()) {
                        emitEvent(InferenceEvent.ThinkingDelta(reasoning))
                    }
                    val text = delta.optString("content")
                    if (text.isNotEmpty()) {
                        chunks++
                        thinkParser.feed(text).forEach { emitEvent(it) }
                    }
                }
            }
        }
        thinkParser.flush().forEach { emitEvent(it) }
        val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
        emitEvent(InferenceEvent.Completed(tokensPerSec = (chunks / elapsedSec).toFloat()))
    }

    private suspend fun streamGemini(
        baseUrl: String,
        apiKey: String?,
        modelName: String,
        systemPrompt: String,
        messages: List<ProviderChatMessage>,
        settings: GenerationSettings,
        emitEvent: suspend (InferenceEvent) -> Unit,
    ) {
        val key = apiKey?.trim().orEmpty()
        if (key.isEmpty()) throw IllegalStateException("Gemini API key is missing. Add it in Models → API Providers.")

        val contents = JSONArray()
        messages.forEach { msg ->
            val parts = JSONArray()
            val textBody = buildTextWithDocAttachments(msg)
            if (textBody.isNotBlank()) {
                parts.put(JSONObject().put("text", textBody))
            }
            msg.attachments.filter { it.isImage }.forEach { att ->
                encodeImageBase64(att.localPath)?.let { (mime, b64) ->
                    parts.put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject().apply {
                                put("mime_type", mime)
                                put("data", b64)
                            },
                        ),
                    )
                }
            }
            if (parts.length() > 0) {
                contents.put(
                    JSONObject().apply {
                        put("role", if (msg.role == "assistant") "model" else "user")
                        put("parts", parts)
                    },
                )
            }
        }

        val payload = JSONObject().apply {
            if (systemPrompt.isNotBlank()) {
                put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))),
                )
            }
            put("contents", contents)
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", settings.temperature.toDouble().coerceIn(0.0, 2.0))
                    put("topP", settings.topP.toDouble().coerceIn(0.05, 1.0))
                    put("maxOutputTokens", settings.maxTokens.coerceIn(256, 8192))
                },
            )
        }

        val cleanModel = modelName.removePrefix("models/")
        val request = Request.Builder()
            .url("$baseUrl/models/$cleanModel:streamGenerateContent?alt=sse")
            .header("x-goog-api-key", key)
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val startNs = System.nanoTime()
        var chunks = 0
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string().orEmpty()
                throw IllegalStateException(extractErrorMessage(errBody).ifBlank { "Gemini error HTTP ${response.code}" })
            }
            val stream = response.body?.byteStream() ?: throw IllegalStateException("Empty SSE stream.")
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data.isEmpty() || data == "[DONE]") continue
                    val json = runCatching { JSONObject(data) }.getOrNull() ?: continue
                    val candidates = json.optJSONArray("candidates") ?: continue
                    val parts = candidates.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts") ?: continue
                    for (i in 0 until parts.length()) {
                        val part = parts.optJSONObject(i) ?: continue
                        val text = part.optString("text")
                        if (text.isNotEmpty()) {
                            if (part.optBoolean("thought", false)) {
                                emitEvent(InferenceEvent.ThinkingDelta(text))
                            } else {
                                chunks++
                                emitEvent(InferenceEvent.TextDelta(text))
                            }
                        }
                    }
                }
            }
        }
        val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
        emitEvent(InferenceEvent.Completed(tokensPerSec = (chunks / elapsedSec).toFloat()))
    }

    suspend fun generateImage(
        provider: RemoteProviderEntity,
        apiKey: String?,
        prompt: String,
        galleryDir: File,
    ): GeneratedImageResult = withContext(Dispatchers.IO) {
        val baseUrl = validateBaseUrl(provider.baseUrl)
        val payload = JSONObject().apply {
            put("model", provider.imageModel.ifBlank { "gpt-image-1" })
            put("prompt", prompt)
            put("n", 1)
            put("size", "1024x1024")
            put("response_format", "b64_json")
        }

        val reqBuilder = Request.Builder()
            .url("$baseUrl/images/generations")
            .post(payload.toString().toRequestBody(jsonMediaType))
        if (!apiKey.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
        }

        client.newCall(reqBuilder.build()).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException(
                    extractErrorMessage(bodyStr).ifBlank { "Image generation failed (HTTP ${response.code})" },
                )
            }
            val root = JSONObject(bodyStr)
            val dataObj = root.optJSONArray("data")?.optJSONObject(0)
                ?: throw IllegalStateException("Provider returned no image data.")
            val b64 = dataObj.optString("b64_json")
            val imageUrl = dataObj.optString("url")
            val revised = dataObj.optString("revised_prompt").ifBlank { null }

            val bytes: ByteArray = when {
                b64.isNotBlank() -> Base64.decode(b64, Base64.DEFAULT)
                imageUrl.isNotBlank() -> {
                    val imgReq = Request.Builder().url(imageUrl).get().build()
                    client.newCall(imgReq).execute().use { imgRes ->
                        if (!imgRes.isSuccessful) throw IllegalStateException("Failed to fetch generated image.")
                        imgRes.body?.bytes() ?: throw IllegalStateException("Empty image payload.")
                    }
                }
                else -> throw IllegalStateException("Unsupported image payload returned by provider.")
            }

            galleryDir.mkdirs()
            val outFile = File(galleryDir, "img_${UUID.randomUUID()}.png")
            FileOutputStream(outFile).use { it.write(bytes) }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(outFile.absolutePath, bounds)
            GeneratedImageResult(
                filePath = outFile.absolutePath,
                width = bounds.outWidth.takeIf { it > 0 } ?: 1024,
                height = bounds.outHeight.takeIf { it > 0 } ?: 1024,
                revisedPrompt = revised,
            )
        }
    }

    private fun buildTextWithDocAttachments(msg: ProviderChatMessage): String {
        val docs = msg.attachments.filter { !it.isImage && !it.extractedText.isNullOrBlank() }
        if (docs.isEmpty()) return msg.content
        val sb = StringBuilder()
        docs.forEach { doc ->
            sb.append("[Attached document: ${doc.name}]\n")
            sb.append(doc.extractedText?.take(12_000))
            sb.append("\n[End of ${doc.name}]\n\n")
        }
        sb.append(msg.content)
        return sb.toString()
    }

    private fun encodeImageBase64(localPath: String): Pair<String, String>? {
        val file = File(localPath)
        if (!file.exists()) return null
        return runCatching {
            val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            val maxDim = 1280
            val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
                val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                bitmap
            }
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            "image/jpeg" to Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }.getOrNull()
    }

    private fun parseDiscoveredModels(type: RemoteProviderType, body: String): List<String> {
        return runCatching {
            val root = JSONObject(body)
            when (type) {
                RemoteProviderType.GEMINI -> {
                    val arr = root.optJSONArray("models") ?: return@runCatching emptyList()
                    (0 until arr.length()).mapNotNull { i ->
                        val name = arr.optJSONObject(i)?.optString("name")?.removePrefix("models/")
                        name?.takeIf { it.isNotBlank() && it.contains("gemini", ignoreCase = true) }
                    }.take(30)
                }
                else -> {
                    val arr = root.optJSONArray("data") ?: return@runCatching emptyList()
                    (0 until arr.length()).mapNotNull { i ->
                        arr.optJSONObject(i)?.optString("id")?.takeIf { it.isNotBlank() }
                    }.take(40)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun extractErrorMessage(raw: String): String {
        if (raw.isBlank()) return ""
        return runCatching {
            val obj = JSONObject(raw)
            obj.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
                ?: raw.take(180)
        }.getOrDefault(raw.take(180))
    }
}
