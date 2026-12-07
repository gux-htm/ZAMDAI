package com.zamdai.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE projectId = :projectId ORDER BY updatedAt DESC")
    fun observeByProject(projectId: String): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<ConversationEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(conversation: ConversationEntity)

    @Query("UPDATE conversations SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateTitle(id: String, title: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE conversations SET updatedAt = :updatedAt, lastModelLabel = :modelLabel WHERE id = :id")
    suspend fun touch(id: String, modelLabel: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE conversations SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM conversations")
    suspend fun deleteAll()
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    fun observeByConversation(conversationId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    suspend fun getByConversation(conversationId: String): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(message: MessageEntity)

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM messages WHERE conversationId = :conversationId AND createdAt >= :fromTimestamp")
    suspend fun deleteFromTimestamp(conversationId: String, fromTimestamp: Long)
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM knowledge_documents WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeDocuments(projectId: String): Flow<List<KnowledgeDocumentEntity>>

    @Query("SELECT * FROM knowledge_documents WHERE projectId = :projectId ORDER BY createdAt ASC")
    suspend fun getDocuments(projectId: String): List<KnowledgeDocumentEntity>

    @Query("SELECT * FROM knowledge_documents ORDER BY createdAt DESC")
    fun observeAllDocuments(): Flow<List<KnowledgeDocumentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocument(document: KnowledgeDocumentEntity)

    @Query("DELETE FROM knowledge_documents WHERE id = :id")
    suspend fun deleteDocumentById(id: String)
}

@Dao
interface LocalModelDao {
    @Query("SELECT * FROM local_models ORDER BY CASE status WHEN 'DOWNLOADED' THEN 0 WHEN 'DOWNLOADING' THEN 1 WHEN 'PAUSED' THEN 2 ELSE 3 END, sizeBytes ASC")
    fun observeAll(): Flow<List<LocalModelEntity>>

    @Query("SELECT * FROM local_models WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): LocalModelEntity?

    @Query("SELECT COUNT(*) FROM local_models")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(model: LocalModelEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(models: List<LocalModelEntity>)

    @Query("UPDATE local_models SET downloadedBytes = :downloadedBytes, sizeBytes = CASE WHEN :totalBytes > 0 THEN :totalBytes ELSE sizeBytes END, status = :status, errorMessage = :errorMessage, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateDownloadProgress(
        id: String,
        downloadedBytes: Long,
        totalBytes: Long,
        status: String,
        errorMessage: String? = null,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE local_models SET status = :status, localPath = :localPath, downloadedBytes = :downloadedBytes, sizeBytes = CASE WHEN :sizeBytes > 0 THEN :sizeBytes ELSE sizeBytes END, errorMessage = NULL, updatedAt = :updatedAt WHERE id = :id")
    suspend fun markDownloaded(
        id: String,
        localPath: String,
        downloadedBytes: Long,
        sizeBytes: Long,
        status: String = LocalModelStatus.DOWNLOADED.name,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM local_models WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface RemoteProviderDao {
    @Query("SELECT * FROM remote_providers ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<RemoteProviderEntity>>

    @Query("SELECT * FROM remote_providers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RemoteProviderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(provider: RemoteProviderEntity)

    @Update
    suspend fun update(provider: RemoteProviderEntity)

    @Query("UPDATE remote_providers SET lastHealthStatus = :status, lastHealthMessage = :message, lastLatencyMs = :latencyMs, availableModelsJson = :modelsJson, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateHealth(
        id: String,
        status: String,
        message: String,
        latencyMs: Long?,
        modelsJson: String,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM remote_providers WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface GalleryMediaDao {
    @Query("SELECT * FROM gallery_media ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<GalleryMediaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(media: GalleryMediaEntity)

    @Query("DELETE FROM gallery_media WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM gallery_media")
    suspend fun deleteAll()
}
