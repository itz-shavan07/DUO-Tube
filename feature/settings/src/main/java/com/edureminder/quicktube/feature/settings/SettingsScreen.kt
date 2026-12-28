package com.edureminder.quicktube.feature.settings

import com.edureminder.quicktube.core.ui.readableWidth
import kotlinx.coroutines.launch
import com.edureminder.quicktube.core.designsystem.LocalBottomBarHeight
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
    val recycleBin: () -> Unit,
    val deletedHistory: () -> Unit,
    val statusSaver: () -> Unit,
    val vault: () -> Unit,
    val mediaTrimmer: () -> Unit,
    val storageClean: () -> Unit,
    val largeFiles: () -> Unit,
    val region: () -> Unit,
    val about: () -> Unit,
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
    LazyColumn(Modifier.fillMaxSize().readableWidth().statusBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp + LocalBottomBarHeight.current)) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 24.dp, top = 18.dp, bottom = 6.dp))
        }
        item { AppearanceBanner(onClick = actions.theme) }
        item { GroupLabel("General") }
        item {
            QtCard {
                NavRow(QtIcons.Download, "Download settings", "Path, speed limit, tasks", tint = Blue, onClick = actions.downloadSettings)
                RowDivider()
                NavRow(QtIcons.PlayCircle, "Player", "Resume, history, gestures, picture-in-picture", tint = Green, onClick = actions.playerSettings)
                RowDivider()
                NavRow(QtIcons.Notifications, "Notification settings", tint = Orange, onClick = actions.notificationSettings)
                RowDivider()
                NavRow(QtIcons.Palette, "Appearance", trailing = when (s.themeMode) {
                    ThemeMode.SYSTEM -> "System"; ThemeMode.LIGHT -> "Light"; ThemeMode.DARK -> "Dark"
                }, tint = Purple, onClick = actions.theme)
                RowDivider()
                NavRow(QtIcons.Public, "Content region", trailing = s.contentRegion.ifBlank { "Auto" }, tint = Teal, onClick = actions.region)
                RowDivider()
                SwitchRow("Recommended on home", "Show videos picked for you (or trending) on the Download tab", s.showTrending, QtIcons.TrendingUp) { v ->
                    vm.update { it.copy(showTrending = v) }
                }
            }
        }
        item { GroupLabel("Download tools") }
        item {
            QtCard {
                NavRow(QtIcons.RestoreFromTrash, "Recover deleted files", trailing = if (trash > 0) "$trash" else null, tint = Green, onClick = actions.recycleBin)
                RowDivider()
                NavRow(QtIcons.History, "Deleted downloads", "Download again anything no longer on this phone", tint = Blue, onClick = actions.deletedHistory)
                RowDivider()
                NavRow(QtIcons.Lock, "Vault", "Hide private files behind a PIN", tint = Pink, onClick = actions.vault)
                RowDivider()
                NavRow(QtIcons.ContentCut, "Media trimmer", "Cut video clips or make M4A ringtones", tint = Orange, onClick = actions.mediaTrimmer)
            }
        }
        item { GroupLabel("Privacy") }
        item {
            QtCard {
                NavRow(
                    QtIcons.Shield,
                    "Privacy & Security",
                    "Screenshot lock, Vault auto-lock, HTTPS policy, clear data",
                    tint = Green,
                    onClick = actions.privacySettings,
                )
            }
        }
        item { GroupLabel("Info") }
        item {
            QtCard {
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
private fun AppearanceBanner(onClick: () -> Unit) {
    val ex = LocalQtExtras.current
    Row(
        Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(ex.brand)
            .pressable(scaleDown = 0.98f, onClick = onClick).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Make it yours", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimary)
            Text("Pick a colour theme, dark or light", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f))
        }
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
            Icon(QtIcons.Palette, null, tint = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

fun appVersion(context: android.content.Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
