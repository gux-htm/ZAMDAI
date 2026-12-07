package com.zamdai.app.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zamdai.app.AppContainer
import com.zamdai.app.data.local.ChatAttachment
import com.zamdai.app.data.local.ConversationEntity
import com.zamdai.app.data.local.GalleryMediaEntity
import com.zamdai.app.data.local.KnowledgeDocumentEntity
import com.zamdai.app.data.local.LocalModelEntity
import com.zamdai.app.data.local.MessageEntity
import com.zamdai.app.data.local.ProjectEntity
import com.zamdai.app.data.local.RemoteProviderEntity
import com.zamdai.app.data.preferences.ActiveModelMode
import com.zamdai.app.data.preferences.ActiveModelSelection
import com.zamdai.app.data.preferences.GenerationSettings
import com.zamdai.app.engine.InferenceEvent
import com.zamdai.app.engine.LocalEngineStatus
import com.zamdai.app.engine.ProviderChatMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class StreamingMessageState(
    val isActive: Boolean = false,
    val isGeneratingImage: Boolean = false,
    val text: String = "",
    val thinking: String = "",
    val modelLabel: String = "",
    val error: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(private val container: AppContainer) : ViewModel() {

    private val repository = container.repository
    private val router = container.inferenceRouter
    private val extractor = container.documentExtractor

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _activeProjectId = MutableStateFlow<String?>(null)
    val activeProjectId: StateFlow<String?> = _activeProjectId.asStateFlow()

    private val _pendingAttachments = MutableStateFlow<List<ChatAttachment>>(emptyList())
    val pendingAttachments: StateFlow<List<ChatAttachment>> = _pendingAttachments.asStateFlow()

    private val _isImageMode = MutableStateFlow(false)
    val isImageMode: StateFlow<Boolean> = _isImageMode.asStateFlow()

    private val _streaming = MutableStateFlow(StreamingMessageState())
    val streaming: StateFlow<StreamingMessageState> = _streaming.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var activeJob: Job? = null

    val conversations: StateFlow<List<ConversationEntity>> = repository.conversations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projects: StateFlow<List<ProjectEntity>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localModels: StateFlow<List<LocalModelEntity>> = repository.localModels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val remoteProviders: StateFlow<List<RemoteProviderEntity>> = repository.remoteProviders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeModelSelection: StateFlow<ActiveModelSelection> = repository.preferences.activeModelSelection
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ActiveModelSelection())

    val generationSettings: StateFlow<GenerationSettings> = repository.preferences.generationSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GenerationSettings())

    val localEngineStatus: StateFlow<LocalEngineStatus> = router.localEngine.status

    val activeConversation: StateFlow<ConversationEntity?> = _activeConversationId
        .flatMapLatest { id -> if (id == null) flowOf(null) else repository.observeConversation(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val messages: StateFlow<List<MessageEntity>> = _activeConversationId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeMessages(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProject: StateFlow<ProjectEntity?> = _activeProjectId
        .flatMapLatest { id -> if (id == null) flowOf(null) else repository.observeProject(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeProjectDocs: StateFlow<List<KnowledgeDocumentEntity>> = _activeProjectId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeProjectDocuments(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun startNewChat(projectId: String? = null) {
        stopGeneration()
        _activeConversationId.value = null
        _activeProjectId.value = projectId
        _pendingAttachments.value = emptyList()
        _streaming.value = StreamingMessageState()
        viewModelScope.launch {
            router.localEngine.resetSession()
        }
    }

    fun openConversation(conversation: ConversationEntity) {
        stopGeneration()
        _activeConversationId.value = conversation.id
        _activeProjectId.value = conversation.projectId
        _pendingAttachments.value = emptyList()
        _streaming.value = StreamingMessageState()
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == conversationId) {
                startNewChat()
            }
            repository.deleteConversation(conversationId)
        }
    }

    fun togglePin(conversation: ConversationEntity) {
        viewModelScope.launch {
            repository.togglePinConversation(conversation.id, !conversation.isPinned)
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            repository.updateConversationTitle(conversationId, newTitle)
        }
    }

    fun toggleImageMode(enabled: Boolean) {
        _isImageMode.value = enabled
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun attachImage(uri: Uri) {
        viewModelScope.launch {
            extractor.copyImageAttachment(uri, repository.attachmentsDir)
                .onSuccess { attachment ->
                    _pendingAttachments.update { it + attachment }
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Could not attach image."
                }
        }
    }

    fun attachDocument(uri: Uri) {
        viewModelScope.launch {
            extractor.importDocumentAttachment(uri, repository.attachmentsDir)
                .onSuccess { attachment ->
                    _pendingAttachments.update { it + attachment }
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Could not extract document."
                }
        }
    }

    fun removePendingAttachment(id: String) {
        _pendingAttachments.update { list -> list.filterNot { it.id == id } }
    }

    fun decodeAttachments(raw: String): List<ChatAttachment> = repository.decodeAttachments(raw)

    fun selectLocalModel(model: LocalModelEntity) {
        viewModelScope.launch {
            repository.preferences.setActiveLocalModel(model.id)
            router.localEngine.loadModel(model, generationSettings.value)
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to load ${model.name}."
                }
        }
    }

    fun selectRemoteModel(provider: RemoteProviderEntity, modelName: String = provider.defaultModel) {
        viewModelScope.launch {
            repository.preferences.setActiveRemoteModel(provider.id, modelName)
        }
    }

    fun unloadLocalModel() {
        viewModelScope.launch {
            router.localEngine.unload()
            if (activeModelSelection.value.mode == ActiveModelMode.LOCAL) {
                repository.preferences.clearActiveModel()
            }
        }
    }

    fun activeModelDisplayLabel(): String {
        val sel = activeModelSelection.value
        return when (sel.mode) {
            ActiveModelMode.LOCAL -> {
                val model = localModels.value.firstOrNull { it.id == sel.localModelId }
                model?.name ?: "Local Model"
            }
            ActiveModelMode.REMOTE -> {
                val provider = remoteProviders.value.firstOrNull { it.id == sel.remoteProviderId }
                sel.remoteModelName?.takeIf { it.isNotBlank() }
                    ?: provider?.defaultModel
                    ?: provider?.name
                    ?: "Remote API"
            }
            ActiveModelMode.NONE -> "Select model"
        }
    }

    fun sendMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        val attachments = _pendingAttachments.value
        if (prompt.isEmpty() && attachments.isEmpty()) return
        if (_streaming.value.isActive) return

        val selection = activeModelSelection.value
        if (selection.mode == ActiveModelMode.NONE) {
            _statusBanner.value = "Choose an on-device model or connect an API provider first."
            return
        }

        _pendingAttachments.value = emptyList()

        activeJob = viewModelScope.launch {
            val modelLabel = activeModelDisplayLabel()
            val isNewConv = _activeConversationId.value == null
            val convId = _activeConversationId.value ?: run {
                val titleSeed = prompt.ifBlank { attachments.firstOrNull()?.name ?: "New chat" }
                val created = repository.createConversation(
                    title = titleSeed.take(56),
                    projectId = _activeProjectId.value,
                    modelLabel = modelLabel,
                )
                _activeConversationId.value = created.id
                created.id
            }

            val userMsg = MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = convId,
                role = "user",
                content = prompt.ifBlank { "Attached ${attachments.size} file(s)." },
                attachmentsJson = repository.encodeAttachments(attachments),
                modelLabel = modelLabel,
            )
            repository.saveMessage(userMsg)

            if (_isImageMode.value) {
                runImageGeneration(convId, prompt, selection, modelLabel)
            } else {
                runChatStreaming(convId, selection, modelLabel, isNewConversation = isNewConv)
            }
        }
    }

    private suspend fun runImageGeneration(
        conversationId: String,
        prompt: String,
        selection: ActiveModelSelection,
        modelLabel: String,
    ) {
        val provider = when (selection.mode) {
            ActiveModelMode.REMOTE -> remoteProviders.value.firstOrNull { it.id == selection.remoteProviderId }
            else -> remoteProviders.value.firstOrNull { it.supportsImageGen }
        }

        if (provider == null || !provider.supportsImageGen) {
            val errorMsg = "Image generation requires an OpenAI-compatible API provider with image generation enabled (configure one in Models → API Providers)."
            repository.saveMessage(
                MessageEntity(
                    id = UUID.randomUUID().toString(),
                    conversationId = conversationId,
                    role = "assistant",
                    content = errorMsg,
                    modelLabel = modelLabel,
                    isError = true,
                ),
            )
            return
        }

        _streaming.value = StreamingMessageState(
            isActive = true,
            isGeneratingImage = true,
            modelLabel = provider.imageModel.ifBlank { provider.name },
        )

        try {
            val apiKey = repository.securityVault.getApiKey(provider.id)
            val result = router.remoteClient.generateImage(
                provider = provider,
                apiKey = apiKey,
                prompt = prompt,
                galleryDir = repository.galleryDir,
            )
            val media = GalleryMediaEntity(
                id = UUID.randomUUID().toString(),
                prompt = result.revisedPrompt ?: prompt,
                modelName = provider.imageModel.ifBlank { provider.name },
                filePath = result.filePath,
                width = result.width,
                height = result.height,
                conversationId = conversationId,
            )
            repository.saveGalleryMedia(media)
            repository.saveMessage(
                MessageEntity(
                    id = UUID.randomUUID().toString(),
                    conversationId = conversationId,
                    role = "assistant",
                    content = result.revisedPrompt?.let { "Generated image saved to your Gallery.\n\n*Prompt:* $it" }
                        ?: "Generated image saved to your Gallery.",
                    generatedImagePath = result.filePath,
                    modelLabel = media.modelName,
                ),
            )
            _streaming.value = StreamingMessageState()
        } catch (e: CancellationException) {
            _streaming.value = StreamingMessageState()
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            val msg = e.localizedMessage ?: "Image generation failed."
            repository.saveMessage(
                MessageEntity(
                    id = UUID.randomUUID().toString(),
                    conversationId = conversationId,
                    role = "assistant",
                    content = msg,
                    modelLabel = provider.name,
                    isError = true,
                ),
            )
            _streaming.value = StreamingMessageState()
        }
    }

    private suspend fun runChatStreaming(
        conversationId: String,
        selection: ActiveModelSelection,
        modelLabel: String,
        isNewConversation: Boolean,
    ) {
        val settings = generationSettings.value
        val project = _activeProjectId.value?.let { repository.getProject(it) }
        val projectDocs = project?.let { repository.getProjectDocuments(it.id) }.orEmpty()
        val systemPrompt = router.buildSystemPrompt(settings, project, projectDocs)

        val history = repository.getMessages(conversationId)
            .filter { !it.isError }
            .map { entity ->
                ProviderChatMessage(
                    role = entity.role,
                    content = entity.content,
                    attachments = repository.decodeAttachments(entity.attachmentsJson),
                )
            }

        _streaming.value = StreamingMessageState(
            isActive = true,
            modelLabel = modelLabel,
        )

        val textBuffer = StringBuilder()
        val thinkingBuffer = StringBuilder()
        var finalTps: Float? = null

        try {
            router.streamReply(
                selection = selection,
                settings = settings,
                systemPrompt = systemPrompt,
                history = history,
                resetLocalSession = isNewConversation,
            ).collect { event ->
                when (event) {
                    is InferenceEvent.ThinkingDelta -> {
                        thinkingBuffer.append(event.text)
                        _streaming.update { it.copy(thinking = thinkingBuffer.toString()) }
                    }
                    is InferenceEvent.TextDelta -> {
                        textBuffer.append(event.text)
                        _streaming.update { it.copy(text = textBuffer.toString()) }
                    }
                    is InferenceEvent.Completed -> {
                        finalTps = event.tokensPerSec
                    }
                }
            }

            val finalContent = textBuffer.toString().trim()
            val finalThinking = thinkingBuffer.toString().trim().ifBlank { null }
            if (finalContent.isNotEmpty() || finalThinking != null) {
                repository.saveMessage(
                    MessageEntity(
                        id = UUID.randomUUID().toString(),
                        conversationId = conversationId,
                        role = "assistant",
                        content = finalContent.ifEmpty { "(Model completed thinking without final output.)" },
                        thinkingContent = finalThinking,
                        modelLabel = modelLabel,
                        tokensPerSec = finalTps,
                    ),
                )
            }
            _streaming.value = StreamingMessageState()
        } catch (e: CancellationException) {
            val partial = textBuffer.toString().trim()
            if (partial.isNotEmpty()) {
                repository.saveMessage(
                    MessageEntity(
                        id = UUID.randomUUID().toString(),
                        conversationId = conversationId,
                        role = "assistant",
                        content = "$partial\n\n*(Stopped)*",
                        thinkingContent = thinkingBuffer.toString().trim().ifBlank { null },
                        modelLabel = modelLabel,
                    ),
                )
            }
            _streaming.value = StreamingMessageState()
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat streaming failed", e)
            repository.saveMessage(
                MessageEntity(
                    id = UUID.randomUUID().toString(),
                    conversationId = conversationId,
                    role = "assistant",
                    content = e.localizedMessage ?: "Generation failed. Check your model or API settings.",
                    modelLabel = modelLabel,
                    isError = true,
                ),
            )
            _streaming.value = StreamingMessageState()
        }
    }

    fun stopGeneration() {
        router.localEngine.cancelActiveGeneration()
        activeJob?.cancel()
        activeJob = null
        _streaming.value = StreamingMessageState()
    }

    fun regenerateLastAssistantMessage() {
        val convId = _activeConversationId.value ?: return
        val currentMessages = messages.value
        val lastAssistant = currentMessages.lastOrNull { it.role == "assistant" } ?: return
        val selection = activeModelSelection.value
        if (selection.mode == ActiveModelMode.NONE || _streaming.value.isActive) return

        activeJob = viewModelScope.launch {
            repository.deleteMessagesFrom(convId, lastAssistant.createdAt)
            runChatStreaming(
                conversationId = convId,
                selection = selection,
                modelLabel = activeModelDisplayLabel(),
                isNewConversation = true,
            )
        }
    }

    companion object {
        private const val TAG = "ChatViewModel"

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ChatViewModel(container) as T
            }
    }
}
