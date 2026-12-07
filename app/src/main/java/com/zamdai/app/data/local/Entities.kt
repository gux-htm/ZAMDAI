package com.zamdai.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val systemPrompt: String = "",
    val accentHex: String = "#D97757",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "knowledge_documents",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId")],
)
data class KnowledgeDocumentEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val fileName: String,
    val mimeType: String,
    val extractedText: String,
    val charCount: Int,
    val pageCount: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "conversations",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("projectId"), Index("updatedAt")],
)
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val projectId: String? = null,
    val lastModelLabel: String = "",
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
data class ChatAttachment(
    val id: String,
    val name: String,
    val mimeType: String,
    val localPath: String,
    val extractedText: String? = null,
    val isImage: Boolean = false,
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("conversationId"), Index("createdAt")],
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String, // "user" or "assistant"
    val content: String,
    val thinkingContent: String? = null,
    val attachmentsJson: String = "[]",
    val generatedImagePath: String? = null,
    val modelLabel: String = "",
    val tokensPerSec: Float? = null,
    val isError: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

enum class LocalModelStatus {
    AVAILABLE,
    DOWNLOADING,
    PAUSED,
    DOWNLOADED,
    FAILED,
}

@Entity(tableName = "local_models")
data class LocalModelEntity(
    @PrimaryKey val id: String,
    val name: String,
    val org: String,
    val description: String,
    val repoId: String,
    val fileName: String,
    val downloadUrl: String,
    val localPath: String = "",
    val sizeBytes: Long,
    val downloadedBytes: Long = 0L,
    val status: String = LocalModelStatus.AVAILABLE.name,
    val errorMessage: String? = null,
    val supportsVision: Boolean = false,
    val supportsAudio: Boolean = false,
    val minRamGb: Int = 4,
    val maxContextTokens: Int = 8192,
    val isImported: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)

enum class RemoteProviderType(
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val requiresApiKey: Boolean,
    val supportsImageGen: Boolean,
) {
    ANTHROPIC(
        displayName = "Anthropic Claude",
        defaultBaseUrl = "https://api.anthropic.com",
        defaultModel = "claude-sonnet-4-5",
        requiresApiKey = true,
        supportsImageGen = false,
    ),
    OPENAI_COMPATIBLE(
        displayName = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        requiresApiKey = true,
        supportsImageGen = true,
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "anthropic/claude-sonnet-4",
        requiresApiKey = true,
        supportsImageGen = false,
    ),
    GEMINI(
        displayName = "Google Gemini (API Key)",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash",
        requiresApiKey = true,
        supportsImageGen = false,
    ),
    GROQ(
        displayName = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        requiresApiKey = true,
        supportsImageGen = false,
    ),
    OLLAMA(
        displayName = "Ollama (Local / LAN)",
        defaultBaseUrl = "http://192.168.1.100:11434/v1",
        defaultModel = "llama3.2",
        requiresApiKey = false,
        supportsImageGen = false,
    ),
    LM_STUDIO(
        displayName = "LM Studio (Local / LAN)",
        defaultBaseUrl = "http://192.168.1.100:1234/v1",
        defaultModel = "local-model",
        requiresApiKey = false,
        supportsImageGen = false,
    ),
    CUSTOM(
        displayName = "Custom OpenAI-Compatible",
        defaultBaseUrl = "https://api.example.com/v1",
        defaultModel = "default",
        requiresApiKey = false,
        supportsImageGen = true,
    ),
}

enum class ProviderHealthStatus {
    UNTESTED,
    ONLINE,
    ERROR,
}

@Entity(tableName = "remote_providers")
data class RemoteProviderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val providerType: String,
    val baseUrl: String,
    val defaultModel: String,
    val availableModelsJson: String = "[]",
    val supportsImageGen: Boolean = false,
    val imageModel: String = "gpt-image-1",
    val lastHealthStatus: String = ProviderHealthStatus.UNTESTED.name,
    val lastHealthMessage: String = "",
    val lastLatencyMs: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "gallery_media", indices = [Index("createdAt")])
data class GalleryMediaEntity(
    @PrimaryKey val id: String,
    val prompt: String,
    val modelName: String,
    val filePath: String,
    val width: Int = 1024,
    val height: Int = 1024,
    val conversationId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)
