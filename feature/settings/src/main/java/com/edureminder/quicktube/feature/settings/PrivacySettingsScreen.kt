package com.edureminder.quicktube.feature.settings

import android.webkit.CookieManager
import android.webkit.WebStorage
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.core.common.PinHash
import com.edureminder.quicktube.core.designsystem.IconTile
import com.edureminder.quicktube.core.designsystem.QtCard
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.model.SearchEngine
import com.edureminder.quicktube.core.model.VaultAuthMode
import com.edureminder.quicktube.core.ui.VaultAuthPad
import com.edureminder.quicktube.core.ui.canAuthenticateBiometric
import com.edureminder.quicktube.core.ui.findActivity
import com.edureminder.quicktube.core.ui.promptDeviceBiometric
import com.edureminder.quicktube.core.ui.readableWidth
import org.koin.compose.viewmodel.koinViewModel

private val ShieldGreen = Color(0xFF2FCB7A)
private val VaultPink = Color(0xFFFF5C93)
private val PrivacyAmber = Color(0xFFFFB020)

private enum class ProtectedPrivacyAction {
    DISABLE_APP_LOCK,
    CYCLE_AUTO_LOCK_TIMEOUT,
    DISABLE_SCREEN_PRIVACY,
    DISABLE_VAULT_BACKGROUND_LOCK,
}

