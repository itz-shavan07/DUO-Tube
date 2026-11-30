package com.edureminder.quicktube.feature.settings

import com.edureminder.quicktube.core.ui.readableWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.core.designsystem.BrandTitle
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.QtCard
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.pressable
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import android.os.Environment
import org.koin.compose.viewmodel.koinViewModel
import java.io.File
import java.util.Locale

private fun speedLabel(kbps: Int) = when {
    kbps <= 0 -> "Unlimited"
    kbps >= 1024 -> "${kbps / 1024} MB/s"
    else -> "$kbps KB/s"
}

private val speedSteps = listOf(0, 128, 256, 512, 1024, 2048, 5120)

@Composable
fun DownloadSettingsScreen(onBack: () -> Unit) {
    val vm = koinViewModel<SettingsViewModel>()
    val s by vm.settings.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<String?>(null) }
    Scaffold(topBar = { QtTopBar("Download settings", onBack) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).readableWidth()) {
            GroupLabel("Storage")
            QtCard {
                val context = androidx.compose.ui.platform.LocalContext.current
                NavRow(QtIcons.Folder, "Download path", remember(s.downloadDir) { folderLabel(context, s.downloadDir) }) { dialog = "path" }
            }
            GroupLabel("Downloads")
            QtCard {
                NavRow(QtIcons.Hd, "Default quality", qualityLabel(s.defaultQuality)) { dialog = "quality" }
                RowDivider()
                SwitchRow("Save subtitles", "YouTube videos come with their captions (.srt) when they have them", s.saveSubtitles, QtIcons.Subtitles) { v ->
                    vm.update { it.copy(saveSubtitles = v) }
                }
            }
            GroupLabel("Network")
            QtCard {
                NavRow(QtIcons.Downloading, "Max download tasks", "Wi-Fi: ${s.maxTasksWifi} tasks · Mobile data: ${s.maxTasksMobile} tasks") { dialog = "tasks" }
                RowDivider()
                NavRow(QtIcons.Speed, "Download speed limit", speedLabel(s.speedLimitKbps)) { dialog = "speed" }
                RowDivider()
                SwitchRow("Download via mobile data", "Media will be downloaded using cellular data", s.allowMobileData, QtIcons.SignalCellular) { v ->
                    vm.update { it.copy(allowMobileData = v) }
                }
            }
        }
    }
    when (dialog) {
        "path" -> FolderPickerDialog(s.downloadDir, onPick = { p -> vm.update { it.copy(downloadDir = p) }; dialog = null }, onDismiss = { dialog = null })
        "quality" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Default quality") },
            text = {
                Column {
                    Text("The format the download sheet starts on. You can still pick another one.", style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 8.dp))
                    qualityChoices.forEach { q -> RadioRow(qualityLabel(q), s.defaultQuality == q) { vm.update { it.copy(defaultQuality = q) }; dialog = null } }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Close") } },
        )
        "tasks" -> {
            var wifi by remember { mutableFloatStateOf(s.maxTasksWifi.toFloat()) }
            var mobile by remember { mutableFloatStateOf(s.maxTasksMobile.toFloat()) }
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text("Max download tasks") },
                text = {
                    Column {
                        Text("Wi-Fi: ${wifi.toInt()} tasks")
                        Slider(wifi, { wifi = it }, valueRange = 1f..8f, steps = 6)
                        Text("Mobile data: ${mobile.toInt()} tasks")
                        Slider(mobile, { mobile = it }, valueRange = 1f..8f, steps = 6)
                        Text("Notice: Turning up this number might slow down your phone.", style = MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = { TextButton(onClick = { vm.update { it.copy(maxTasksWifi = wifi.toInt(), maxTasksMobile = mobile.toInt()) }; dialog = null }) { Text("OK") } },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
            )
        }
        "speed" -> {
            var idx by remember { mutableFloatStateOf(speedSteps.indexOf(s.speedLimitKbps).coerceAtLeast(0).toFloat()) }
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text("Download speed limit") },
                text = {
                    Column {
                        Text("If your phone gets slow while downloading, please reduce the limit.", style = MaterialTheme.typography.bodySmall)
                        Text(speedLabel(speedSteps[idx.toInt()]), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                        Slider(idx, { idx = it }, valueRange = 0f..(speedSteps.size - 1).toFloat(), steps = speedSteps.size - 2)
                    }
                },
                confirmButton = { TextButton(onClick = { vm.update { it.copy(speedLimitKbps = speedSteps[idx.toInt()]) }; dialog = null }) { Text("OK") } },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
            )
        }
    }
}

private val qualityChoices = listOf("ASK", "P360", "P1080", "BEST", "AUDIO", "MP3")

private fun qualityLabel(q: String) = when (q) {
    "P360" -> "Fast (360p)"
    "P1080" -> "Full HD (1080p)"
    "BEST" -> "Best available (up to 4K)"
    "AUDIO" -> "Music (M4A)"
    "MP3" -> "Music (MP3)"
    else -> "High quality (720p)"
}

@Composable
fun NotificationSettingsScreen(onBack: () -> Unit) {
    val vm = koinViewModel<SettingsViewModel>()
    val s by vm.settings.collectAsStateWithLifecycle()
    Scaffold(topBar = { QtTopBar("Notifications", onBack) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).readableWidth()) {
            NotificationPermissionBanner()
            GroupLabel("Download notifications")
            QtCard {
                SwitchRow("Download progress", "Show each download's progress (off: one quiet line while downloading)", s.notifyProgress, QtIcons.Downloading) { v -> vm.update { it.copy(notifyProgress = v) } }
                RowDivider()
                SwitchRow("Download completed", "Notify me when download is complete", s.notifyCompleted, QtIcons.CheckCircle) { v -> vm.update { it.copy(notifyCompleted = v) } }
            }
            GroupLabel("Subscriptions")
            QtCard {
                SwitchRow("New videos", "Notify me when channels I follow upload (checked a few times a day)", s.notifyRecommended, QtIcons.Notifications) { v -> vm.update { it.copy(notifyRecommended = v) } }
            }
        }
    }
}

