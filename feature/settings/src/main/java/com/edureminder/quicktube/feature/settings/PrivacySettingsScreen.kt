package com.edureminder.quicktube.feature.settings

import android.webkit.CookieManager
import android.webkit.WebStorage
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.core.common.PinHash
import com.edureminder.quicktube.core.designsystem.QtCard
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.ui.readableWidth
import org.koin.compose.viewmodel.koinViewModel

private val ShieldGreen = Color(0xFF2FCB7A)
private val VaultPink = Color(0xFFFF5C93)
private val PrivacyAmber = Color(0xFFFFB020)

@Composable
fun PrivacySettingsScreen(onBack: () -> Unit, onOpenVault: () -> Unit) {
    val vm = koinViewModel<SettingsViewModel>()
    val s by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showClearData by remember { mutableStateOf(false) }

    val pinStatus = when {
        s.vaultPin.isNullOrBlank() -> "Not set yet"
        PinHash.isStrongHash(s.vaultPin!!) -> "PBKDF2-HMAC-SHA256 protected"
        else -> "Will upgrade on next unlock"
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
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(ShieldGreen.copy(alpha = 0.20f), MaterialTheme.colorScheme.surfaceContainerLow),
                            ),
                        )
                        .border(1.dp, ShieldGreen.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    com.edureminder.quicktube.core.designsystem.IconTile(QtIcons.Shield, tint = ShieldGreen, size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Zero-tracking build", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "No analytics or crash-reporting SDKs. TLS certificate checks stay enforced across network calls.",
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
                        title = "App Lock (PIN / biometrics)",
                        summary = if (s.vaultPin.isNullOrBlank()) "Set a Vault PIN first to enable whole-app lock" else "Require PIN or biometrics to open DUO Tube",
                        checked = s.appLockEnabled && !s.vaultPin.isNullOrBlank(),
                        icon = QtIcons.Lock,
                    ) { enable ->
                        if (enable && s.vaultPin.isNullOrBlank()) {
                            Toast.makeText(context, "Create a Vault PIN first", Toast.LENGTH_SHORT).show()
                            onOpenVault()
                        } else {
                            vm.update { it.copy(appLockEnabled = enable) }
                        }
                    }
                    if (s.appLockEnabled && !s.vaultPin.isNullOrBlank()) {
                        RowDivider()
                        NavRow(QtIcons.Schedule, "Auto-lock delay", timeoutLabel, tint = PrivacyAmber) {
                            val next = when (s.appLockTimeoutSec) { 0 -> 60; 60 -> 300; else -> 0 }
                            vm.update { it.copy(appLockTimeoutSec = next) }
                        }
                    }
                    RowDivider()
                    SwitchRow(
                        title = "Block screenshots & recents",
                        summary = "Enable FLAG_SECURE across the whole app (always on inside Vault)",
                        checked = s.screenshotProtection,
                        icon = QtIcons.Shield,
                    ) { v -> vm.update { it.copy(screenshotProtection = v) } }
                    RowDivider()
                    SwitchRow(
                        title = "Auto-lock Vault in background",
                        summary = "Immediately lock Vault whenever DUO Tube leaves the screen",
                        checked = s.vaultAutoLockOnBackground,
                        icon = QtIcons.Lock,
                    ) { v -> vm.update { it.copy(vaultAutoLockOnBackground = v) } }
                    RowDivider()
                    SwitchRow(
                        title = "Encrypt newly vaulted files (AES-256)",
                        summary = "Hardware Keystore AES-256-GCM encryption at rest for files up to 24 MB",
                        checked = s.vaultEncryptFiles,
                        icon = QtIcons.Shield,
                    ) { v -> vm.update { it.copy(vaultEncryptFiles = v) } }
                    RowDivider()
                    NavRow(QtIcons.Lock, "Vault", pinStatus, tint = VaultPink, onClick = onOpenVault)
                }
            }
            item { GroupLabel("Browser & network") }
            item {
                QtCard {
                    NavRow(QtIcons.Search, "Browser search engine", s.browserSearchEngine.label, tint = ShieldGreen) {
                        val all = com.edureminder.quicktube.core.model.SearchEngine.entries
                        val next = all[(all.indexOf(s.browserSearchEngine) + 1) % all.size]
                        vm.update { it.copy(browserSearchEngine = next) }
                    }
                    RowDivider()
                    NavRow(QtIcons.Shield, "HTTPS-only network policy", "System CAs only · cleartext disabled by default", tint = ShieldGreen, onClick = {})
                    RowDivider()
                    NavRow(QtIcons.Delete, "Clear website data", "Remove saved cookies and WebView local storage", tint = PrivacyAmber) {
                        showClearData = true
                    }
                }
            }
            item { GroupLabel("Security audit summary") }
            item {
                QtCard {
                    NavRow(QtIcons.Info, "APK update verification", "Trusted GitHub HTTPS redirects + signing certificate match", tint = ShieldGreen, onClick = {})
                    RowDivider()
                    NavRow(QtIcons.Info, "Scoped FileProvider", "Internal app data, databases, and Vault are excluded", tint = ShieldGreen, onClick = {})
                    RowDivider()
                    NavRow(QtIcons.Info, "MediaSession guard", "External controllers cannot load local file:// URIs", tint = ShieldGreen, onClick = {})
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showClearData) {
        AlertDialog(
            onDismissRequest = { showClearData = false },
            title = { Text("Clear website data?") },
            text = { Text("This clears all saved website cookies and WebView local storage. You may be signed out of websites opened in the DUO browser.") },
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