@Composable
fun PrivacySettingsScreen(onBack: () -> Unit, onOpenVault: () -> Unit) {
    val vm = koinViewModel<SettingsViewModel>()
    val s by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var showClearData by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<ProtectedPrivacyAction?>(null) }

    val pinStatus = if (s.vaultPin.isNullOrBlank()) "Not set yet" else "Protected"
    val biometricAvailable = remember(context) { canAuthenticateBiometric(context) }

    fun applyProtectedAction(action: ProtectedPrivacyAction) {
        when (action) {
            ProtectedPrivacyAction.DISABLE_APP_LOCK -> {
                vm.update { it.copy(appLockEnabled = false) }
                Toast.makeText(context, "App Lock turned off", Toast.LENGTH_SHORT).show()
            }
            ProtectedPrivacyAction.CYCLE_AUTO_LOCK_TIMEOUT -> {
                val next = when (s.appLockTimeoutSec) { 0 -> 60; 60 -> 300; else -> 0 }
                vm.update { it.copy(appLockTimeoutSec = next) }
            }
            ProtectedPrivacyAction.DISABLE_SCREEN_PRIVACY -> {
                vm.update { it.copy(screenshotProtection = false) }
            }
            ProtectedPrivacyAction.DISABLE_VAULT_BACKGROUND_LOCK -> {
                vm.update { it.copy(vaultAutoLockOnBackground = false) }
            }
        }
    }

    Scaffold(topBar = { QtTopBar("Privacy & Security", onBack) }) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().readableWidth().padding(pad),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(ShieldGreen.copy(alpha = 0.20f), MaterialTheme.colorScheme.surfaceContainerLow),
                            ),
                        )
                        .border(1.dp, ShieldGreen.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconTile(QtIcons.Shield, tint = ShieldGreen, size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Private by design", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "No tracking or analytics. Your downloads, history, and Vault stay on your device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item { GroupLabel("App protection") }
            item {
                val timeoutLabel = when (s.appLockTimeoutSec) {
                    0 -> "Immediately"
                    60 -> "After 1 min"
                    300 -> "After 5 min"
                    else -> "${s.appLockTimeoutSec}s"
                }
                QtCard {
                    SwitchRow(
                        title = "App Lock",
                        summary = if (s.vaultPin.isNullOrBlank()) "Create a Vault lock first to protect app launch" else "Require fingerprint or lock code every time you open DUO Tube",
                        checked = s.appLockEnabled && !s.vaultPin.isNullOrBlank(),
                        icon = QtIcons.Lock,
                    ) { enable ->
                        if (enable) {
                            if (s.vaultPin.isNullOrBlank()) {
                                Toast.makeText(context, "Create a Vault lock first", Toast.LENGTH_SHORT).show()
                                onOpenVault()
                            } else {
                                vm.update { it.copy(appLockEnabled = true) }
                            }
                        } else {
                            if (!s.vaultPin.isNullOrBlank()) {
                                pendingAction = ProtectedPrivacyAction.DISABLE_APP_LOCK
                            } else {
                                vm.update { it.copy(appLockEnabled = false) }
                            }
                        }
                    }
                    if (s.appLockEnabled && !s.vaultPin.isNullOrBlank()) {
                        RowDivider()
                        NavRow(QtIcons.Schedule, "Auto-lock delay", timeoutLabel, tint = PrivacyAmber) {
                            pendingAction = ProtectedPrivacyAction.CYCLE_AUTO_LOCK_TIMEOUT
                        }
                    }
                    RowDivider()
                    SwitchRow(
                        title = "Hide app preview & screenshots",
                        summary = "Blur recent-apps thumbnail and block screenshots across the app",
                        checked = s.screenshotProtection,
                        icon = QtIcons.Shield,
                    ) { v ->
                        if (!v && s.appLockEnabled && !s.vaultPin.isNullOrBlank()) {
                            pendingAction = ProtectedPrivacyAction.DISABLE_SCREEN_PRIVACY
                        } else {
                            vm.update { it.copy(screenshotProtection = v) }
                        }
                    }
                    RowDivider()
                    SwitchRow(
                        title = "Auto-lock Vault in background",
                        summary = "Immediately lock Vault when DUO Tube leaves the screen",
                        checked = s.vaultAutoLockOnBackground,
                        icon = QtIcons.Lock,
                    ) { v ->
                        if (!v && !s.vaultPin.isNullOrBlank()) {
                            pendingAction = ProtectedPrivacyAction.DISABLE_VAULT_BACKGROUND_LOCK
                        } else {
                            vm.update { it.copy(vaultAutoLockOnBackground = v) }
                        }
                    }
                    RowDivider()
                    NavRow(QtIcons.Lock, "Vault & lock settings", pinStatus, tint = VaultPink, onClick = onOpenVault)
                }
            }
            item { GroupLabel("Browser") }
            item {
                QtCard {
                    NavRow(QtIcons.Search, "Browser search engine", s.browserSearchEngine.label, tint = ShieldGreen) {
                        val all = SearchEngine.entries
                        val next = all[(all.indexOf(s.browserSearchEngine) + 1) % all.size]
                        vm.update { it.copy(browserSearchEngine = next) }
                    }
                    RowDivider()
                    NavRow(QtIcons.Delete, "Clear website data", "Remove saved cookies and browsing storage", tint = PrivacyAmber) {
                        showClearData = true
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    pendingAction?.let { action ->
        Dialog(
            onDismissRequest = { pendingAction = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            QtGlassBackdrop {
                Box(Modifier.fillMaxSize()) {
                    val onBiometric = if (s.vaultBiometricEnabled && biometricAvailable && activity != null) {
                        {
                            promptDeviceBiometric(
                                activity = activity,
                                title = "Verify identity",
                                subtitle = "Confirm before changing App Lock settings",
                                negativeLabel = "Use lock code",
                                onSuccess = {
                                    vm.update { it.copy(vaultFailedAttempts = 0, vaultLockoutUntilMs = 0L) }
                                    pendingAction = null
                                    applyProtectedAction(action)
                                },
                                onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
                            )
                        }
                    } else null

                    Column(Modifier.fillMaxSize()) {
                        QtTopBar("Verify identity", onBack = { pendingAction = null })
                        val label = when (s.vaultAuthMode) {
                            VaultAuthMode.PIN -> "Enter your PIN to continue"
                            VaultAuthMode.PATTERN -> "Draw your pattern to continue"
                            VaultAuthMode.NUMERIC -> "Enter your numeric code to continue"
                            VaultAuthMode.PASSWORD -> "Enter your password to continue"
                        }
                        VaultAuthPad(
                            title = label,
                            mode = s.vaultAuthMode,
                            lockoutUntilMs = s.vaultLockoutUntilMs,
                            autoBiometricPrompt = s.vaultBiometricEnabled && biometricAvailable,
                            onBiometricClick = onBiometric,
                            onComplete = { entered ->
                                val now = System.currentTimeMillis()
                                if (now < s.vaultLockoutUntilMs) return@VaultAuthPad false
                                val ok = PinHash.matches(entered, s.vaultPin)
                                if (ok) {
                                    vm.update { it.copy(vaultFailedAttempts = 0, vaultLockoutUntilMs = 0L) }
                                    pendingAction = null
                                    applyProtectedAction(action)
                                    true
                                } else {
                                    val next = s.vaultFailedAttempts + 1
                                    val cooldown = PinHash.lockoutDurationMs(next)
                                    vm.update {
                                        it.copy(
                                            vaultFailedAttempts = next,
                                            vaultLockoutUntilMs = if (cooldown > 0L) now + cooldown else 0L,
                                        )
                                    }
                                    false
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showClearData) {
        AlertDialog(
            onDismissRequest = { showClearData = false },
            title = { Text("Clear website data?") },
            text = { Text("This clears all saved website cookies and browsing storage.") },
            confirmButton = {
                TextButton(onClick = {
                    showClearData = false
                    CookieManager.getInstance().removeAllCookies(null)
                    CookieManager.getInstance().flush()
                    WebStorage.getInstance().deleteAllData()
                    Toast.makeText(context, "Website data cleared", Toast.LENGTH_SHORT).show()
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearData = false }) { Text("Cancel") }
            },
        )
    }
}
