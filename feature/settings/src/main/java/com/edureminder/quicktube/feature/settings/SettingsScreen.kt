package com.edureminder.quicktube.feature.settings

import com.edureminder.quicktube.core.ui.readableWidth
import kotlinx.coroutines.launch
import com.edureminder.quicktube.core.designsystem.LocalBottomBarHeight
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.QtCard
import com.edureminder.quicktube.core.designsystem.icon.BrandIcons
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.pressable
import com.edureminder.quicktube.core.model.ThemeMode
import org.koin.compose.viewmodel.koinViewModel

class SettingsActions(
    val downloadSettings: () -> Unit,
    val playerSettings: () -> Unit,
    val notificationSettings: () -> Unit,
    val theme: () -> Unit,
    val privacySettings: () -> Unit,
    val backup: () -> Unit,
    val youtubeAccount: () -> Unit,
    val spotifyAccount: () -> Unit = {},
    val recycleBin: () -> Unit,
    val deletedHistory: () -> Unit,
    val statusSaver: () -> Unit,
    val vault: () -> Unit,
    val mediaTrimmer: () -> Unit,
    val storageClean: () -> Unit,
    val largeFiles: () -> Unit,
    val region: () -> Unit,
    val about: () -> Unit,
    val matrixChat: () -> Unit = {},
    val replayTutorial: () -> Unit = {},
)

private val Blue = Color(0xFF4C8DFF)
private val Orange = Color(0xFFFF8A3D)
private val Purple = Color(0xFF9B7BFF)
private val Green = Color(0xFF2FCB7A)
private val Pink = Color(0xFFFF5C93)
private val Teal = Color(0xFF1FC8C8)
private val Amber = Color(0xFFFFB020)

