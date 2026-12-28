package com.edureminder.quicktube.ui

import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edureminder.quicktube.core.common.PinHash
import com.edureminder.quicktube.core.data.SettingsRepository
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.model.AppSettings
import com.edureminder.quicktube.core.model.VaultAuthMode
import com.edureminder.quicktube.core.ui.VaultAuthPad
import com.edureminder.quicktube.core.ui.VaultRecoveryDialog
import com.edureminder.quicktube.core.ui.canAuthenticateBiometric
import com.edureminder.quicktube.core.ui.findActivity
import com.edureminder.quicktube.core.ui.promptDeviceBiometric
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Full-screen App Lock overlay supporting PIN, Pattern, Numeric, Password, biometric-first unlock, and recovery. */
@Composable
fun AppLockOverlay(
    settings: AppSettings,
    settingsRepo: SettingsRepository,
    onUnlock: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    var showRecovery by remember { mutableStateOf(false) }
    var resettingLock by remember { mutableStateOf(false) }
    var chosenResetMode by remember(settings.vaultAuthMode) { mutableStateOf(settings.vaultAuthMode) }

    DisposableEffect(activity, settings.screenshotProtection) {
        val window = activity?.window
        val hadSecure = window?.attributes?.flags?.and(WindowManager.LayoutParams.FLAG_SECURE) != 0
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            if (!hadSecure && !settings.screenshotProtection) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    val biometricAvailable = remember(context) { canAuthenticateBiometric(context) }
    val onBiometric = if (settings.vaultBiometricEnabled && biometricAvailable && activity != null) {
        {
            promptDeviceBiometric(
                activity = activity,
                title = "Unlock DUO Tube",
                subtitle = "Verify your identity to continue",
                negativeLabel = "Use lock code",
                onSuccess = {
                    scope.launch {
                        settingsRepo.update { it.copy(vaultFailedAttempts = 0, vaultLockoutUntilMs = 0L) }
                    }
                    onUnlock()
                },
                onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
            )
        }
    } else null

    val hasRecovery = !settings.vaultRecoveryHash.isNullOrBlank() ||
        (settings.vaultSecurityQuestion.isNotBlank() && !settings.vaultSecurityAnswerHash.isNullOrBlank())

    QtGlassBackdrop {
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "DUO Tube Locked",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 36.dp),
                )

                if (resettingLock) {
                    VaultAuthPad(
                        title = "Set a new lock",
                        mode = chosenResetMode,
                        confirmStep = true,
                        allowModeSwitch = true,
                        onModeChange = { chosenResetMode = it },
                        onComplete = { secret ->
                            scope.launch {
                                val hashed = withContext(Dispatchers.Default) { PinHash.hash(secret) }
                                settingsRepo.update {
                                    it.copy(
                                        vaultPin = hashed,
                                        vaultAuthMode = chosenResetMode,
                                        vaultFailedAttempts = 0,
                                        vaultLockoutUntilMs = 0L,
                                    )
                                }
                                onUnlock()
                            }
                            true
                        },
                    )
                } else {
                    val promptLabel = when (settings.vaultAuthMode) {
                        VaultAuthMode.PIN -> "Enter your PIN to unlock"
                        VaultAuthMode.PATTERN -> "Draw your pattern to unlock"
                        VaultAuthMode.NUMERIC -> "Enter your numeric code to unlock"
                        VaultAuthMode.PASSWORD -> "Enter your password to unlock"
                    }
                    VaultAuthPad(
                        title = promptLabel,
                        mode = settings.vaultAuthMode,
                        lockoutUntilMs = settings.vaultLockoutUntilMs,
                        autoBiometricPrompt = settings.vaultBiometricEnabled && biometricAvailable,
                        onBiometricClick = onBiometric,
                        onForgotClick = if (hasRecovery) { { showRecovery = true } } else null,
                        onComplete = { entered ->
                            val now = System.currentTimeMillis()
                            if (now < settings.vaultLockoutUntilMs) return@VaultAuthPad false
                            val stored = settings.vaultPin
                            val ok = PinHash.matches(entered, stored)
                            if (ok) {
                                val upgrade = stored != null && !PinHash.isStrongHash(stored)
                                scope.launch {
                                    val newHash = if (upgrade) withContext(Dispatchers.Default) { PinHash.hash(entered) } else stored
                                    settingsRepo.update {
                                        it.copy(
                                            vaultPin = newHash,
                                            vaultFailedAttempts = 0,
                                            vaultLockoutUntilMs = 0L,
                                        )
                                    }
                                }
                                onUnlock()
                                true
                            } else {
                                val next = settings.vaultFailedAttempts + 1
                                val cooldown = PinHash.lockoutDurationMs(next)
                                scope.launch {
                                    settingsRepo.update {
                                        it.copy(
                                            vaultFailedAttempts = next,
                                            vaultLockoutUntilMs = if (cooldown > 0L) now + cooldown else 0L,
                                        )
                                    }
                                }
                                false
                            }
                        },
                    )
                }
            }
        }
    }

    if (showRecovery) {
        VaultRecoveryDialog(
            securityQuestion = settings.vaultSecurityQuestion,
            hasRecoveryKey = !settings.vaultRecoveryHash.isNullOrBlank(),
            hasSecurityQuestion = settings.vaultSecurityQuestion.isNotBlank() && !settings.vaultSecurityAnswerHash.isNullOrBlank(),
            lockoutUntilMs = settings.vaultLockoutUntilMs,
            onVerify = { input ->
                val now = System.currentTimeMillis()
                if (now < settings.vaultLockoutUntilMs) return@VaultRecoveryDialog false
                val matchesKey = !settings.vaultRecoveryHash.isNullOrBlank() &&
                    PinHash.matches(PinHash.normalizeRecoveryKey(input), settings.vaultRecoveryHash)
                val matchesAnswer = !settings.vaultSecurityAnswerHash.isNullOrBlank() &&
                    PinHash.matches(PinHash.normalizeAnswer(input), settings.vaultSecurityAnswerHash)
                if (matchesKey || matchesAnswer) {
                    scope.launch {
                        settingsRepo.update { it.copy(vaultFailedAttempts = 0, vaultLockoutUntilMs = 0L) }
                    }
                    true
                } else {
                    val next = settings.vaultFailedAttempts + 1
                    val cooldown = PinHash.lockoutDurationMs(next)
                    scope.launch {
                        settingsRepo.update {
                            it.copy(
                                vaultFailedAttempts = next,
                                vaultLockoutUntilMs = if (cooldown > 0L) now + cooldown else 0L,
                            )
                        }
                    }
                    false
                }
            },
            onRecovered = {
                showRecovery = false
                resettingLock = true
            },
            onDismiss = { showRecovery = false },
        )
    }
}
