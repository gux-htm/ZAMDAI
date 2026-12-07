package com.zamdai.app.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zamdai.app.AppContainer
import com.zamdai.app.data.local.GalleryMediaEntity
import com.zamdai.app.data.local.KnowledgeDocumentEntity
import com.zamdai.app.data.local.LocalModelEntity
import com.zamdai.app.data.local.ProjectEntity
import com.zamdai.app.data.local.ProviderHealthStatus
import com.zamdai.app.data.local.RemoteProviderEntity
import com.zamdai.app.data.local.RemoteProviderType
import com.zamdai.app.data.preferences.ActiveModelMode
import com.zamdai.app.data.preferences.ActiveModelSelection
import com.zamdai.app.data.preferences.GenerationSettings
import com.zamdai.app.data.preferences.SecuritySettings
import com.zamdai.app.data.preferences.ThemeMode
import com.zamdai.app.data.repository.StorageBreakdown
import com.zamdai.app.engine.LocalEngineStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class WorkspaceViewModel(private val container: AppContainer) : ViewModel() {

    private val repository = container.repository
    private val downloadManager = container.downloadManager
    private val documentExtractor = container.documentExtractor
    private val remoteApiClient = container.remoteApiClient
    private val localEngine = container.localEngine
    private val json = Json { ignoreUnknownKeys = true }

    val projects: StateFlow<List<ProjectEntity>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDocuments: StateFlow<List<KnowledgeDocumentEntity>> = repository.allDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localModels: StateFlow<List<LocalModelEntity>> = repository.localModels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val remoteProviders: StateFlow<List<RemoteProviderEntity>> = repository.remoteProviders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val galleryMedia: StateFlow<List<GalleryMediaEntity>> = repository.galleryMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val themeMode: StateFlow<ThemeMode> = repository.preferences.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val generationSettings: StateFlow<GenerationSettings> = repository.preferences.generationSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GenerationSettings())

    val securitySettings: StateFlow<SecuritySettings> = repository.preferences.securitySettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SecuritySettings())

    val activeModelSelection: StateFlow<ActiveModelSelection> = repository.preferences.activeModelSelection
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ActiveModelSelection())

    val localEngineStatus: StateFlow<LocalEngineStatus> = localEngine.status

    private val _storageBreakdown = MutableStateFlow(StorageBreakdown(0, 0, 0, 0, 0))
    val storageBreakdown: StateFlow<StorageBreakdown> = _storageBreakdown.asStateFlow()

    private val _testingProviderId = MutableStateFlow<String?>(null)
    val testingProviderId: StateFlow<String?> = _testingProviderId.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    init {
        viewModelScope.launch {
            val sec = repository.preferences.securitySettings.first()
            if (sec.isLockEnabled && repository.securityVault.hasPassphrase()) {
                _isAppLocked.value = true
            }
            refreshStorage()
        }
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    // Projects & Knowledge Base
    fun observeProject(projectId: String): Flow<ProjectEntity?> = repository.observeProject(projectId)
    fun observeProjectDocuments(projectId: String): Flow<List<KnowledgeDocumentEntity>> =
        repository.observeProjectDocuments(projectId)

    fun saveProject(
        id: String? = null,
        name: String,
        description: String,
        systemPrompt: String,
        accentHex: String = "#D97757",
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val existing = id?.let { repository.getProject(it) }
            val entity = ProjectEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                name = name.trim(),
                description = description.trim(),
                systemPrompt = systemPrompt.trim(),
                accentHex = accentHex,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
            )
            repository.saveProject(entity)
            _toastMessage.value = if (existing == null) "Project created." else "Project updated."
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
            _toastMessage.value = "Project deleted."
        }
    }

    fun importKnowledgeFile(projectId: String, uri: Uri) {
        viewModelScope.launch {
            documentExtractor.extractDocument(uri)
                .onSuccess { extracted ->
                    repository.addKnowledgeDocument(
                        KnowledgeDocumentEntity(
                            id = UUID.randomUUID().toString(),
                            projectId = projectId,
                            fileName = extracted.fileName,
                            mimeType = extracted.mimeType,
                            extractedText = extracted.extractedText,
                            charCount = extracted.extractedText.length,
                            pageCount = extracted.pageCount,
                        ),
                    )
                    _toastMessage.value = "Added ${extracted.fileName} to Knowledge Base."
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Failed to read file."
                }
        }
    }

    fun addPastedNote(projectId: String, title: String, content: String) {
        if (content.isBlank()) return
        viewModelScope.launch {
            val safeTitle = title.trim().ifBlank { "Note" }.let {
                if (it.endsWith(".md", true) || it.endsWith(".txt", true)) it else "$it.md"
            }
            repository.addKnowledgeDocument(
                KnowledgeDocumentEntity(
                    id = UUID.randomUUID().toString(),
                    projectId = projectId,
                    fileName = safeTitle,
                    mimeType = "text/markdown",
                    extractedText = content.trim(),
                    charCount = content.trim().length,
                    pageCount = 1,
                ),
            )
            _toastMessage.value = "Saved note \"$safeTitle\"."
        }
    }

    fun deleteKnowledgeDocument(docId: String) {
        viewModelScope.launch {
            repository.deleteKnowledgeDocument(docId)
        }
    }

    // Open-Source On-Device Models
    fun downloadModel(modelId: String) {
        downloadManager.startOrResumeDownload(modelId)
        _toastMessage.value = "Download started in background."
    }

    fun pauseDownload(modelId: String) {
        viewModelScope.launch { downloadManager.pauseDownload(modelId) }
    }

    fun deleteOrCancelModel(model: LocalModelEntity) {
        viewModelScope.launch {
            if (activeModelSelection.value.localModelId == model.id) {
                localEngine.unload()
                repository.preferences.clearActiveModel()
            }
            downloadManager.cancelAndCleanDownload(model)
            refreshStorage()
            _toastMessage.value = "Removed ${model.name}."
        }
    }

    fun addCustomModelUrl(name: String, url: String, minRamGb: Int) {
        viewModelScope.launch {
            downloadManager.addCustomHuggingFaceModel(name, url, minRamGb)
                .onSuccess { _toastMessage.value = "Downloading ${it.name}…" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Invalid URL." }
        }
    }

    fun importLocalModelFile(uri: Uri) {
        viewModelScope.launch {
            _toastMessage.value = "Importing model file…"
            downloadManager.importLocalModelFromUri(uri)
                .onSuccess {
                    refreshStorage()
                    _toastMessage.value = "Imported ${it.name}."
                }
                .onFailure {
                    _toastMessage.value = it.localizedMessage ?: "Failed to import model."
                }
        }
    }

    fun loadLocalModel(model: LocalModelEntity) {
        viewModelScope.launch {
            repository.preferences.setActiveLocalModel(model.id)
            localEngine.loadModel(model, generationSettings.value)
                .onSuccess { _toastMessage.value = "${model.name} is ready on device." }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Could not load model." }
        }
    }

    fun unloadLocalModel() {
        viewModelScope.launch {
            localEngine.unload()
            if (activeModelSelection.value.mode == ActiveModelMode.LOCAL) {
                repository.preferences.clearActiveModel()
            }
            _toastMessage.value = "On-device model unloaded."
        }
    }

    // Remote AI API Providers
    fun hasApiKey(providerId: String): Boolean = repository.securityVault.hasApiKey(providerId)
    fun decodeModels(raw: String): List<String> = repository.decodeModelsList(raw)

    fun saveRemoteProvider(
        existingId: String?,
        name: String,
        type: RemoteProviderType,
        baseUrl: String,
        defaultModel: String,
        apiKeyInput: String?,
        supportsImageGen: Boolean,
        imageModel: String,
        activateNow: Boolean = true,
    ) {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            _toastMessage.value = "Endpoint URL must start with http:// or https://"
            return
        }
        viewModelScope.launch {
            val id = existingId ?: UUID.randomUUID().toString()
            val existing = existingId?.let { repository.getRemoteProvider(it) }
            val cleanModel = defaultModel.trim().ifBlank { type.defaultModel }
            val currentModels = existing?.let { repository.decodeModelsList(it.availableModelsJson) }
                .orEmpty()
                .ifEmpty { listOf(cleanModel) }
                .let { list -> if (cleanModel in list) list else listOf(cleanModel) + list }

            val entity = RemoteProviderEntity(
                id = id,
                name = name.trim().ifBlank { type.displayName },
                providerType = type.name,
                baseUrl = cleanUrl,
                defaultModel = cleanModel,
                availableModelsJson = json.encodeToString(currentModels),
                supportsImageGen = supportsImageGen,
                imageModel = imageModel.trim().ifBlank { "gpt-image-1" },
                lastHealthStatus = existing?.lastHealthStatus ?: ProviderHealthStatus.UNTESTED.name,
                lastHealthMessage = existing?.lastHealthMessage.orEmpty(),
                lastLatencyMs = existing?.lastLatencyMs,
            )
            // Only overwrite key if user entered a non-blank value (or creating new provider)
            val keyToStore = when {
                apiKeyInput == null -> null
                apiKeyInput.isNotBlank() -> apiKeyInput
                existingId == null -> ""
                else -> null
            }
            repository.saveRemoteProvider(entity, keyToStore)
            if (activateNow) {
                repository.preferences.setActiveRemoteModel(id, cleanModel)
            }
            _toastMessage.value = "Saved ${entity.name}."
            testRemoteProvider(id)
        }
    }

    fun testRemoteProvider(providerId: String) {
        viewModelScope.launch {
            val provider = repository.getRemoteProvider(providerId) ?: return@launch
            _testingProviderId.value = providerId
            val apiKey = repository.securityVault.getApiKey(providerId)
            val result = remoteApiClient.testConnection(provider, apiKey)
            repository.updateProviderHealth(
                id = providerId,
                status = if (result.ok) ProviderHealthStatus.ONLINE.name else ProviderHealthStatus.ERROR.name,
                message = result.message,
                latencyMs = result.latencyMs,
                models = result.discoveredModels.ifEmpty {
                    repository.decodeModelsList(provider.availableModelsJson)
                        .ifEmpty { listOf(provider.defaultModel) }
                },
            )
            _testingProviderId.value = null
        }
    }

    fun activateRemoteModel(provider: RemoteProviderEntity, modelName: String) {
        viewModelScope.launch {
            repository.preferences.setActiveRemoteModel(provider.id, modelName)
            _toastMessage.value = "Switched to $modelName"
        }
    }

    fun deleteRemoteProvider(providerId: String) {
        viewModelScope.launch {
            if (activeModelSelection.value.remoteProviderId == providerId) {
                repository.preferences.clearActiveModel()
            }
            repository.deleteRemoteProvider(providerId)
            _toastMessage.value = "API provider removed."
        }
    }

    // Gallery
    fun deleteGalleryMedia(media: GalleryMediaEntity) {
        viewModelScope.launch {
            repository.deleteGalleryMedia(media)
            refreshStorage()
        }
    }

    fun clearGallery() {
        viewModelScope.launch {
            repository.clearGallery()
            refreshStorage()
            _toastMessage.value = "Gallery cleared."
        }
    }

    // Settings, Storage & Security Lock
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.preferences.setThemeMode(mode) }
    }

    fun updateGenerationSettings(transform: (GenerationSettings) -> GenerationSettings) {
        viewModelScope.launch { repository.preferences.updateGenerationSettings(transform) }
    }

    fun refreshStorage() {
        viewModelScope.launch { _storageBreakdown.value = repository.calculateStorage() }
    }

    fun clearCache() {
        viewModelScope.launch {
            repository.clearCache()
            refreshStorage()
            _toastMessage.value = "Temporary cache cleared."
        }
    }

    fun clearAllChats() {
        viewModelScope.launch {
            repository.deleteAllConversations()
            refreshStorage()
            _toastMessage.value = "All conversations cleared."
        }
    }

    fun enablePassphraseLock(passphrase: String) {
        viewModelScope.launch {
            repository.securityVault.setPassphrase(passphrase)
            repository.preferences.updateSecuritySettings(isLockEnabled = true)
            _toastMessage.value = "App lock enabled."
        }
    }

    fun disablePassphraseLock() {
        viewModelScope.launch {
            repository.securityVault.clearPassphrase()
            repository.preferences.updateSecuritySettings(
                isLockEnabled = false,
                isBiometricEnabled = false,
            )
            _isAppLocked.value = false
            _toastMessage.value = "App lock disabled."
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.updateSecuritySettings(isBiometricEnabled = enabled)
        }
    }

    fun setLockOnBackground(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.updateSecuritySettings(lockOnBackground = enabled)
        }
    }

    fun lockNowIfEnabled() {
        val sec = securitySettings.value
        if (sec.isLockEnabled && sec.lockOnBackground && repository.securityVault.hasPassphrase()) {
            _isAppLocked.value = true
        }
    }

    fun unlockWithPassphrase(candidate: String): Boolean {
        val valid = repository.securityVault.verifyPassphrase(candidate)
        if (valid) _isAppLocked.value = false
        return valid
    }

    fun unlockWithBiometricSuccess() {
        _isAppLocked.value = false
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    WorkspaceViewModel(container) as T
            }
    }
}
