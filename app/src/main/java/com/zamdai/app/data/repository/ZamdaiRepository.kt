package com.zamdai.app.data.repository

import android.content.Context
import com.zamdai.app.data.local.ChatAttachment
import com.zamdai.app.data.local.ConversationEntity
import com.zamdai.app.data.local.CuratedOpenSourceCatalog
import com.zamdai.app.data.local.GalleryMediaEntity
import com.zamdai.app.data.local.KnowledgeDocumentEntity
import com.zamdai.app.data.local.LocalModelEntity
import com.zamdai.app.data.local.LocalModelStatus
import com.zamdai.app.data.local.MessageEntity
import com.zamdai.app.data.local.ProjectEntity
import com.zamdai.app.data.local.RemoteProviderEntity
import com.zamdai.app.data.local.ZamdaiDatabase
import com.zamdai.app.data.preferences.AppPreferences
import com.zamdai.app.data.security.SecurityVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

data class StorageBreakdown(
    val modelsBytes: Long,
    val galleryBytes: Long,
    val attachmentsBytes: Long,
    val cacheBytes: Long,
    val databaseBytes: Long,
) {
    val totalBytes: Long get() = modelsBytes + galleryBytes + attachmentsBytes + cacheBytes + databaseBytes
}

class ZamdaiRepository(
    private val context: Context,
    private val db: ZamdaiDatabase,
    val preferences: AppPreferences,
    val securityVault: SecurityVault,
) {
    private val json = Json { ignoreUnknownKeys = true }

    val modelsDir: File
        get() = File(context.filesDir, "models").apply { mkdirs() }

    val galleryDir: File
        get() = File(context.filesDir, "gallery").apply { mkdirs() }

    val attachmentsDir: File
        get() = File(context.filesDir, "attachments").apply { mkdirs() }

    val conversations: Flow<List<ConversationEntity>> = db.conversationDao().observeAll()
    val projects: Flow<List<ProjectEntity>> = db.projectDao().observeAll()
    val allDocuments: Flow<List<KnowledgeDocumentEntity>> = db.projectDao().observeAllDocuments()
    val localModels: Flow<List<LocalModelEntity>> = db.localModelDao().observeAll()
    val remoteProviders: Flow<List<RemoteProviderEntity>> = db.remoteProviderDao().observeAll()
    val galleryMedia: Flow<List<GalleryMediaEntity>> = db.galleryMediaDao().observeAll()

    suspend fun ensureSeededCatalog() = withContext(Dispatchers.IO) {
        db.localModelDao().insertAllIgnore(CuratedOpenSourceCatalog.defaultModels)
        // Reconcile any model marked DOWNLOADED whose file was removed externally
        val dir = modelsDir
        CuratedOpenSourceCatalog.defaultModels.forEach { catalog ->
            val current = db.localModelDao().getById(catalog.id)
            if (current != null && current.status == LocalModelStatus.DOWNLOADED.name) {
                val file = File(current.localPath)
                if (!file.exists() || file.length() == 0L) {
                    db.localModelDao().updateDownloadProgress(
                        id = current.id,
                        downloadedBytes = 0L,
                        totalBytes = current.sizeBytes,
                        status = LocalModelStatus.AVAILABLE.name,
                    )
                }
            } else if (current != null && current.status == LocalModelStatus.AVAILABLE.name) {
                val existing = File(dir, current.fileName)
                if (existing.exists() && existing.length() >= (current.sizeBytes * 0.95).toLong()) {
                    db.localModelDao().markDownloaded(
                        id = current.id,
                        localPath = existing.absolutePath,
                        downloadedBytes = existing.length(),
                        sizeBytes = existing.length(),
                    )
                }
            }
        }
    }

    // Conversations & Messages
    fun observeConversation(id: String): Flow<ConversationEntity?> = db.conversationDao().observeById(id)
    fun observeConversationsForProject(projectId: String): Flow<List<ConversationEntity>> =
        db.conversationDao().observeByProject(projectId)
    fun observeMessages(conversationId: String): Flow<List<MessageEntity>> =
        db.messageDao().observeByConversation(conversationId)

    suspend fun getConversation(id: String): ConversationEntity? = db.conversationDao().getById(id)
    suspend fun getMessages(conversationId: String): List<MessageEntity> =
        db.messageDao().getByConversation(conversationId)

    suspend fun createConversation(
        title: String,
        projectId: String? = null,
        modelLabel: String = "",
    ): ConversationEntity {
        val now = System.currentTimeMillis()
        val entity = ConversationEntity(
            id = UUID.randomUUID().toString(),
            title = title.take(80).ifBlank { "New conversation" },
            projectId = projectId,
            lastModelLabel = modelLabel,
            createdAt = now,
            updatedAt = now,
        )
        db.conversationDao().upsert(entity)
        return entity
    }

    suspend fun saveMessage(message: MessageEntity) {
        db.messageDao().upsert(message)
        db.conversationDao().touch(message.conversationId, message.modelLabel)
    }

    suspend fun updateConversationTitle(conversationId: String, title: String) {
        db.conversationDao().updateTitle(conversationId, title.trim().take(80))
    }

    suspend fun togglePinConversation(conversationId: String, pinned: Boolean) {
        db.conversationDao().setPinned(conversationId, pinned)
    }

    suspend fun deleteConversation(conversationId: String) {
        db.conversationDao().deleteById(conversationId)
    }

    suspend fun deleteAllConversations() {
        db.conversationDao().deleteAll()
    }

    suspend fun deleteMessagesFrom(conversationId: String, fromTimestamp: Long) {
        db.messageDao().deleteFromTimestamp(conversationId, fromTimestamp)
    }

    fun encodeAttachments(attachments: List<ChatAttachment>): String =
        json.encodeToString(attachments)

    fun decodeAttachments(raw: String): List<ChatAttachment> =
        runCatching { json.decodeFromString<List<ChatAttachment>>(raw) }.getOrDefault(emptyList())

    // Projects & Knowledge Base
    fun observeProject(projectId: String): Flow<ProjectEntity?> = db.projectDao().observeById(projectId)
    fun observeProjectDocuments(projectId: String): Flow<List<KnowledgeDocumentEntity>> =
        db.projectDao().observeDocuments(projectId)

    suspend fun getProject(projectId: String): ProjectEntity? = db.projectDao().getById(projectId)
    suspend fun getProjectDocuments(projectId: String): List<KnowledgeDocumentEntity> =
        db.projectDao().getDocuments(projectId)

    suspend fun saveProject(project: ProjectEntity) {
        db.projectDao().upsert(project.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteProject(projectId: String) {
        db.projectDao().deleteById(projectId)
    }

    suspend fun addKnowledgeDocument(doc: KnowledgeDocumentEntity) {
        db.projectDao().upsertDocument(doc)
    }

    suspend fun deleteKnowledgeDocument(docId: String) {
        db.projectDao().deleteDocumentById(docId)
    }

    // Local Open-Source Models
    suspend fun getLocalModel(id: String): LocalModelEntity? = db.localModelDao().getById(id)

    suspend fun upsertLocalModel(model: LocalModelEntity) {
        db.localModelDao().upsert(model)
    }

    suspend fun updateLocalModelProgress(
        id: String,
        downloadedBytes: Long,
        totalBytes: Long,
        status: LocalModelStatus,
        errorMessage: String? = null,
    ) {
        db.localModelDao().updateDownloadProgress(
            id = id,
            downloadedBytes = downloadedBytes,
            totalBytes = totalBytes,
            status = status.name,
            errorMessage = errorMessage,
        )
    }

    suspend fun markLocalModelDownloaded(id: String, localPath: String, bytes: Long) {
        db.localModelDao().markDownloaded(
            id = id,
            localPath = localPath,
            downloadedBytes = bytes,
            sizeBytes = bytes,
        )
    }

    suspend fun deleteLocalModelFile(model: LocalModelEntity) = withContext(Dispatchers.IO) {
        if (model.localPath.isNotBlank()) {
            File(model.localPath).delete()
        }
        File(modelsDir, model.fileName).delete()
        if (model.isImported) {
            db.localModelDao().deleteById(model.id)
        } else {
            db.localModelDao().updateDownloadProgress(
                id = model.id,
                downloadedBytes = 0L,
                totalBytes = model.sizeBytes,
                status = LocalModelStatus.AVAILABLE.name,
                errorMessage = null,
            )
        }
    }

    // Remote API Providers
    suspend fun getRemoteProvider(id: String): RemoteProviderEntity? = db.remoteProviderDao().getById(id)

    suspend fun saveRemoteProvider(provider: RemoteProviderEntity, apiKey: String?) {
        db.remoteProviderDao().upsert(provider.copy(updatedAt = System.currentTimeMillis()))
        if (apiKey != null) {
            securityVault.saveApiKey(provider.id, apiKey)
        }
    }

    suspend fun updateProviderHealth(
        id: String,
        status: String,
        message: String,
        latencyMs: Long?,
        models: List<String>,
    ) {
        db.remoteProviderDao().updateHealth(
            id = id,
            status = status,
            message = message,
            latencyMs = latencyMs,
            modelsJson = json.encodeToString(models),
        )
    }

    suspend fun deleteRemoteProvider(id: String) {
        securityVault.removeApiKey(id)
        db.remoteProviderDao().deleteById(id)
    }

    fun decodeModelsList(raw: String): List<String> =
        runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())

    // Gallery Media
    suspend fun saveGalleryMedia(media: GalleryMediaEntity) {
        db.galleryMediaDao().upsert(media)
    }

    suspend fun deleteGalleryMedia(media: GalleryMediaEntity) = withContext(Dispatchers.IO) {
        File(media.filePath).delete()
        db.galleryMediaDao().deleteById(media.id)
    }

    suspend fun clearGallery() = withContext(Dispatchers.IO) {
        galleryDir.listFiles()?.forEach { it.delete() }
        db.galleryMediaDao().deleteAll()
    }

    // Storage telemetry & maintenance
    suspend fun calculateStorage(): StorageBreakdown = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath("zamdai_private.db")
        val dbBytes = (dbFile?.length() ?: 0L) +
            (File("${dbFile?.path}-wal").takeIf { it.exists() }?.length() ?: 0L)
        StorageBreakdown(
            modelsBytes = dirSize(modelsDir),
            galleryBytes = dirSize(galleryDir),
            attachmentsBytes = dirSize(attachmentsDir),
            cacheBytes = dirSize(context.cacheDir),
            databaseBytes = dbBytes,
        )
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