@Composable
fun SettingsScreen(actions: SettingsActions) {
    val vm = koinViewModel<SettingsViewModel>()
    val s by vm.settings.collectAsStateWithLifecycle()
    val trash by vm.trashCount.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var updateStatus by remember { mutableStateOf("Tap to check for updates") }
    var checkingUpdate by remember { mutableStateOf(false) }
    var availableReleaseUrl by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize().readableWidth().statusBarsPadding(), contentPadding = PaddingValues(bottom = 28.dp + LocalBottomBarHeight.current)) {
        item {
            Text(
                "Settings",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 4.dp),
            )
        }
        item { AppearanceBanner(onClick = actions.theme) }
        item {
            val locked = s.appLockEnabled && !s.vaultPin.isNullOrBlank()
            val pinSet = !s.vaultPin.isNullOrBlank()
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 4.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
            ) {
                QuickStatusCard(
                    title = "Privacy",
                    status = if (locked || s.screenshotProtection) "Protected" else "Review",
                    active = locked || s.screenshotProtection,
                    icon = QtIcons.Shield,
                    tint = Green,
                    modifier = Modifier.weight(1f),
                    onClick = actions.privacySettings,
                )
                QuickStatusCard(
                    title = "Vault",
                    status = if (pinSet) "Locked" else "Set lock",
                    active = pinSet,
                    icon = QtIcons.Lock,
                    tint = Pink,
                    modifier = Modifier.weight(1f),
                    onClick = actions.vault,
                )
            }
        }
        item { GroupLabel("Accounts") }
        item {
            QtCard {
                NavRow(
                    icon = com.edureminder.quicktube.core.designsystem.icon.BrandIcons.YouTube,
                    title = if (s.youtubeAccountConnected) s.youtubeAccountName.ifBlank { "YouTube Account" } else "Connect YouTube",
                    summary = if (s.youtubeAccountConnected) {
                        s.youtubeAccountHandle.ifBlank { "Signed in · personalized feed active" }
                    } else {
                        "Sync your YouTube Home feed & channels"
                    },
                    trailing = if (s.youtubeAccountConnected) "Live" else "Connect",
                    tint = Color(0xFFFF2442),
                    onClick = actions.youtubeAccount,
                )
                RowDivider()
                NavRow(
                    icon = QtIcons.MusicNote,
                    title = if (s.spotifyAccountConnected) s.spotifyAccountName.ifBlank { "Spotify Account" } else "Connect Spotify",
                    summary = if (s.spotifyAccountConnected) {
                        "Signed in on this device"
                    } else {
                        "Direct sign-in — no API key needed"
                    },
                    trailing = if (s.spotifyAccountConnected) "Live" else "Connect",
                    tint = Color(0xFF1DB954),
                    onClick = actions.spotifyAccount,
                )
            }
        }
        item { GroupLabel("Private messaging") }
        item {
            QtCard {
                NavRow(
                    QtIcons.Lock,
                    "Private Chat (Matrix)",
                    "End-to-end encrypted rooms & calls",
                    tint = Purple,
                    onClick = actions.matrixChat,
                )
            }
        }
        item { GroupLabel("Preferences") }
        item {
            QtCard {
                NavRow(QtIcons.Download, "Download settings", "Path, speed limit, parallel tasks", tint = Blue, onClick = actions.downloadSettings)
                RowDivider()
                NavRow(QtIcons.PlayCircle, "Player", "Resume, history, gestures & PiP", tint = Green, onClick = actions.playerSettings)
                RowDivider()
                NavRow(QtIcons.Notifications, "Notifications", "Progress, completed & updates", tint = Orange, onClick = actions.notificationSettings)
                RowDivider()
                NavRow(
                    QtIcons.Palette,
                    "Appearance",
                    trailing = when (s.themeMode) {
                        ThemeMode.SYSTEM -> "System"
                        ThemeMode.LIGHT -> "Light"
                        ThemeMode.DARK -> "Dark"
                    },
                    tint = Purple,
                    onClick = actions.theme,
                )
                RowDivider()
                NavRow(QtIcons.Public, "Content region", trailing = s.contentRegion.ifBlank { "Auto" }, tint = Teal, onClick = actions.region)
                RowDivider()
                SwitchRow(
                    title = "Recommended on home",
                    summary = "Show trending & picked videos on Home",
                    checked = s.showTrending,
                    icon = QtIcons.TrendingUp,
                    tint = Amber,
                ) { v ->
                    vm.update { it.copy(showTrending = v) }
                }
            }
        }
        item { GroupLabel("Media & tools") }
        item {
            QtCard {
                NavRow(QtIcons.Downloading, "Status Saver", "Save WhatsApp photos & videos", tint = Green, onClick = actions.statusSaver)
                RowDivider()
                NavRow(QtIcons.RestoreFromTrash, "Recover deleted files", trailing = if (trash > 0) "$trash" else null, tint = Teal, onClick = actions.recycleBin)
                RowDivider()
                NavRow(QtIcons.History, "Deleted downloads", "Re-download items no longer on device", tint = Blue, onClick = actions.deletedHistory)
                RowDivider()
                NavRow(QtIcons.Lock, "Vault", "Hide private videos, music & photos", trailing = if (!s.vaultPin.isNullOrBlank()) "Active" else null, tint = Pink, onClick = actions.vault)
                RowDivider()
                NavRow(QtIcons.ContentCut, "Media trimmer", "Cut video clips or create M4A ringtones", tint = Orange, onClick = actions.mediaTrimmer)
                RowDivider()
                NavRow(QtIcons.CleaningServices, "Storage cleaner", "Clear app cache & temp files", tint = Teal, onClick = actions.storageClean)
                RowDivider()
                NavRow(QtIcons.Storage, "Large files", "Find heavy media taking space", tint = Amber, onClick = actions.largeFiles)
            }
        }
        item { GroupLabel("Privacy & security") }
        item {
            val shieldStatus = if ((s.appLockEnabled && !s.vaultPin.isNullOrBlank()) || s.screenshotProtection) "Active" else null
            QtCard {
                NavRow(
                    QtIcons.Shield,
                    "Privacy & Security",
                    "App Lock, screen privacy, search engine",
                    trailing = shieldStatus,
                    tint = Green,
                    onClick = actions.privacySettings,
                )
                RowDivider()
                NavRow(
                    QtIcons.CloudUpload,
                    "Backup & restore",
                    "Encrypted .duobak backups & JSON export",
                    tint = Blue,
                    onClick = actions.backup,
                )
            }
        }
        item { GroupLabel("Help & info") }
        item {
            QtCard {
                NavRow(
                    QtIcons.Help,
                    "App tour & tips",
                    "Replay the quick start guide for DUO Tube",
                    tint = Purple,
                    onClick = actions.replayTutorial,
                )
                RowDivider()
                NavRow(QtIcons.Feedback, "Feedback", tint = Orange) {
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                        .putExtra(Intent.EXTRA_SUBJECT, "DUO feedback"), "Send feedback"))
                }
                RowDivider()
                NavRow(QtIcons.Share, "Share DUO", "Official DUO Tube release page", tint = Green) {
                    val shareText = "DUO Tube — official downloads: https://github.com/itz-shavan07/DUO-Tube/releases"
                    runCatching {
                        context.startActivity(Intent.createChooser(
                            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText),
                            "Share DUO Tube",
                        ))
                    }
                }
                RowDivider()
                NavRow(QtIcons.Refresh, "Check for updates", updateStatus, tint = Teal) {
                    val updateUrl = availableReleaseUrl
                    if (updateUrl != null) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(updateUrl))) }
                    } else if (!checkingUpdate) {
                        checkingUpdate = true
                        updateStatus = "Checking GitHub releases…"
                        scope.launch {
                            try {
                                val release = fetchLatestStableRelease()
                                availableReleaseUrl = null
                                updateStatus = if (release == null) "No stable release found" else when (compareVersions(appVersion(context), release.tag)) {
                                    null -> "Latest stable: ${release.tag}"
                                    -1 -> { availableReleaseUrl = release.url; "Update available: ${release.tag} · Tap to open" }
                                    else -> "You're up to date · ${release.tag}"
                                }
                            } catch (_: Exception) {
                                updateStatus = "Network error · Tap to retry"
                            } finally {
                                checkingUpdate = false
                            }
                        }
                    }
                }
                RowDivider()
                NavRow(QtIcons.Info, "About", trailing = "v" + appVersion(context), tint = Blue, onClick = actions.about)
            }
        }
    }
}

@Composable
private fun QuickStatusCard(
    title: String,
    status: String,
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier
            .clip(shape)
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(tint.copy(alpha = 0.14f), MaterialTheme.colorScheme.surfaceContainerLow),
                ),
            )
            .border(1.dp, tint.copy(alpha = 0.22f), shape)
            .pressable(scaleDown = 0.96f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.edureminder.quicktube.core.designsystem.IconTile(icon, tint = tint, size = 40.dp)
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(
                status,
                style = MaterialTheme.typography.bodySmall,
                color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AppearanceBanner(onClick: () -> Unit) {
    val ex = LocalQtExtras.current
    val shape = RoundedCornerShape(26.dp)
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 14.dp).fillMaxWidth()
            .clip(shape)
            .background(ex.brand)
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
            .pressable(scaleDown = 0.98f, onClick = onClick)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Make it yours", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimary)
            Text("Pick an accent colour, AMOLED dark or light mode", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f), modifier = Modifier.padding(top = 2.dp))
        }
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.22f))
                .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(QtIcons.Palette, null, tint = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

fun appVersion(context: android.content.Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
