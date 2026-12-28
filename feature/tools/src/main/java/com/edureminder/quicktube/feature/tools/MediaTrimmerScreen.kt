package com.edureminder.quicktube.feature.tools

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.core.common.Format
import com.edureminder.quicktube.core.data.LibraryRepository
import com.edureminder.quicktube.core.data.SettingsRepository
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.download.MediaTrimmer
import com.edureminder.quicktube.core.model.AppSettings
import com.edureminder.quicktube.core.model.ContentType
import com.edureminder.quicktube.core.model.DownloadStatus
import com.edureminder.quicktube.core.model.DownloadTask
import com.edureminder.quicktube.core.ui.EmptyBox
import com.edureminder.quicktube.core.ui.readableWidth
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.io.File

/** Built-in video trimmer and audio/ringtone clip maker powered by Media3 Transformer. */
@Composable
fun MediaTrimmerScreen(onBack: () -> Unit) {
    val library = koinInject<LibraryRepository>()
    val settingsRepo = koinInject<SettingsRepository>()
    val downloads by library.downloads.collectAsStateWithLifecycle(emptyList())
    val settings by settingsRepo.settings.collectAsStateWithLifecycle(AppSettings())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val mediaItems = remember(downloads) {
        downloads.filter {
            !it.inVault &&
                it.status == DownloadStatus.COMPLETED &&
                (it.type == ContentType.VIDEO || it.type == ContentType.AUDIO) &&
                File(it.filePath).exists()
        }
    }

    var selected by remember { mutableStateOf<DownloadTask?>(null) }
    var totalDurationMs by remember { mutableLongStateOf(0L) }
    var range by remember { mutableStateOf(0f..1f) }
    var audioOnly by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }

    LaunchedEffect(selected?.id) {
        val item = selected ?: return@LaunchedEffect
        audioOnly = item.type == ContentType.AUDIO
        val dur = MediaTrimmer.durationMs(File(item.filePath))
        totalDurationMs = dur
        range = 0f..1f
    }

    Scaffold(topBar = { QtTopBar("Media trimmer", onBack) }) { pad ->
        Column(Modifier.fillMaxSize().readableWidth().padding(pad)) {
            val active = selected
            if (active != null) {
                val startMs = (totalDurationMs * range.start).toLong()
                val endMs = (totalDurationMs * range.endInclusive).toLong()
                val clipMs = (endMs - startMs).coerceAtLeast(0L)
                Column(
                    Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow).padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TaskThumb(active, Modifier.width(88.dp).aspectRatio(16f / 9f))
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(active.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (totalDurationMs > 0) "Duration: ${Format.duration(totalDurationMs / 1000)}" else "Reading duration…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Start: ${Format.duration(startMs / 1000)}", style = MaterialTheme.typography.labelLarge)
                        Text("Clip: ${Format.duration(clipMs / 1000)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text("End: ${Format.duration(endMs / 1000)}", style = MaterialTheme.typography.labelLarge)
                    }
                    RangeSlider(
                        value = range,
                        onValueChange = { if (it.endInclusive - it.start >= 0.01f) range = it },
                        enabled = totalDurationMs > 1000L && !exporting,
                    )
                    if (active.type == ContentType.VIDEO) {
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Audio clip / ringtone (M4A)", style = MaterialTheme.typography.bodyMedium)
                                Text("Extract sound only without video", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = audioOnly, onCheckedChange = { audioOnly = it }, enabled = !exporting)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        enabled = !exporting && totalDurationMs > 1000L && clipMs >= 500L,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            exporting = true
                            scope.launch {
                                runCatching {
                                    val dir = settings.downloadDir.takeIf { it.isNotBlank() }?.let(::File)
                                        ?: context.getExternalFilesDir("Download") ?: context.filesDir
                                    MediaTrimmer.trim(context, File(active.filePath), dir, startMs, endMs, audioOnly)
                                }.onSuccess { saved ->
                                    Toast.makeText(context, "Saved clip to Clips/${saved.name}", Toast.LENGTH_LONG).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, "Trim failed: ${err.message ?: "Unsupported format"}", Toast.LENGTH_LONG).show()
                                }
                                exporting = false
                            }
                        },
                    ) {
                        if (exporting) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Exporting clip…")
                        } else {
                            Icon(QtIcons.ContentCut, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (audioOnly) "Export audio clip" else "Export video clip")
                        }
                    }
                }
            }

            if (mediaItems.isEmpty()) {
                EmptyBox(
                    "No downloaded media yet",
                    "Download a video or song first to trim clips or make ringtones.",
                    Modifier.fillMaxSize(),
                    QtIcons.ContentCut,
                )
            } else {
                Text(
                    "Choose a file to trim",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(mediaItems, key = { it.id }) { item ->
                        val isSelected = selected?.id == item.id
                        Row(
                            Modifier.fillMaxWidth()
                                .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.background)
                                .clickable { if (!exporting) selected = item }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TaskThumb(item, Modifier.width(84.dp).aspectRatio(16f / 9f))
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${if (item.type == ContentType.AUDIO) "Audio" else "Video"} · ${Format.bytes(item.totalBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isSelected) Icon(QtIcons.ContentCut, "Selected", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
