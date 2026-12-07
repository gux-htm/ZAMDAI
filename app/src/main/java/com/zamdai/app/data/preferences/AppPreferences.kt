package com.zamdai.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "zamdai_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    WARM_LIGHT("Sketchbook"),
    WARM_DARK("Chalkboard"),
}

enum class ActiveModelMode {
    NONE,
    LOCAL,
    REMOTE,
}

data class ActiveModelSelection(
    val mode: ActiveModelMode = ActiveModelMode.NONE,
    val localModelId: String? = null,
    val remoteProviderId: String? = null,
    val remoteModelName: String? = null,
)

data class GenerationSettings(
    val temperature: Float = 0.7f,
    val topP: Float = 0.95f,
    val topK: Int = 40,
    val maxTokens: Int = 2048,
    val contextTokens: Int = 4096,
    val defaultSystemPrompt: String = "You are ZAMDAI, a thoughtful, concise, and helpful private AI assistant. Format responses cleanly with Markdown when helpful.",
    val preferGpuBackend: Boolean = true,
)

data class SecuritySettings(
    val isLockEnabled: Boolean = false,
    val isBiometricEnabled: Boolean = false,
    val lockOnBackground: Boolean = true,
)

class AppPreferences(private val context: Context) {

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val activeModelSelection: Flow<ActiveModelSelection> = context.dataStore.data.map { prefs ->
        val mode = ActiveModelMode.entries.firstOrNull {
            it.name == (prefs[KEY_ACTIVE_MODE] ?: ActiveModelMode.NONE.name)
        } ?: ActiveModelMode.NONE
        ActiveModelSelection(
            mode = mode,
            localModelId = prefs[KEY_ACTIVE_LOCAL_MODEL_ID],
            remoteProviderId = prefs[KEY_ACTIVE_REMOTE_PROVIDER_ID],
            remoteModelName = prefs[KEY_ACTIVE_REMOTE_MODEL_NAME],
        )
    }

    val generationSettings: Flow<GenerationSettings> = context.dataStore.data.map { prefs ->
        GenerationSettings(
            temperature = prefs[KEY_TEMPERATURE] ?: 0.7f,
            topP = prefs[KEY_TOP_P] ?: 0.95f,
            topK = prefs[KEY_TOP_K] ?: 40,
            maxTokens = prefs[KEY_MAX_TOKENS] ?: 2048,
            contextTokens = prefs[KEY_CONTEXT_TOKENS] ?: 4096,
            defaultSystemPrompt = prefs[KEY_SYSTEM_PROMPT]
                ?: "You are ZAMDAI, a thoughtful, concise, and helpful private AI assistant. Format responses cleanly with Markdown when helpful.",
            preferGpuBackend = prefs[KEY_PREFER_GPU] ?: true,
        )
    }

    val securitySettings: Flow<SecuritySettings> = context.dataStore.data.map { prefs ->
        SecuritySettings(
            isLockEnabled = prefs[KEY_LOCK_ENABLED] ?: false,
            isBiometricEnabled = prefs[KEY_BIOMETRIC_ENABLED] ?: false,
            lockOnBackground = prefs[KEY_LOCK_ON_BACKGROUND] ?: true,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setActiveLocalModel(modelId: String?) {
        context.dataStore.edit { prefs ->
            if (modelId == null) {
                prefs[KEY_ACTIVE_MODE] = ActiveModelMode.NONE.name
                prefs.remove(KEY_ACTIVE_LOCAL_MODEL_ID)
            } else {
                prefs[KEY_ACTIVE_MODE] = ActiveModelMode.LOCAL.name
                prefs[KEY_ACTIVE_LOCAL_MODEL_ID] = modelId
                prefs.remove(KEY_ACTIVE_REMOTE_PROVIDER_ID)
                prefs.remove(KEY_ACTIVE_REMOTE_MODEL_NAME)
            }
        }
    }

    suspend fun setActiveRemoteModel(providerId: String, modelName: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_ACTIVE_MODE] = ActiveModelMode.REMOTE.name
            prefs[KEY_ACTIVE_REMOTE_PROVIDER_ID] = providerId
            prefs[KEY_ACTIVE_REMOTE_MODEL_NAME] = modelName
            prefs.remove(KEY_ACTIVE_LOCAL_MODEL_ID)
        }
    }

