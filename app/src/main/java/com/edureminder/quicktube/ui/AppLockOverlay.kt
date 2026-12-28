package com.edureminder.quicktube.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.edureminder.quicktube.core.common.PinHash
import com.edureminder.quicktube.core.data.SettingsRepository
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.model.AppSettings
import com.edureminder.quicktube.feature.tools.PinPad
import kotlinx.coroutines.launch

/** Full-screen App Lock overlay reusing the hardened PBKDF2 Vault PIN, lockout backoff, and BiometricPrompt. */
@Composable
fun AppLockOverlay(
    settings: AppSettings,
    settingsRepo: SettingsRepository,
    onUnlock: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()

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
            promptBiometricAppUnlock(
                activity = activity,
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

    QtGlassBackdrop {
    Box(
        Modifier.fillMaxSize().statusBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "DUO Tube Locked",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 48.dp),
            )
            PinPad(
                title = "Enter your PIN to unlock",
                lockoutUntilMs = settings.vaultLockoutUntilMs,
                onBiometricClick = onBiometric,
                onComplete = { entered ->
                    val now = System.currentTimeMillis()
                    if (now < settings.vaultLockoutUntilMs) return@PinPad false
                    val stored = settings.vaultPin
                    val ok = PinHash.matches(entered, stored)
                    if (ok) {
                        val upgrade = stored != null && !PinHash.isStrongHash(stored)
                        scope.launch {
                            settingsRepo.update {
                                it.copy(
                                    vaultPin = if (upgrade) PinHash.hash(entered) else it.vaultPin,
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

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun canAuthenticateBiometric(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    val bm = context.getSystemService(BiometricManager::class.java) ?: return false
    val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
    } else {
        @Suppress("DEPRECATION")
        bm.canAuthenticate()
    }
    return result == BiometricManager.BIOMETRIC_SUCCESS
}

private fun promptBiometricAppUnlock(
    activity: Activity,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
    val executor = ContextCompat.getMainExecutor(activity)
    BiometricPrompt.Builder(activity)
        .setTitle("Unlock DUO Tube")
        .setSubtitle("Verify your identity to continue")
        .setNegativeButton("Use PIN", executor) { _, _ -> }
        .build()
        .authenticate(
            CancellationSignal(),
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onSuccess()
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                    ) {
                        onError(errString?.toString() ?: "Biometric authentication failed")
                    }
                }
            },
        )
}
