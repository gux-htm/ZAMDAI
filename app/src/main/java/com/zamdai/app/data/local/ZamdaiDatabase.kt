package com.zamdai.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProjectEntity::class,
        KnowledgeDocumentEntity::class,
        ConversationEntity::class,
        MessageEntity::class,
        LocalModelEntity::class,
        RemoteProviderEntity::class,
        GalleryMediaEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ZamdaiDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun projectDao(): ProjectDao
    abstract fun localModelDao(): LocalModelDao
    abstract fun remoteProviderDao(): RemoteProviderDao
    abstract fun galleryMediaDao(): GalleryMediaDao

    companion object {
        @Volatile
        private var instance: ZamdaiDatabase? = null

        fun getInstance(context: Context): ZamdaiDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZamdaiDatabase::class.java,
                    "zamdai_private.db",
                ).build().also { instance = it }
            }
        }
    }
}

object CuratedOpenSourceCatalog {
    val defaultModels: List<LocalModelEntity> = listOf(
        LocalModelEntity(
            id = "litert/qwen3-0.6b",
            name = "Qwen3 0.6B",
            org = "Qwen · LiteRT-LM",
            description = "Ultra-lightweight open-source reasoning model. Downloads quickly and runs smoothly on CPU or GPU even on modest phones.",
            repoId = "litert-community/Qwen3-0.6B",
            fileName = "Qwen3-0.6B.litertlm",
            downloadUrl = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm?download=true",
            sizeBytes = 614_000_000L,
            supportsVision = false,
            supportsAudio = false,
            minRamGb = 3,
            maxContextTokens = 8192,
        ),
        LocalModelEntity(
            id = "litert/gemma-4-e2b",
            name = "Gemma 4 E2B",
            org = "Google · LiteRT-LM",
            description = "Balanced multimodal open-source model with vision and audio understanding, up to 32K context, and GPU acceleration.",
            repoId = "litert-community/gemma-4-E2B-it-litert-lm",
            fileName = "gemma-4-E2B-it.litertlm",
            downloadUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/6e5c4f1e395deb959c494953478fa5cec4b8008f/gemma-4-E2B-it.litertlm?download=true",
            sizeBytes = 2_588_147_712L,
            supportsVision = true,
            supportsAudio = true,
            minRamGb = 6,
            maxContextTokens = 32000,
        ),
        LocalModelEntity(
            id = "litert/gemma-4-e4b",
            name = "Gemma 4 E4B",
            org = "Google · LiteRT-LM",
            description = "Higher-capacity multimodal open-source model for richer writing, coding, and image analysis on flagship devices.",
            repoId = "litert-community/gemma-4-E4B-it-litert-lm",
            fileName = "gemma-4-E4B-it.litertlm",
            downloadUrl = "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/28299f30ee4d43294517a4ac93abd6163412f07f/gemma-4-E4B-it.litertlm?download=true",
            sizeBytes = 3_659_530_240L,
            supportsVision = true,
            supportsAudio = true,
            minRamGb = 8,
            maxContextTokens = 32000,
        ),
    )
}