    suspend fun clearActiveModel() {
        context.dataStore.edit { prefs ->
            prefs[KEY_ACTIVE_MODE] = ActiveModelMode.NONE.name
            prefs.remove(KEY_ACTIVE_LOCAL_MODEL_ID)
            prefs.remove(KEY_ACTIVE_REMOTE_PROVIDER_ID)
            prefs.remove(KEY_ACTIVE_REMOTE_MODEL_NAME)
        }
    }

    suspend fun updateGenerationSettings(transform: (GenerationSettings) -> GenerationSettings) {
        context.dataStore.edit { prefs ->
            val current = GenerationSettings(
                temperature = prefs[KEY_TEMPERATURE] ?: 0.7f,
                topP = prefs[KEY_TOP_P] ?: 0.95f,
                topK = prefs[KEY_TOP_K] ?: 40,
                maxTokens = prefs[KEY_MAX_TOKENS] ?: 2048,
                contextTokens = prefs[KEY_CONTEXT_TOKENS] ?: 4096,
                defaultSystemPrompt = prefs[KEY_SYSTEM_PROMPT]
                    ?: "You are ZAMDAI, a thoughtful, concise, and helpful private AI assistant. Format responses cleanly with Markdown when helpful.",
                preferGpuBackend = prefs[KEY_PREFER_GPU] ?: true,
            )
            val updated = transform(current)
            prefs[KEY_TEMPERATURE] = updated.temperature
            prefs[KEY_TOP_P] = updated.topP
            prefs[KEY_TOP_K] = updated.topK
            prefs[KEY_MAX_TOKENS] = updated.maxTokens
            prefs[KEY_CONTEXT_TOKENS] = updated.contextTokens
            prefs[KEY_SYSTEM_PROMPT] = updated.defaultSystemPrompt
            prefs[KEY_PREFER_GPU] = updated.preferGpuBackend
        }
    }

    suspend fun updateSecuritySettings(
        isLockEnabled: Boolean? = null,
        isBiometricEnabled: Boolean? = null,
        lockOnBackground: Boolean? = null,
    ) {
        context.dataStore.edit { prefs ->
            isLockEnabled?.let { prefs[KEY_LOCK_ENABLED] = it }
            isBiometricEnabled?.let { prefs[KEY_BIOMETRIC_ENABLED] = it }
            lockOnBackground?.let { prefs[KEY_LOCK_ON_BACKGROUND] = it }
        }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_ACTIVE_MODE = stringPreferencesKey("active_mode")
        private val KEY_ACTIVE_LOCAL_MODEL_ID = stringPreferencesKey("active_local_model_id")
        private val KEY_ACTIVE_REMOTE_PROVIDER_ID = stringPreferencesKey("active_remote_provider_id")
        private val KEY_ACTIVE_REMOTE_MODEL_NAME = stringPreferencesKey("active_remote_model_name")
        private val KEY_TEMPERATURE = floatPreferencesKey("temperature")
        private val KEY_TOP_P = floatPreferencesKey("top_p")
        private val KEY_TOP_K = intPreferencesKey("top_k")
        private val KEY_MAX_TOKENS = intPreferencesKey("max_tokens")
        private val KEY_CONTEXT_TOKENS = intPreferencesKey("context_tokens")
        private val KEY_SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        private val KEY_PREFER_GPU = booleanPreferencesKey("prefer_gpu")
        private val KEY_LOCK_ENABLED = booleanPreferencesKey("lock_enabled")
        private val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        private val KEY_LOCK_ON_BACKGROUND = booleanPreferencesKey("lock_on_background")
    }
}
