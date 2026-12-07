package com.zamdai.app.ui.screens.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zamdai.app.data.local.LocalModelEntity
import com.zamdai.app.data.local.LocalModelStatus
import com.zamdai.app.data.local.RemoteProviderEntity
import com.zamdai.app.data.preferences.ActiveModelMode
import com.zamdai.app.data.preferences.ActiveModelSelection
import com.zamdai.app.engine.LocalEngineStatus
import com.zamdai.app.ui.components.BuddyMood
import com.zamdai.app.ui.components.DoodleBuddyAvatar
import com.zamdai.app.ui.components.DoodleCard
import com.zamdai.app.ui.components.DoodleOutlinedButton
import com.zamdai.app.ui.components.DoodlePill
import com.zamdai.app.ui.components.DoodleWavyDivider
import com.zamdai.app.ui.components.formatFileSize
import com.zamdai.app.ui.theme.LocalZamdaiColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelPickerSheet(
    localModels: List<LocalModelEntity>,
    remoteProviders: List<RemoteProviderEntity>,
    activeSelection: ActiveModelSelection,
    localEngineStatus: LocalEngineStatus,
    decodeModels: (String) -> List<String>,
    onSelectLocal: (LocalModelEntity) -> Unit,
    onUnloadLocal: () -> Unit,
    onSelectRemote: (RemoteProviderEntity, String) -> Unit,
    onOpenModelsTab: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LocalZamdaiColors.current
    val downloadedLocal = localModels.filter { it.status == LocalModelStatus.DOWNLOADED.name }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DoodleBuddyAvatar(size = 34.dp, mood = BuddyMood.HAPPY)
                    Text(
                        text = "Pick a Brain",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                DoodlePill(
                    onClick = {
                        onDismiss()
                        onOpenModelsTab()
                    },
                    selected = true,
                    selectedColor = extended.butterSoft,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("sheet_manage_models_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("Manage", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }

            Text(
                text = "ON-DEVICE OPEN-SOURCE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (downloadedLocal.isEmpty()) {
                DoodleCard(
                    containerColor = MaterialTheme.colorScheme.surface,
                    shadowOffset = 2.5.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "No open-source models downloaded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        DoodleOutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenModelsTab()
                            },
                            containerColor = extended.accentSoft,
                            modifier = Modifier.testTag("sheet_download_local_cta"),
                        ) {
                            Text("Browse Open-Source Models", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            } else {
                downloadedLocal.forEach { model ->
                    val isSelected = activeSelection.mode == ActiveModelMode.LOCAL &&
                        activeSelection.localModelId == model.id
                    val isLoaded = (localEngineStatus as? LocalEngineStatus.Ready)?.modelId == model.id
                    DoodleCard(
                        containerColor = if (isSelected) extended.accentSoft else MaterialTheme.colorScheme.surface,
                        shadowOffset = if (isSelected) 3.dp else 2.dp,
                        cornerRadius = 16.dp,
                        onClick = {
                            onSelectLocal(model)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Memory,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = model.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = buildString {
                                        append(formatFileSize(model.sizeBytes))
                                        if (isLoaded) {
                                            val backend = (localEngineStatus as LocalEngineStatus.Ready).backendLabel
                                            append(" · Loaded ($backend)")
                                        } else {
                                            append(" · On-device LiteRT-LM")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isLoaded) extended.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isLoaded) {
                                IconButton(onClick = onUnloadLocal) {
                                    Icon(
                                        Icons.Outlined.PowerSettingsNew,
                                        contentDescription = "Unload model",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else if (isSelected) {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = extended.success,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            DoodleWavyDivider(modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = "EXTERNAL API PROVIDERS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (remoteProviders.isEmpty()) {
                DoodleCard(
                    containerColor = MaterialTheme.colorScheme.surface,
                    shadowOffset = 2.5.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Connect Anthropic Claude, OpenAI, Gemini, OpenRouter, Groq, Ollama, or LM Studio with your own API key.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        DoodleOutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenModelsTab()
                            },
                            containerColor = extended.blushSoft,
                            modifier = Modifier.testTag("sheet_connect_api_cta"),
                        ) {
                            Text("Add API Provider", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            } else {
                remoteProviders.forEach { provider ->
                    val models = decodeModels(provider.availableModelsJson)
                        .ifEmpty { listOf(provider.defaultModel) }
                        .take(6)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = provider.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        models.forEach { modelName ->
                            val isSelected = activeSelection.mode == ActiveModelMode.REMOTE &&
                                activeSelection.remoteProviderId == provider.id &&
                                activeSelection.remoteModelName == modelName
                            DoodleCard(
                                containerColor = if (isSelected) extended.accentSoft else MaterialTheme.colorScheme.surface,
                                shadowOffset = if (isSelected) 3.dp else 2.dp,
                                cornerRadius = 16.dp,
                                onClick = {
                                    onSelectRemote(provider, modelName)
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudQueue,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = modelName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = provider.baseUrl.removePrefix("https://").removePrefix("http://"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            Icons.Outlined.CheckCircle,
                                            contentDescription = "Active",
                                            tint = extended.success,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
