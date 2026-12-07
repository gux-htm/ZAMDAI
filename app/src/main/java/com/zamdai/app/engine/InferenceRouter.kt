package com.zamdai.app.engine

import com.zamdai.app.data.local.KnowledgeDocumentEntity
import com.zamdai.app.data.local.ProjectEntity
import com.zamdai.app.data.preferences.ActiveModelMode
import com.zamdai.app.data.preferences.ActiveModelSelection
import com.zamdai.app.data.preferences.GenerationSettings
import com.zamdai.app.data.repository.ZamdaiRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

sealed interface InferenceEvent {
    data class ThinkingDelta(val text: String) : InferenceEvent
    data class TextDelta(val text: String) : InferenceEvent
    data class Completed(val tokensPerSec: Float) : InferenceEvent
}

/**
 * Unified inference router dispatching streaming chat turns to either the on-device
 * LiteRT-LM open-source engine or any user-configured external AI API provider.
 */
class InferenceRouter(
    private val repository: ZamdaiRepository,
    val localEngine: LocalLiteRtEngine,
    val remoteClient: RemoteApiClient,
) {
    fun buildSystemPrompt(
        settings: GenerationSettings,
        project: ProjectEntity?,
        knowledgeDocs: List<KnowledgeDocumentEntity>,
    ): String {
        val sb = StringBuilder()
        val base = project?.systemPrompt?.takeIf { it.isNotBlank() }
            ?: settings.defaultSystemPrompt
        sb.append(base.trim())

        if (project != null) {
            sb.append("\n\nActive Project: ").append(project.name)
            if (project.description.isNotBlank()) {
                sb.append(" — ").append(project.description)
            }
        }

        if (knowledgeDocs.isNotEmpty()) {
            sb.append("\n\nReference Knowledge Base Documents (use these facts to answer accurately and cite document names when helpful):\n")
            var remainingBudget = 16_000
            for (doc in knowledgeDocs) {
                if (remainingBudget <= 200) break
                val excerpt = doc.extractedText.take(remainingBudget.coerceAtMost(6_000))
                sb.append("\n--- Document: ").append(doc.fileName).append(" ---\n")
                sb.append(excerpt).append("\n")
                remainingBudget -= excerpt.length
            }
        }
        return sb.toString()
    }

    fun streamReply(
        selection: ActiveModelSelection,
        settings: GenerationSettings,
        systemPrompt: String,
        history: List<ProviderChatMessage>,
        resetLocalSession: Boolean = false,
    ): Flow<InferenceEvent> = flow {
        when (selection.mode) {
            ActiveModelMode.NONE -> {
                throw IllegalStateException("Select a downloaded open-source model or connect an API provider first.")
            }
            ActiveModelMode.LOCAL -> {
                val modelId = selection.localModelId
                    ?: throw IllegalStateException("No local model selected.")
                val model = repository.getLocalModel(modelId)
                    ?: throw IllegalStateException("Selected local model is no longer available.")

                if (localEngine.status.value !is LocalEngineStatus.Ready ||
                    (localEngine.status.value as? LocalEngineStatus.Ready)?.modelId != modelId
                ) {
                    localEngine.loadModel(model, settings).getOrThrow()
                }

                val latestUser = history.lastOrNull()
                    ?: throw IllegalStateException("Cannot send an empty prompt.")
                val promptBuilder = StringBuilder()
                latestUser.attachments.filter { !it.isImage && !it.extractedText.isNullOrBlank() }
                    .forEach { doc ->
                        promptBuilder.append("[Attached document: ${doc.name}]\n")
                        promptBuilder.append(doc.extractedText?.take(8_000))
                        promptBuilder.append("\n[End of ${doc.name}]\n\n")
                    }
                promptBuilder.append(latestUser.content)
                emitAll(
                    localEngine.streamPrompt(
                        prompt = promptBuilder.toString(),
                        systemPrompt = systemPrompt,
                        settings = settings,
                        resetConversation = resetLocalSession,
                    ),
                )
            }
            ActiveModelMode.REMOTE -> {
                val providerId = selection.remoteProviderId
                    ?: throw IllegalStateException("No API provider selected.")
                val provider = repository.getRemoteProvider(providerId)
                    ?: throw IllegalStateException("Selected API provider was removed.")
                val apiKey = repository.securityVault.getApiKey(provider.id)
                val modelName = selection.remoteModelName?.takeIf { it.isNotBlank() }
                    ?: provider.defaultModel
                emitAll(
                    remoteClient.streamChat(
                        provider = provider,
                        apiKey = apiKey,
                        modelName = modelName,
                        systemPrompt = systemPrompt,
                        messages = history,
                        settings = settings,
                    ),
                )
            }
        }
    }
}
