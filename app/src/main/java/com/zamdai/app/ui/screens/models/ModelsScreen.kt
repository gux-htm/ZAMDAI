package com.zamdai.app.ui.screens.models

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zamdai.app.data.local.LocalModelEntity
import com.zamdai.app.data.local.LocalModelStatus
import com.zamdai.app.data.local.ProviderHealthStatus
import com.zamdai.app.data.local.RemoteProviderEntity
import com.zamdai.app.data.local.RemoteProviderType
import com.zamdai.app.data.preferences.ActiveModelMode
import com.zamdai.app.engine.LocalEngineStatus
import com.zamdai.app.ui.components.BuddyMood
import com.zamdai.app.ui.components.DoodleBuddyAvatar
import com.zamdai.app.ui.components.DoodleButton
import com.zamdai.app.ui.components.DoodleCard
import com.zamdai.app.ui.components.DoodleOutlinedButton
import com.zamdai.app.ui.components.DoodlePill
import com.zamdai.app.ui.components.DoodleProgressBar
import com.zamdai.app.ui.components.formatFileSize
import com.zamdai.app.ui.components.getDeviceTotalRamGb
import com.zamdai.app.ui.components.sketchbookPaper
import com.zamdai.app.ui.theme.LocalZamdaiColors
import com.zamdai.app.ui.viewmodel.WorkspaceViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelsScreen(
    viewModel: WorkspaceViewModel,
    onOpenChatAfterSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val localModels by viewModel.localModels.collectAsStateWithLifecycle()
    val remoteProviders by viewModel.remoteProviders.collectAsStateWithLifecycle()
    val activeSelection by viewModel.activeModelSelection.collectAsStateWithLifecycle()
    val localEngineStatus by viewModel.localEngineStatus.collectAsStateWithLifecycle()
    val testingProviderId by viewModel.testingProviderId.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val deviceRamGb = remember { getDeviceTotalRamGb(context) }
    val extended = LocalZamdaiColors.current

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showCustomUrlDialog by remember { mutableStateOf(false) }
    var editorPresetType by remember { mutableStateOf<RemoteProviderType?>(null) }
    var editingProvider by remember { mutableStateOf<RemoteProviderEntity?>(null) }

    val localModelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importLocalModelFile(uri)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .sketchbookPaper()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DoodleBuddyAvatar(size = 42.dp, mood = BuddyMood.HAPPY)
                Column {
                    Text(
                        text = "Models & APIs",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Offline open-source models + your own AI APIs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Chunky-ink Comic Segmented Control
            DoodleCard(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                shadowOffset = 3.dp,
                cornerRadius = 16.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        Triple("Open-Source (Local)", "models_tab_local", extended.accentSoft),
                        Triple("External APIs", "models_tab_api", extended.blushSoft),
                    ).forEachIndexed { index, (label, tag, activeColor) ->
                        val active = selectedTab == index
                        Surface(
                            onClick = { selectedTab = index },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) activeColor else Color.Transparent,
                            border = if (active) BorderStroke(1.8.dp, extended.inkBorder) else null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag(tag),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 10.dp),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (selectedTab == 0) {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    item {
                        DoodleCard(
                            containerColor = extended.butterSoft,
                            shadowOffset = 3.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.Memory,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "On-Device LiteRT-LM · ${deviceRamGb} GB RAM detected",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    DoodleOutlinedButton(
                                        onClick = { localModelPicker.launch(arrayOf("*/*")) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("import_local_model_button"),
                                    ) {
                                        Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Import .litertlm", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                    DoodleOutlinedButton(
                                        onClick = { showCustomUrlDialog = true },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("add_custom_hf_url_button"),
                                    ) {
                                        Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Custom URL", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    items(localModels, key = { it.id }) { model ->
                        val isLoaded = (localEngineStatus as? LocalEngineStatus.Ready)?.modelId == model.id
                        val isLoading = (localEngineStatus as? LocalEngineStatus.Loading)?.modelId == model.id
                        val isSelected = activeSelection.mode == ActiveModelMode.LOCAL &&
                            activeSelection.localModelId == model.id
                        LocalModelCard(
                            model = model,
                            deviceRamGb = deviceRamGb,
                            isLoaded = isLoaded,
                            isLoading = isLoading,
                            isSelected = isSelected,
                            backendLabel = (localEngineStatus as? LocalEngineStatus.Ready)
                                ?.takeIf { it.modelId == model.id }?.backendLabel,
                            onDownload = { viewModel.downloadModel(model.id) },
                            onPause = { viewModel.pauseDownload(model.id) },
                            onLoadAndChat = {
                                viewModel.loadLocalModel(model)
                                onOpenChatAfterSelect()
                            },
                            onUnload = viewModel::unloadLocalModel,
                            onDelete = { viewModel.deleteOrCancelModel(model) },
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "QUICK ADD PROVIDER",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            ) {
                                RemoteProviderType.entries.forEach { preset ->
                                    DoodlePill(
                                        onClick = { editorPresetType = preset },
                                        selected = false,
                                        unselectedColor = MaterialTheme.colorScheme.surface,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.testTag("add_provider_${preset.name.lowercase()}"),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = preset.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (remoteProviders.isEmpty()) {
                        item {
                            DoodleCard(
                                containerColor = MaterialTheme.colorScheme.surface,
                                shadowOffset = 4.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        DoodleBuddyAvatar(size = 40.dp, mood = BuddyMood.CURIOUS)
                                        Text(
                                            text = "Plug in any AI API or local server!",
                                            style = MaterialTheme.typography.headlineSmall,
                                        )
                                    }
                                    Text(
                                        text = "Connect Anthropic Claude, OpenAI, Google Gemini, OpenRouter, Groq, or your own Ollama / LM Studio server on Wi-Fi. API keys stay encrypted in Android Keystore on this phone.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    DoodleButton(
                                        onClick = { editorPresetType = RemoteProviderType.ANTHROPIC },
                                        containerColor = extended.blushSoft,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("empty_add_api_provider_button"),
                                    ) {
                                        Text("Add API Provider", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    } else {
                        items(remoteProviders, key = { it.id }) { provider ->
                            val models = viewModel.decodeModels(provider.availableModelsJson)
                                .ifEmpty { listOf(provider.defaultModel) }
                            val isActiveProvider = activeSelection.mode == ActiveModelMode.REMOTE &&
                                activeSelection.remoteProviderId == provider.id
                            RemoteProviderCard(
                                provider = provider,
                                models = models,
                                activeModelName = if (isActiveProvider) activeSelection.remoteModelName else null,
                                hasKey = viewModel.hasApiKey(provider.id),
                                isTesting = testingProviderId == provider.id,
                                onSelectModel = { modelName ->
                                    viewModel.activateRemoteModel(provider, modelName)
                                    onOpenChatAfterSelect()
                                },
                                onTest = { viewModel.testRemoteProvider(provider.id) },
                                onEdit = { editingProvider = provider },
                                onDelete = { viewModel.deleteRemoteProvider(provider.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomUrlDialog) {
        CustomModelUrlDialog(
            onDismiss = { showCustomUrlDialog = false },
            onAdd = { name, url ->
                viewModel.addCustomModelUrl(name, url, minRamGb = 4)
                showCustomUrlDialog = false
            },
        )
    }

    if (editorPresetType != null || editingProvider != null) {
        val initialType = editingProvider?.let { ent ->
            RemoteProviderType.entries.firstOrNull { it.name == ent.providerType }
        } ?: editorPresetType ?: RemoteProviderType.OPENAI_COMPATIBLE

        RemoteProviderEditorDialog(
            existing = editingProvider,
            initialType = initialType,
            hasExistingKey = editingProvider?.let { viewModel.hasApiKey(it.id) } ?: false,
            onDismiss = {
                editorPresetType = null
                editingProvider = null
            },
            onSave = { name, type, baseUrl, defaultModel, apiKey, supportsImage, imageModel ->
                viewModel.saveRemoteProvider(
                    existingId = editingProvider?.id,
                    name = name,
                    type = type,
                    baseUrl = baseUrl,
                    defaultModel = defaultModel,
                    apiKeyInput = apiKey,
                    supportsImageGen = supportsImage,
                    imageModel = imageModel,
                    activateNow = true,
                )
                editorPresetType = null
                editingProvider = null
            },
        )
    }
}

@Composable
private fun LocalModelCard(
    model: LocalModelEntity,
    deviceRamGb: Int,
    isLoaded: Boolean,
    isLoading: Boolean,
    isSelected: Boolean,
    backendLabel: String?,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onLoadAndChat: () -> Unit,
    onUnload: () -> Unit,
    onDelete: () -> Unit,
) {
    val extended = LocalZamdaiColors.current
    val status = LocalModelStatus.entries.firstOrNull { it.name == model.status } ?: LocalModelStatus.AVAILABLE
    val ramTight = deviceRamGb < model.minRamGb

    DoodleCard(
        containerColor = if (isSelected || isLoaded) extended.accentSoft else MaterialTheme.colorScheme.surface,
        shadowOffset = if (isSelected || isLoaded) 3.5.dp else 2.5.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = model.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = model.org,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (isLoaded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.5.dp, extended.inkBorder),
                ) {
                    Text(
                        text = when {
                            isLoaded -> "Loaded · ${backendLabel ?: "LiteRT"}"
                            status == LocalModelStatus.DOWNLOADED -> "Ready"
                            status == LocalModelStatus.DOWNLOADING -> "Downloading"
                            status == LocalModelStatus.PAUSED -> "Paused"
                            status == LocalModelStatus.FAILED -> "Failed"
                            else -> formatFileSize(model.sizeBytes)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = model.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${formatFileSize(model.sizeBytes)} · ${model.minRamGb}GB+ RAM",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (ramTight) extended.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (model.supportsVision) {
                    Text(
                        text = "· Vision",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = extended.success,
                    )
                }
                if (ramTight) {
                    Text(
                        text = "· Tight on ${deviceRamGb}GB",
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.warning,
                    )
                }
            }

            if (status == LocalModelStatus.DOWNLOADING || status == LocalModelStatus.PAUSED) {
                val progress = if (model.sizeBytes > 0L) {
                    (model.downloadedBytes.toFloat() / model.sizeBytes.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    DoodleProgressBar(progress = progress)
                    Text(
                        text = "${formatFileSize(model.downloadedBytes)} / ${formatFileSize(model.sizeBytes)} (${(progress * 100).toInt()}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!model.errorMessage.isNullOrBlank()) {
                Text(
                    text = model.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (status) {
                    LocalModelStatus.AVAILABLE, LocalModelStatus.FAILED -> {
                        DoodleButton(
                            onClick = onDownload,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (status == LocalModelStatus.FAILED) "Retry Download" else "Download Model",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    LocalModelStatus.DOWNLOADING -> {
                        DoodleOutlinedButton(
                            onClick = onPause,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pause", style = MaterialTheme.typography.labelLarge)
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Cancel download")
                        }
                    }
                    LocalModelStatus.PAUSED -> {
                        DoodleButton(
                            onClick = onDownload,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Resume", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove partial download")
                        }
                    }
                    LocalModelStatus.DOWNLOADED -> {
                        if (isLoading) {
                            DoodleButton(
                                onClick = {},
                                enabled = false,
                                modifier = Modifier.weight(1f),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Loading…", style = MaterialTheme.typography.labelLarge)
                            }
                        } else if (isLoaded) {
                            DoodleButton(
                                onClick = onLoadAndChat,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Chat Now", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            }
                            DoodleOutlinedButton(
                                onClick = onUnload,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Icon(Icons.Outlined.PowerSettingsNew, contentDescription = "Unload", modifier = Modifier.size(18.dp))
                            }
                        } else {
                            DoodleButton(
                                onClick = onLoadAndChat,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Load & Use", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete model file")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RemoteProviderCard(
    provider: RemoteProviderEntity,
    models: List<String>,
    activeModelName: String?,
    hasKey: Boolean,
    isTesting: Boolean,
    onSelectModel: (String) -> Unit,
    onTest: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val extended = LocalZamdaiColors.current
    val health = ProviderHealthStatus.entries.firstOrNull { it.name == provider.lastHealthStatus }
        ?: ProviderHealthStatus.UNTESTED

    DoodleCard(
        containerColor = if (activeModelName != null) extended.accentSoft else MaterialTheme.colorScheme.surface,
        shadowOffset = if (activeModelName != null) 3.5.dp else 2.5.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(
                            when (health) {
                                ProviderHealthStatus.ONLINE -> extended.success
                                ProviderHealthStatus.ERROR -> MaterialTheme.colorScheme.error
                                ProviderHealthStatus.UNTESTED -> extended.warning
                            },
                            CircleShape,
                        )
                        .border(1.5.dp, extended.inkBorder, CircleShape),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = provider.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = provider.baseUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onTest, enabled = !isTesting) {
                    if (isTesting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Test connection")
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit provider")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove provider")
                }
            }

            if (provider.lastHealthMessage.isNotBlank()) {
                Text(
                    text = provider.lastHealthMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (health) {
                        ProviderHealthStatus.ONLINE -> extended.success
                        ProviderHealthStatus.ERROR -> MaterialTheme.colorScheme.error
                        ProviderHealthStatus.UNTESTED -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasKey) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Key,
                            contentDescription = null,
                            tint = extended.success,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Key encrypted in Keystore",
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.success,
                        )
                    }
                }
                if (provider.supportsImageGen) {
                    Text(
                        text = "· Image gen (${provider.imageModel})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                models.take(8).forEach { modelName ->
                    val active = activeModelName == modelName
                    DoodlePill(
                        onClick = { onSelectModel(modelName) },
                        selected = active,
                        selectedColor = extended.butterSoft,
                        unselectedColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = modelName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomModelUrlDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Add Open-Source .litertlm URL", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste a direct Hugging Face resolve link to any LiteRT-LM (.litertlm) model.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display name") },
                    placeholder = { Text("e.g., Gemma 3 1B") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Direct download URL") },
                    placeholder = { Text("https://huggingface.co/.../resolve/main/model.litertlm") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            DoodleButton(
                onClick = { onAdd(name, url) },
                enabled = url.startsWith("http://") || url.startsWith("https://"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text("Download", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun RemoteProviderEditorDialog(
    existing: RemoteProviderEntity?,
    initialType: RemoteProviderType,
    hasExistingKey: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, RemoteProviderType, String, String, String?, Boolean, String) -> Unit,
) {
    var selectedType by remember { mutableStateOf(initialType) }
    var name by remember { mutableStateOf(existing?.name ?: initialType.displayName) }
    var baseUrl by remember { mutableStateOf(existing?.baseUrl ?: initialType.defaultBaseUrl) }
    var defaultModel by remember { mutableStateOf(existing?.defaultModel ?: initialType.defaultModel) }
    var apiKey by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var supportsImage by remember { mutableStateOf(existing?.supportsImageGen ?: initialType.supportsImageGen) }
    var imageModel by remember { mutableStateOf(existing?.imageModel ?: "gpt-image-1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = if (existing == null) "Connect ${selectedType.displayName}" else "Edit ${existing.name}",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Provider name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Base URL") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = defaultModel,
                    onValueChange = { defaultModel = it },
                    label = { Text("Default model ID") },
                    placeholder = { Text(selectedType.defaultModel) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = {
                        Text(
                            if (hasExistingKey) "API Key (leave blank to keep saved)"
                            else if (selectedType.requiresApiKey) "API Key"
                            else "API Key (optional)",
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = "Toggle key visibility",
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (selectedType != RemoteProviderType.ANTHROPIC && selectedType != RemoteProviderType.GEMINI) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Image Generation", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Uses /images/generations endpoint",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = supportsImage, onCheckedChange = { supportsImage = it })
                    }
                    if (supportsImage) {
                        OutlinedTextField(
                            value = imageModel,
                            onValueChange = { imageModel = it },
                            label = { Text("Image model ID") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
        confirmButton = {
            DoodleButton(
                onClick = {
                    onSave(
                        name,
                        selectedType,
                        baseUrl,
                        defaultModel,
                        apiKey.ifBlank { null },
                        supportsImage,
                        imageModel,
                    )
                },
                enabled = baseUrl.startsWith("http://") || baseUrl.startsWith("https://"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text("Save & Connect", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
