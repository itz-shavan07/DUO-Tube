package com.edureminder.quicktube.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.edureminder.quicktube.core.designsystem.GlassCard
import com.edureminder.quicktube.core.designsystem.IconTile
import com.edureminder.quicktube.core.designsystem.LocalBottomBarHeight
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.QtCard
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.icon.BrandIcons
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.liquidGlass
import com.edureminder.quicktube.core.designsystem.pressable
import com.edureminder.quicktube.core.model.ThemeMode
import com.edureminder.quicktube.core.ui.readableWidth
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
    val library: () -> Unit = {},
    val watchHistory: () -> Unit = {},
    val subscriptions: () -> Unit = {},
    val playlists: () -> Unit = {},
    val update: () -> Unit = {},
    val helpCenter: () -> Unit = {},
)

private val Blue = Color(0xFF4C8DFF)
private val Orange = Color(0xFFFF8A3D)
private val Purple = Color(0xFF9B7BFF)
private val Green = Color(0xFF2FCB7A)
private val Pink = Color(0xFFFF5C93)
private val Teal = Color(0xFF1FC8C8)
private val Amber = Color(0xFFFFB020)

/**
 * Centralized Glassmorphism 'Me' hub: Account + theme switcher card, 4-icon primary row
 * (My Files, History, Subscriptions, Playlists), secondary tools grid (Share, Update, Feedback,
 * Help Center, Junk Clean, Vault), and full Settings groups below.
 */
