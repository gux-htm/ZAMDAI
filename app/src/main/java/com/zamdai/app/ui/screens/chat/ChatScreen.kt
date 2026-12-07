package com.zamdai.app.ui.screens.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.zamdai.app.R
import com.zamdai.app.data.local.ChatAttachment
import com.zamdai.app.data.local.ConversationEntity
import com.zamdai.app.data.local.MessageEntity
import com.zamdai.app.data.preferences.ActiveModelMode
import com.zamdai.app.engine.LocalEngineStatus
import com.zamdai.app.ui.components.BuddyMood
import com.zamdai.app.ui.components.DoodleBuddyAvatar
import com.zamdai.app.ui.components.DoodleButton
import com.zamdai.app.ui.components.DoodleCard
import com.zamdai.app.ui.components.DoodleCatBadge
import com.zamdai.app.ui.components.DoodleOutlinedButton
import com.zamdai.app.ui.components.DoodlePill
import com.zamdai.app.ui.components.DoodleWavyDivider
import com.zamdai.app.ui.components.EditorialMarkdown
import com.zamdai.app.ui.components.formatRelativeTime
import com.zamdai.app.ui.components.sketchbookPaper
import com.zamdai.app.ui.components.timeOfDayGreeting
import com.zamdai.app.ui.theme.LocalZamdaiColors
import com.zamdai.app.ui.viewmodel.ChatViewModel
import com.zamdai.app.ui.viewmodel.StreamingMessageState
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    decodeModels: (String) -> List<String>,
    onNavigateToModels: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversation by viewModel.activeConversation.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val activeProjectDocs by viewModel.activeProjectDocs.collectAsStateWithLifecycle()
    val pendingAttachments by viewModel.pendingAttachments.collectAsStateWithLifecycle()
    val isImageMode by viewModel.isImageMode.collectAsStateWithLifecycle()
    val streaming by viewModel.streaming.collectAsStateWithLifecycle()
    val localModels by viewModel.localModels.collectAsStateWithLifecycle()
    val remoteProviders by viewModel.remoteProviders.collectAsStateWithLifecycle()
    val activeSelection by viewModel.activeModelSelection.collectAsStateWithLifecycle()
    val localEngineStatus by viewModel.localEngineStatus.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showModelSheet by remember { mutableStateOf(false) }
    var promptText by rememberSaveable { mutableStateOf("") }
    var searchHistory by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.attachImage(uri)
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.attachDocument(uri)
    }

    val extended = LocalZamdaiColors.current
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streaming.text.length) {
        val total = messages.size + if (streaming.isActive) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val modelLabel = remember(activeSelection, localModels, remoteProviders) {
        viewModel.activeModelDisplayLabel()
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        modifier = modifier,
        drawerContent = {
            ChatHistoryDrawer(
                conversations = conversations,
                activeConversationId = activeConversation?.id,
                searchQuery = searchHistory,
                onSearchChange = { searchHistory = it },
                onNewChat = {
                    viewModel.startNewChat()
                    scope.launch { drawerState.close() }
                },
                onSelectConversation = { conv ->
                    viewModel.openConversation(conv)
                    scope.launch { drawerState.close() }
                },
                onTogglePin = viewModel::togglePin,
                onDelete = viewModel::deleteConversation,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .sketchbookPaper()
                .statusBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Sketchbook Top Bar with chunky-ink icon buttons & googly-buddy model pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                DoodlePill(
                    onClick = { scope.launch { drawerState.open() } },
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier.testTag("chat_history_drawer_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Menu,
                        contentDescription = "Conversation history",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }

                // Active Model Pill with mini googly-eyed sage buddy!
                val isLoadingModel = localEngineStatus is LocalEngineStatus.Loading
                DoodlePill(
                    onClick = { showModelSheet = true },
                    selected = activeSelection.mode != ActiveModelMode.NONE,
                    selectedColor = extended.accentSoft,
                    contentPadding = PaddingValues(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                    modifier = Modifier.testTag("active_model_selector_pill"),
                ) {
                    DoodleBuddyAvatar(
                        size = 26.dp,
                        mood = when {
                            isLoadingModel || streaming.isActive -> BuddyMood.THINKING
                            activeSelection.mode == ActiveModelMode.NONE -> BuddyMood.CURIOUS
                            else -> BuddyMood.HAPPY
                        },
                    )
                    Text(
                        text = if (isLoadingModel) {
                            "Loading ${(localEngineStatus as LocalEngineStatus.Loading).modelName}…"
                        } else {
                            modelLabel
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 170.dp),
                    )
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = "Choose model",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                }

                DoodlePill(
                    onClick = { viewModel.startNewChat() },
                    selected = false,
                    unselectedColor = extended.blushSoft,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier.testTag("new_chat_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = "New chat",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Active Project Context Sticker
            if (activeProject != null) {
                DoodleCard(
                    containerColor = extended.butterSoft,
                    shadowOffset = 2.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${activeProject!!.name} · ${activeProjectDocs.size} reference doc(s)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        IconButton(
                            onClick = { viewModel.startNewChat(projectId = null) },
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Leave project context",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Dismissible Status / Diagnostic Banner
            AnimatedVisibility(visible = statusBanner != null) {
                statusBanner?.let { msg ->
                    DoodleCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        shadowOffset = 2.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = viewModel::clearBanner, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = "Dismiss",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Main Sketchbook Chat Feed or Doodle Empty State
            Box(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
            ) {
                if (messages.isEmpty() && !streaming.isActive) {
                    DoodleEmptyChat(
                        hasConfiguredModel = activeSelection.mode != ActiveModelMode.NONE,
                        onOpenModels = onNavigateToModels,
                        onPickStarter = { starter -> promptText = starter },
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            val isLastAssistant = msg.id == messages.lastOrNull { it.role == "assistant" }?.id
                            ChatMessageRow(
                                message = msg,
                                attachments = viewModel.decodeAttachments(msg.attachmentsJson),
                                showRegenerate = isLastAssistant && !streaming.isActive,
                                onRegenerate = viewModel::regenerateLastAssistantMessage,
                            )
                        }
                        if (streaming.isActive) {
                            item(key = "streaming_active") {
                                StreamingAssistantRow(streaming = streaming)
                            }
                        }
                    }
                }
            }

            // Chunky-Ink Floating Composer Dock
            ComposerDock(
                promptText = promptText,
                onPromptChange = { promptText = it },
                attachments = pendingAttachments,
                onRemoveAttachment = viewModel::removePendingAttachment,
                isImageMode = isImageMode,
                onToggleImageMode = { viewModel.toggleImageMode(!isImageMode) },
                isStreaming = streaming.isActive,
                onPickImage = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onPickDocument = {
                    documentPicker.launch(
                        arrayOf(
                            "application/pdf",
                            "text/plain",
                            "text/markdown",
                            "application/json",
                            "text/csv",
                        ),
                    )
                },
                onSend = {
                    val toSend = promptText
                    promptText = ""
                    viewModel.sendMessage(toSend)
                },
                onStop = viewModel::stopGeneration,
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }

    if (showModelSheet) {
        ModelPickerSheet(
            localModels = localModels,
            remoteProviders = remoteProviders,
            activeSelection = activeSelection,
            localEngineStatus = localEngineStatus,
            decodeModels = decodeModels,
            onSelectLocal = viewModel::selectLocalModel,
            onUnloadLocal = viewModel::unloadLocalModel,
            onSelectRemote = viewModel::selectRemoteModel,
            onOpenModelsTab = onNavigateToModels,
            onDismiss = { showModelSheet = false },
        )
    }
}

@Composable
private fun DoodleEmptyChat(
    hasConfiguredModel: Boolean,
    onOpenModels: () -> Unit,
    onPickStarter: (String) -> Unit,
) {
    val extended = LocalZamdaiColors.current
    val starters = listOf(
        Triple("Summarize a PDF or messy notes", extended.accentSoft, "01"),
        Triple("Sketch out a wild app idea together", extended.blushSoft, "02"),
        Triple("Help me fix a stubborn Kotlin bug", extended.butterSoft, "03"),
        Triple("Write something punchy and human", MaterialTheme.colorScheme.surface, "04"),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Framed chunky-ink hand-drawn coffee buddy sticker card!
        Box(
            modifier = Modifier
                .rotate(-1.3f)
                .widthIn(max = 260.dp)
                .fillMaxWidth(0.78f),
        ) {
            DoodleCard(
                containerColor = MaterialTheme.colorScheme.surface,
                shadowOffset = 4.dp,
                cornerRadius = 22.dp,
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_doodle_coffee_buddy_1796661369630),
                        contentDescription = "Hand-drawn ZAMDAI doodle buddies with steaming coffee mug",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(146.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        Text(
            text = "${timeOfDayGreeting()}!",
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "grab a mug — what's on your mind?",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = "Offline open-source models + your own AI APIs, safely tucked on this phone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        if (!hasConfiguredModel) {
            Spacer(Modifier.height(16.dp))
            DoodleCard(
                containerColor = extended.butterSoft,
                shadowOffset = 3.5.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DoodleBuddyAvatar(size = 34.dp, mood = BuddyMood.CURIOUS)
                        Text(
                            text = "Pick a brain first!",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = "Download an open-source model (Qwen3 or Gemma 4) to chat offline, or plug in Claude, OpenAI, Gemini, OpenRouter, or Ollama.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    DoodleButton(
                        onClick = onOpenModels,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("empty_setup_models_button"),
                    ) {
                        Text(
                            text = "Download Model or Connect API",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            starters.forEach { (starter, tint, num) ->
                DoodleCard(
                    containerColor = MaterialTheme.colorScheme.surface,
                    shadowOffset = 2.5.dp,
                    cornerRadius = 16.dp,
                    onClick = { onPickStarter(starter) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tint,
                            border = BorderStroke(1.5.dp, extended.inkBorder),
                        ) {
                            Text(
                                text = num,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            )
                        }
                        Text(
                            text = starter,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageRow(
    message: MessageEntity,
    attachments: List<ChatAttachment>,
    showRegenerate: Boolean,
    onRegenerate: () -> Unit,
) {
    val extended = LocalZamdaiColors.current
    val clipboard = LocalClipboardManager.current

    if (message.role == "user") {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (attachments.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    attachments.forEach { att ->
                        AttachmentPreviewChip(attachment = att, onRemove = null)
                    }
                }
            }
            // Chunky-ink blush speech bubble with comic offset shadow
            Box(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .padding(end = 3.dp, bottom = 3.dp)
                    .drawBehind {
                        val px = 3.dp.toPx()
                        val cr = 20.dp.toPx()
                        drawRoundRect(
                            color = extended.hardShadow,
                            topLeft = Offset(px, px),
                            size = size,
                            cornerRadius = CornerRadius(cr, cr),
                        )
                    },
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp),
                    color = extended.userBubble,
                    border = BorderStroke(2.dp, extended.inkBorder),
                ) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                    )
                }
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DoodleBuddyAvatar(
                    size = 30.dp,
                    mood = if (message.isError) BuddyMood.CURIOUS else BuddyMood.IDLE,
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.5.dp, extended.inkBorder),
                ) {
                    Text(
                        text = message.modelLabel.ifBlank { "ZAMDAI" },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
                message.tokensPerSec?.let { tps ->
                    Text(
                        text = String.format("%.1f tok/s", tps),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!message.thinkingContent.isNullOrBlank()) {
                ThinkingDisclosureCard(thinkingText = message.thinkingContent)
            }

            if (!message.generatedImagePath.isNullOrBlank()) {
                DoodleCard(
                    containerColor = MaterialTheme.colorScheme.surface,
                    shadowOffset = 3.5.dp,
                    cornerRadius = 18.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AsyncImage(
                        model = File(message.generatedImagePath),
                        contentDescription = "Generated AI image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                }
            }

            if (message.isError) {
                DoodleCard(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    shadowOffset = 2.5.dp,
                    cornerRadius = 16.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            } else {
                DoodleCard(
                    containerColor = MaterialTheme.colorScheme.surface,
                    shadowOffset = 2.5.dp,
                    cornerRadius = 18.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    EditorialMarkdown(
                        markdown = message.content,
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DoodlePill(
                    onClick = { clipboard.setText(AnnotatedString(message.content)) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = "Copy response",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(14.dp),
                    )
                    Text("Copy", style = MaterialTheme.typography.labelSmall)
                }
                if (showRegenerate) {
                    DoodlePill(
                        onClick = onRegenerate,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Regenerate reply",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(14.dp),
                        )
                        Text("Retry", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ThinkingDisclosureCard(thinkingText: String, initiallyExpanded: Boolean = false) {
    val extended = LocalZamdaiColors.current
    var expanded by remember { mutableStateOf(initiallyExpanded) }

    DoodleCard(
        containerColor = extended.thinkingSurface,
        shadowOffset = 2.dp,
        cornerRadius = 14.dp,
        onClick = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Brain gears turning…",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Collapse thinking" else "Expand thinking",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
            AnimatedVisibility(visible = expanded) {
                Text(
                    text = thinkingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun StreamingAssistantRow(streaming: StreamingMessageState) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DoodleBuddyAvatar(
                size = 34.dp,
                mood = BuddyMood.THINKING,
            )
            Text(
                text = if (streaming.isGeneratingImage) {
                    "Sketching image with ${streaming.modelLabel}…"
                } else {
                    "${streaming.modelLabel} is thinking hard…"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        if (streaming.thinking.isNotBlank()) {
            ThinkingDisclosureCard(thinkingText = streaming.thinking, initiallyExpanded = true)
        }
        if (streaming.text.isNotBlank()) {
            DoodleCard(
                containerColor = MaterialTheme.colorScheme.surface,
                shadowOffset = 2.5.dp,
                cornerRadius = 18.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                EditorialMarkdown(
                    markdown = streaming.text,
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
                )
            }
        }
    }
}

@Composable
private fun ComposerDock(
    promptText: String,
    onPromptChange: (String) -> Unit,
    attachments: List<ChatAttachment>,
    onRemoveAttachment: (String) -> Unit,
    isImageMode: Boolean,
    onToggleImageMode: () -> Unit,
    isStreaming: Boolean,
    onPickImage: () -> Unit,
    onPickDocument: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LocalZamdaiColors.current

    DoodleCard(
        containerColor = extended.composerBackground,
        shadowOffset = 4.dp,
        cornerRadius = 24.dp,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (attachments.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                ) {
                    attachments.forEach { att ->
                        AttachmentPreviewChip(
                            attachment = att,
                            onRemove = { onRemoveAttachment(att.id) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = promptText,
                onValueChange = onPromptChange,
                placeholder = {
                    Text(
                        text = if (isImageMode) "Describe a picture to doodle…" else "Say hi to your buddy…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                maxLines = 5,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chat_prompt_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = onPickImage,
                        modifier = Modifier.testTag("attach_image_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = "Attach photo",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(
                        onClick = onPickDocument,
                        modifier = Modifier.testTag("attach_document_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AttachFile,
                            contentDescription = "Attach PDF or document",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    DoodlePill(
                        onClick = onToggleImageMode,
                        selected = isImageMode,
                        selectedColor = extended.blushSoft,
                        unselectedColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("toggle_image_mode_chip"),
                    ) {
                        Text(
                            text = if (isImageMode) "Image mode ✓" else "Draw image",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isImageMode) FontWeight.SemiBold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                if (isStreaming) {
                    DoodleButton(
                        onClick = onStop,
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                        shadowOffset = 2.dp,
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("stop_generation_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Stop,
                            contentDescription = "Stop generating",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    val canSend = promptText.isNotBlank() || attachments.isNotEmpty()
                    DoodleButton(
                        onClick = onSend,
                        enabled = canSend,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shadowOffset = 2.dp,
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("send_message_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = "Send message",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentPreviewChip(
    attachment: ChatAttachment,
    onRemove: (() -> Unit)?,
) {
    val extended = LocalZamdaiColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = extended.butterSoft,
        border = BorderStroke(1.6.dp, extended.inkBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (attachment.isImage && attachment.localPath.isNotBlank()) {
                AsyncImage(
                    model = File(attachment.localPath),
                    contentDescription = attachment.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp)),
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = attachment.name,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 120.dp),
            )
            if (onRemove != null) {
                IconButton(onClick = onRemove, modifier = Modifier.size(20.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Remove attachment",
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatHistoryDrawer(
    conversations: List<ConversationEntity>,
    activeConversationId: String?,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectConversation: (ConversationEntity) -> Unit,
    onTogglePin: (ConversationEntity) -> Unit,
    onDelete: (String) -> Unit,
) {
    val extended = LocalZamdaiColors.current
    val filtered = remember(conversations, searchQuery) {
        if (searchQuery.isBlank()) conversations
        else conversations.filter { it.title.contains(searchQuery, ignoreCase = true) }
    }

    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.widthIn(max = 315.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .sketchbookPaper()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DoodleCatBadge(size = 38.dp)
                    Text(
                        text = "ZAMDAI",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                DoodleOutlinedButton(
                    onClick = onNewChat,
                    containerColor = extended.accentSoft,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("drawer_new_chat_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New", style = MaterialTheme.typography.labelLarge)
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search sketchbook…", style = MaterialTheme.typography.bodyMedium) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = extended.inkBorder,
                    unfocusedBorderColor = extended.inkBorder,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            DoodleWavyDivider(color = extended.inkBorder.copy(alpha = 0.45f))

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DoodleBuddyAvatar(size = 46.dp, mood = BuddyMood.CURIOUS)
                    Text(
                        text = "No doodles yet — start chatting!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(filtered, key = { it.id }) { conv ->
                        val isActive = conv.id == activeConversationId
                        DoodleCard(
                            containerColor = if (isActive) extended.accentSoft else MaterialTheme.colorScheme.surface,
                            shadowOffset = if (isActive) 2.5.dp else 1.5.dp,
                            borderWidth = if (isActive) 2.dp else 1.5.dp,
                            cornerRadius = 14.dp,
                            onClick = { onSelectConversation(conv) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = conv.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${conv.lastModelLabel.ifBlank { "Chat" }} · ${formatRelativeTime(conv.updatedAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                IconButton(
                                    onClick = { onTogglePin(conv) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.PushPin,
                                        contentDescription = "Pin conversation",
                                        tint = if (conv.isPinned) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onDelete(conv.id) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete conversation",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
