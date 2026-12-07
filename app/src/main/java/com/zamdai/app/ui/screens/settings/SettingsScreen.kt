package com.zamdai.app.ui.screens.settings

import androidx.biometric.BiometricManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zamdai.app.data.preferences.ThemeMode
import com.zamdai.app.ui.components.BuddyMood
import com.zamdai.app.ui.components.DoodleBuddyAvatar
import com.zamdai.app.ui.components.DoodleButton
import com.zamdai.app.ui.components.DoodleCard
import com.zamdai.app.ui.components.DoodleOutlinedButton
import com.zamdai.app.ui.components.DoodleWavyDivider
import com.zamdai.app.ui.components.formatFileSize
import com.zamdai.app.ui.components.sketchbookPaper
import com.zamdai.app.ui.theme.LocalZamdaiColors
import com.zamdai.app.ui.viewmodel.WorkspaceViewModel
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: WorkspaceViewModel,
    modifier: Modifier = Modifier,
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val genSettings by viewModel.generationSettings.collectAsStateWithLifecycle()
    val securitySettings by viewModel.securitySettings.collectAsStateWithLifecycle()
    val storage by viewModel.storageBreakdown.collectAsStateWithLifecycle()

    val extended = LocalZamdaiColors.current
    val context = LocalContext.current
    val canUseBiometrics = remember {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK,
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    var showPassphraseDialog by remember { mutableStateOf(false) }
    var showClearChatsConfirm by remember { mutableStateOf(false) }
    var systemPromptDraft by remember(genSettings.defaultSystemPrompt) {
        mutableStateOf(genSettings.defaultSystemPrompt)
    }

    LaunchedEffect(Unit) {
        viewModel.refreshStorage()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .sketchbookPaper()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DoodleBuddyAvatar(size = 42.dp, mood = BuddyMood.IDLE)
                    Column {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Sketchbook look, model tuning, vault lock & storage.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 1. Appearance
            item {
                SettingsCard(
                    title = "Paper & Ink Theme",
                    icon = Icons.Outlined.Palette,
                    badgeColor = extended.accentSoft,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = themeMode == mode
                            DoodleCard(
                                containerColor = if (selected) extended.accentSoft else MaterialTheme.colorScheme.surfaceVariant,
                                shadowOffset = if (selected) 2.5.dp else 1.dp,
                                cornerRadius = 13.dp,
                                onClick = { viewModel.setThemeMode(mode) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_mode_${mode.name.lowercase()}"),
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 11.dp, horizontal = 6.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 2. Security Lock
            item {
                SettingsCard(
                    title = "Secret Vault Lock",
                    icon = Icons.Outlined.Lock,
                    badgeColor = extended.blushSoft,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Passphrase App Lock", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Require your passphrase before opening ZAMDAI.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = securitySettings.isLockEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    showPassphraseDialog = true
                                } else {
                                    viewModel.disablePassphraseLock()
                                }
                            },
                            modifier = Modifier.testTag("security_lock_switch"),
                        )
                    }

                    if (securitySettings.isLockEnabled) {
                        DoodleWavyDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Lock when leaving app", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Automatically seal sketchbook when backgrounded.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = securitySettings.lockOnBackground,
                                onCheckedChange = viewModel::setLockOnBackground,
                            )
                        }
                        if (canUseBiometrics) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        Icons.Outlined.Fingerprint,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column {
                                        Text("Biometric Unlock", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Unlock quickly with fingerprint or face.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = securitySettings.isBiometricEnabled,
                                    onCheckedChange = viewModel::setBiometricEnabled,
                                )
                            }
                        }
                        DoodleOutlinedButton(
                            onClick = { showPassphraseDialog = true },
                            containerColor = extended.blushSoft,
                        ) {
                            Text("Change Passphrase", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Security,
                            contentDescription = null,
                            tint = extended.success,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "API keys encrypted via Android Keystore · Passphrases hashed with PBKDF2-SHA256.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 3. Generation Parameters
            item {
                SettingsCard(
                    title = "Brain Defaults",
                    icon = Icons.Outlined.Tune,
                    badgeColor = extended.butterSoft,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Temperature", style = MaterialTheme.typography.titleSmall)
                            Text(
                                String.format(Locale.US, "%.2f", genSettings.temperature),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = extended.success,
                            )
                        }
                        Slider(
                            value = genSettings.temperature,
                            onValueChange = { v -> viewModel.updateGenerationSettings { it.copy(temperature = v) } },
                            valueRange = 0f..1.5f,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Max Output Tokens", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${genSettings.maxTokens}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = extended.success,
                            )
                        }
                        Slider(
                            value = genSettings.maxTokens.toFloat(),
                            onValueChange = { v ->
                                viewModel.updateGenerationSettings { it.copy(maxTokens = (v.toInt() / 128) * 128) }
                            },
                            valueRange = 256f..8192f,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Prefer GPU for On-Device Models", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Uses OpenCL GPU backend with automatic CPU fallback.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = genSettings.preferGpuBackend,
                            onCheckedChange = { gpu ->
                                viewModel.updateGenerationSettings { it.copy(preferGpuBackend = gpu) }
                            },
                        )
                    }

                    DoodleWavyDivider()

                    OutlinedTextField(
                        value = systemPromptDraft,
                        onValueChange = { systemPromptDraft = it },
                        label = { Text("Default System Instruction") },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (systemPromptDraft != genSettings.defaultSystemPrompt) {
                        DoodleButton(
                            onClick = {
                                viewModel.updateGenerationSettings {
                                    it.copy(defaultSystemPrompt = systemPromptDraft.trim())
                                }
                            },
                        ) {
                            Text("Save Default Instruction", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // 4. Local Storage Breakdown
            item {
                SettingsCard(
                    title = "On-Device Storage",
                    icon = Icons.Outlined.Storage,
                    badgeColor = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    StorageRow("Open-Source Models", formatFileSize(storage.modelsBytes))
                    StorageRow("Media Gallery", formatFileSize(storage.galleryBytes))
                    StorageRow("Chat Attachments", formatFileSize(storage.attachmentsBytes))
                    StorageRow("Chats & Knowledge DB", formatFileSize(storage.databaseBytes))
                    StorageRow("Shader & Temp Cache", formatFileSize(storage.cacheBytes))
                    DoodleWavyDivider()
                    StorageRow("Total Private Footprint", formatFileSize(storage.totalBytes), bold = true)

                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DoodleOutlinedButton(
                            onClick = viewModel::clearCache,
                            containerColor = extended.butterSoft,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_clear_cache_button"),
                        ) {
                            Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear Cache", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                        DoodleOutlinedButton(
                            onClick = { showClearChatsConfirm = true },
                            containerColor = extended.blushSoft,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_clear_chats_button"),
                        ) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear Chats", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showPassphraseDialog) {
        PassphraseSetupDialog(
            onDismiss = { showPassphraseDialog = false },
            onConfirm = { pass ->
                viewModel.enablePassphraseLock(pass)
                showPassphraseDialog = false
            },
        )
    }

    if (showClearChatsConfirm) {
        AlertDialog(
            onDismissRequest = { showClearChatsConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Delete all conversations?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text("This permanently deletes all local chat threads and messages on this device. Your projects and downloaded models will remain intact.")
            },
            confirmButton = {
                DoodleButton(
                    onClick = {
                        viewModel.clearAllChats()
                        showClearChatsConfirm = false
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text("Delete All", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearChatsConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    badgeColor: Color,
    content: @Composable () -> Unit,
) {
    val extended = LocalZamdaiColors.current
    DoodleCard(
        containerColor = MaterialTheme.colorScheme.surface,
        shadowOffset = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = badgeColor,
                    border = BorderStroke(1.6.dp, extended.inkBorder),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            content()
        }
    }
}

@Composable
private fun StorageRow(label: String, value: String, bold: Boolean = false) {
    val extended = LocalZamdaiColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) extended.success else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PassphraseSetupDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Set App Passphrase", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose at least 4 characters. Stored locally as a salted PBKDF2-SHA256 hash.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pass,
                    onValueChange = {
                        pass = it
                        error = null
                    },
                    label = { Text("Passphrase") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = {
                        confirm = it
                        error = null
                    },
                    label = { Text("Confirm passphrase") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            DoodleButton(
                onClick = {
                    when {
                        pass.length < 4 -> error = "Passphrase must be at least 4 characters."
                        pass != confirm -> error = "Passphrases do not match."
                        else -> onConfirm(pass)
                    }
                },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text("Enable Lock", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