@Composable
fun SettingsScreen(actions: SettingsActions) {
    val vm = koinViewModel<SettingsViewModel>()
    val s by vm.settings.collectAsStateWithLifecycle()
    val trash by vm.trashCount.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val version = appVersion(context)
    val ex = LocalQtExtras.current
    val isAmoledDark = s.themeMode == ThemeMode.DARK && s.amoled

    LazyColumn(
        Modifier.fillMaxSize().readableWidth().statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 28.dp + LocalBottomBarHeight.current),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Me", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "v$version",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .liquidGlass(RoundedCornerShape(50), QtGlassIntensity.SUBTLE)
                        .pressable(scaleDown = 0.94f, onClick = actions.about)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        // Top Account Card with quick AMOLED Dark / Light theme switcher
        item {
            GlassCard(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                radius = 26.dp,
                intensity = QtGlassIntensity.ELEVATED,
                tint = if (s.youtubeAccountConnected) ex.brandStart else null,
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .pressable(scaleDown = 0.985f, onClick = actions.youtubeAccount)
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (s.youtubeAccountConnected && s.youtubeAccountAvatar.isNotBlank()) {
                        AsyncImage(
                            model = s.youtubeAccountAvatar,
                            contentDescription = "Account avatar",
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, ex.brandStart.copy(alpha = 0.65f), CircleShape),
                        )
                    } else {
                        Box(
                            Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(ex.brand)
                                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(QtIcons.Person, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(28.dp))
                        }
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)) {
                        Text(
                            if (s.youtubeAccountConnected) s.youtubeAccountName.ifBlank { "YouTube Connected" } else "Sign in / Profile",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (s.youtubeAccountConnected) s.youtubeAccountHandle.ifBlank { "Synced recommendations active" }
                            else "Connect YouTube to sync feed & channels",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // One-tap AMOLED Dark <-> Light toggle
                    Row(
                        Modifier
                            .liquidGlass(RoundedCornerShape(50), QtGlassIntensity.PROMINENT)
                            .pressable(scaleDown = 0.92f, haptic = true) {
                                vm.update { cur ->
                                    if (cur.themeMode == ThemeMode.LIGHT) cur.copy(themeMode = ThemeMode.DARK, amoled = true)
                                    else cur.copy(themeMode = ThemeMode.LIGHT)
                                }
                            }
                            .padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            if (s.themeMode == ThemeMode.LIGHT) QtIcons.DarkMode else QtIcons.LightMode,
                            if (isAmoledDark) "Switch to Light" else "Switch to AMOLED Dark",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            if (s.themeMode == ThemeMode.LIGHT) "AMOLED" else "Light",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        // Primary Action Row (4 Glass Icons)
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrimaryMeIcon("My Files", QtIcons.Folder, Blue, Modifier.weight(1f), actions.library)
                PrimaryMeIcon("History", QtIcons.History, Orange, Modifier.weight(1f), actions.watchHistory)
                PrimaryMeIcon("Subs", QtIcons.Subscriptions, Color(0xFFFF2442), Modifier.weight(1f), actions.subscriptions)
                PrimaryMeIcon("Playlists", QtIcons.PlaylistPlay, Purple, Modifier.weight(1f), actions.playlists)
            }
        }

        // Secondary Tools Grid (3x2 compact Glass cards)
        item {
            GroupLabel("Quick tools")
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToolGridCard("Share", QtIcons.Share, Green, Modifier.weight(1f)) {
                        val shareText = "DUO Tube — official downloads: https://github.com/itz-shavan07/DUO-Tube/releases"
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText),
                                    "Share DUO Tube",
                                ),
                            )
                        }
                    }
                    ToolGridCard("Update", QtIcons.Downloading, Teal, Modifier.weight(1f), onClick = actions.update)
                    ToolGridCard("Feedback", QtIcons.Feedback, Orange, Modifier.weight(1f)) {
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                                        .putExtra(Intent.EXTRA_SUBJECT, "DUO Tube v$version feedback"),
                                    "Send feedback",
                                ),
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToolGridCard("Help Center", QtIcons.Help, Purple, Modifier.weight(1f), onClick = actions.helpCenter)
                    ToolGridCard("Junk Clean", QtIcons.CleaningServices, Amber, Modifier.weight(1f), onClick = actions.storageClean)
                    ToolGridCard("Vault", QtIcons.Lock, Pink, Modifier.weight(1f), onClick = actions.vault)
                }
            }
        }

        item { GroupLabel("Accounts & messaging") }
        item {
            QtCard {
                NavRow(
                    icon = BrandIcons.YouTube,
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
                    summary = if (s.spotifyAccountConnected) "Signed in on this device" else "Direct sign-in — no API key needed",
                    trailing = if (s.spotifyAccountConnected) "Live" else "Connect",
                    tint = Color(0xFF1DB954),
                    onClick = actions.spotifyAccount,
                )
                RowDivider()
                NavRow(
                    QtIcons.Lock,
                    "Private Chat (Matrix)",
                    "End-to-end encrypted rooms & calls",
                    tint = Purple,
                    onClick = actions.matrixChat,
                )
            }
        }

        item { GroupLabel("Settings") }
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
                NavRow(QtIcons.Download, "Download settings", "Path, speed limit, parallel tasks", tint = Blue, onClick = actions.downloadSettings)
                RowDivider()
                NavRow(QtIcons.PlayCircle, "Player", "Resume, history, gestures & PiP", tint = Green, onClick = actions.playerSettings)
                RowDivider()
                NavRow(QtIcons.Notifications, "Notifications", "Progress, completed & updates", tint = Orange, onClick = actions.notificationSettings)
                RowDivider()
                NavRow(
                    QtIcons.Palette,
                    "Appearance Studio",
                    trailing = when (s.themeMode) {
                        ThemeMode.SYSTEM -> "System"
                        ThemeMode.LIGHT -> "Light"
                        ThemeMode.DARK -> if (s.amoled) "AMOLED" else "Dark"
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

        item { GroupLabel("More tools") }
        item {
            QtCard {
                NavRow(QtIcons.Downloading, "Status Saver", "Save WhatsApp photos & videos", tint = Green, onClick = actions.statusSaver)
                RowDivider()
                NavRow(QtIcons.RestoreFromTrash, "Recover deleted files", trailing = if (trash > 0) "$trash" else null, tint = Teal, onClick = actions.recycleBin)
                RowDivider()
                NavRow(QtIcons.History, "Deleted downloads", "Re-download items no longer on device", tint = Blue, onClick = actions.deletedHistory)
                RowDivider()
                NavRow(QtIcons.ContentCut, "Media trimmer", "Cut video clips or create M4A ringtones", tint = Orange, onClick = actions.mediaTrimmer)
                RowDivider()
                NavRow(QtIcons.Storage, "Large files", "Find heavy media taking space", tint = Amber, onClick = actions.largeFiles)
                RowDivider()
                NavRow(QtIcons.Help, "App tour & tips", "Replay the quick start guide", tint = Purple, onClick = actions.replayTutorial)
                RowDivider()
                NavRow(QtIcons.Info, "About DUO Tube", trailing = "v$version", tint = Blue, onClick = actions.about)
            }
        }
    }
}

@Composable
private fun PrimaryMeIcon(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .liquidGlass(RoundedCornerShape(20.dp), QtGlassIntensity.REGULAR, tint = tint)
            .pressable(scaleDown = 0.94f, haptic = true, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        IconTile(icon, tint = tint, size = 40.dp)
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ToolGridCard(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .liquidGlass(RoundedCornerShape(18.dp), QtGlassIntensity.REGULAR)
            .pressable(scaleDown = 0.94f, haptic = true, onClick = onClick)
            .padding(vertical = 13.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconTile(icon, tint = tint, size = 36.dp)
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

fun appVersion(context: android.content.Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
