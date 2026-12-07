package com.zamdai.app.ui.screens.lock

import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.zamdai.app.R
import com.zamdai.app.ui.components.DoodleButton
import com.zamdai.app.ui.components.DoodleCard
import com.zamdai.app.ui.components.DoodleOutlinedButton
import com.zamdai.app.ui.components.sketchbookPaper
import com.zamdai.app.ui.theme.LocalZamdaiColors

@Composable
fun LockScreen(
    biometricEnabled: Boolean,
    onVerifyPassphrase: (String) -> Boolean,
    onBiometricUnlocked: () -> Unit,
) {
    val extended = LocalZamdaiColors.current
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun triggerBiometric() {
        val activity = context as? FragmentActivity ?: return
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onBiometricUnlocked()
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock ZAMDAI")
            .setSubtitle("Authenticate to access your private sketchbook")
            .setNegativeButtonText("Use Passphrase")
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled) triggerBiometric()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .sketchbookPaper()
            .imePadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        DoodleCard(
            containerColor = MaterialTheme.colorScheme.surface,
            shadowOffset = 5.dp,
            cornerRadius = 24.dp,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(2.dp, extended.inkBorder),
                    modifier = Modifier
                        .size(126.dp)
                        .rotate(-1.5f),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_doodle_guard_buddy_1796661365588),
                        contentDescription = "Hand-drawn doodle cat guarding a sage padlock",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(18.dp)),
                    )
                }

                Text(
                    text = "Hold up! Secret Sketchbook",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Enter your local passphrase to unlock your private chats, docs, and API vault.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        errorMessage = null
                    },
                    label = { Text("Passphrase") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    isError = errorMessage != null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lock_passphrase_input"),
                )

                errorMessage?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                DoodleButton(
                    onClick = {
                        if (onVerifyPassphrase(input)) {
                            input = ""
                        } else {
                            errorMessage = "Nope! Wrong passphrase — try again."
                        }
                    },
                    enabled = input.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lock_unlock_button"),
                ) {
                    Text("Unlock", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }

                if (biometricEnabled) {
                    DoodleOutlinedButton(
                        onClick = ::triggerBiometric,
                        containerColor = extended.blushSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lock_biometric_button"),
                    ) {
                        Icon(Icons.Outlined.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Unlock with Biometrics", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