@Composable
fun ThemeSettingsScreen(onBack: () -> Unit) = AppearanceScreen(onBack)

@Composable
fun RegionScreen(onBack: () -> Unit) {
    val vm = koinViewModel<SettingsViewModel>()
    val s by vm.settings.collectAsStateWithLifecycle()
    val countries = remember {
        listOf("") + Locale.getISOCountries().sortedBy { Locale("", it).displayCountry }
    }
    Scaffold(topBar = { QtTopBar("Content region", onBack) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad).readableWidth()) {
            item {
                Text("Trending and music feeds follow this region. Pull to refresh the feed after changing it.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            }
            items(countries) { c ->
                RadioRow(if (c.isEmpty()) "Auto (SIM / network)" else Locale("", c).displayCountry, s.contentRegion == c) {
                    vm.update { it.copy(contentRegion = c) }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val installedVersion = appVersion(context).ifBlank { "unknown" }
    val githubProfile = "https://github.com/itz-shavan07"

    Scaffold(topBar = { QtTopBar("About", onBack) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).readableWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            androidx.compose.foundation.layout.Box(
                Modifier.padding(top = 8.dp, bottom = 14.dp).size(88.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
                    .background(LocalQtExtras.current.brand),
                contentAlignment = Alignment.Center,
            ) { androidx.compose.material3.Icon(QtIcons.Download, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(42.dp)) }
            Text("DUO Tube", style = BrandTitle.copy(brush = LocalQtExtras.current.brand))
            Text("Version $installedVersion", color = MaterialTheme.colorScheme.onSurfaceVariant)
            QtCard(Modifier.padding(top = 22.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("About DUO Tube", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "A simple media companion to search, watch and save supported media from services you choose.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            QtCard(Modifier.padding(top = 12.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Developer", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Shavan Kumar", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 6.dp))
                    Text("Independent developer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.foundation.layout.Row(
                        Modifier.fillMaxWidth().padding(top = 14.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .pressable(scaleDown = 0.98f) {
                                runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(githubProfile))) }
                            }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GitHubVectorMark(Modifier.size(28.dp), MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.surface)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("GitHub profile", style = MaterialTheme.typography.titleSmall)
                            Text("@itz-shavan07", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("↗", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            QtCard(Modifier.padding(top = 12.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("License & acknowledgements", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "DUO Tube is distributed under GNU GPL v3.0. Third-party libraries and trademarks belong to their respective owners.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            Text(
                "No analytics or crash-reporting telemetry is included. External services may receive requests when you use their websites or features. Only save content you are authorized to keep.",
                textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
            )
            Text("Copyright © 2026 Shavan Kumar", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun GitHubVectorMark(
    modifier: Modifier = Modifier,
    tint: androidx.compose.ui.graphics.Color,
    cutout: androidx.compose.ui.graphics.Color,
) {
    androidx.compose.foundation.Canvas(modifier) {
        val scale = size.minDimension / 24f
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawCircle(tint, 9.5f * scale, androidx.compose.ui.geometry.Offset(cx, cy))
        val ears = androidx.compose.ui.graphics.Path().apply {
            moveTo(cx - 7f * scale, cy - 5f * scale)
            lineTo(cx - 10f * scale, cy - 12f * scale)
            lineTo(cx - 3f * scale, cy - 9f * scale)
            lineTo(cx + 3f * scale, cy - 9f * scale)
            lineTo(cx + 10f * scale, cy - 12f * scale)
            lineTo(cx + 7f * scale, cy - 5f * scale)
            close()
        }
        drawPath(ears, tint)
        drawCircle(cutout, 1.1f * scale, androidx.compose.ui.geometry.Offset(cx - 3f * scale, cy - 1f * scale))
        drawCircle(cutout, 1.1f * scale, androidx.compose.ui.geometry.Offset(cx + 3f * scale, cy - 1f * scale))
        val body = androidx.compose.ui.graphics.Path().apply {
            moveTo(cx - 5f * scale, cy + 6f * scale)
            lineTo(cx - 7f * scale, cy + 12f * scale)
            lineTo(cx - 3f * scale, cy + 10f * scale)
            lineTo(cx, cy + 12f * scale)
            lineTo(cx + 3f * scale, cy + 10f * scale)
            lineTo(cx + 7f * scale, cy + 12f * scale)
            lineTo(cx + 5f * scale, cy + 6f * scale)
            close()
        }
        drawPath(body, tint)
    }
}

/** Shown on Android 13+ when notifications are blocked; opens the system screen to allow them. */
@Composable
fun NotificationPermissionBanner() {
    val context = LocalContext.current
    if (android.os.Build.VERSION.SDK_INT < 33) return
    var granted by remember { mutableStateOf(true) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        granted = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        onPauseOrDispose {}
    }
    if (granted) return
    androidx.compose.foundation.layout.Row(
        Modifier.padding(16.dp).fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Icon(QtIcons.Notifications, null, tint = MaterialTheme.colorScheme.error)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text("Notifications are off", style = MaterialTheme.typography.titleSmall)
            Text("Allow them to see download progress", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = {
            context.startActivity(
                android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName),
            )
        }) { Text("Allow") }
    }
}
