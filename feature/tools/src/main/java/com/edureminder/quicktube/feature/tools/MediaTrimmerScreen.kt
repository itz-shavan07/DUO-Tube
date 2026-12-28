package com.edureminder.quicktube.feature.tools

import android.media.MediaPlayer
import android.media.MediaScannerConnection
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edureminder.quicktube.core.common.Format
import com.edureminder.quicktube.core.data.LibraryRepository
import com.edureminder.quicktube.core.data.SettingsRepository
import com.edureminder.quicktube.core.designsystem.GlassCard
import com.edureminder.quicktube.core.designsystem.LocalQtExtras
import com.edureminder.quicktube.core.designsystem.PillButton
import com.edureminder.quicktube.core.designsystem.QtGlassBackdrop
import com.edureminder.quicktube.core.designsystem.QtGlassIntensity
import com.edureminder.quicktube.core.designsystem.QtIconButton
import com.edureminder.quicktube.core.designsystem.QtIconStyle
import com.edureminder.quicktube.core.designsystem.QtTopBar
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import com.edureminder.quicktube.core.designsystem.liquidGlass
import com.edureminder.quicktube.core.download.MediaTrimmer
import com.edureminder.quicktube.core.model.AppSettings
import com.edureminder.quicktube.core.model.ContentType
import com.edureminder.quicktube.core.model.DownloadStatus
import com.edureminder.quicktube.core.model.DownloadTask
import com.edureminder.quicktube.core.ui.EmptyBox
import com.edureminder.quicktube.core.ui.readableWidth
import kotlinx.coroutines.delay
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
    val ex = LocalQtExtras.current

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
    var previewing by remember { mutableStateOf(false) }
    var previewPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPreview() {
        runCatching { previewPlayer?.stop() }
        runCatching { previewPlayer?.release() }
        previewPlayer = null
        previewing = false
    }

    DisposableEffect(Unit) {
        onDispose { stopPreview() }
    }

    LaunchedEffect(selected?.id) {
        stopPreview()
        val item = selected ?: return@LaunchedEffect
        audioOnly = item.type == ContentType.AUDIO
        val dur = MediaTrimmer.durationMs(File(item.filePath))
        totalDurationMs = dur
        range = 0f..1f
    }

    LaunchedEffect(previewing, range, totalDurationMs) {
        if (!previewing) return@LaunchedEffect
        val endLimit = (totalDurationMs * range.endInclusive).toInt()
        while (previewing) {
            val mp = previewPlayer ?: break
            val pos = runCatching { mp.currentPosition }.getOrDefault(endLimit)
            if (!mp.isPlaying || pos >= endLimit) {
                stopPreview()
                break
            }
            delay(150L)
        }
    }

    QtGlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = { QtTopBar("Media trimmer", onBack) },
        ) { pad ->
            Column(Modifier.fillMaxSize().readableWidth().padding(pad)) {
                val active = selected
                if (active != null) {
                    val startMs = (totalDurationMs * range.start).toLong()
                    val endMs = (totalDurationMs * range.endInclusive).toLong()
                    val clipMs = (endMs - startMs).coerceAtLeast(0L)
                    GlassCard(
                        Modifier.fillMaxWidth().padding(16.dp),
                        intensity = QtGlassIntensity.ELEVATED,
                    ) {
                        Column(Modifier.padding(16.dp)) {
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
                                if (totalDurationMs > 1000L && !exporting) {
                                    QtIconButton(
                                        icon = if (previewing) QtIcons.Pause else QtIcons.Play,
                                        contentDescription = if (previewing) "Stop preview" else "Preview selection",
                                        style = QtIconStyle.TINTED,
                                        tint = MaterialTheme.colorScheme.primary,
                                        onClick = {
                                            if (previewing) {
                                                stopPreview()
                                            } else {
                                                runCatching {
                                                    val mp = MediaPlayer().apply {
                                                        setDataSource(active.filePath)
                                                        prepare()
                                                        seekTo(startMs.toInt())
                                                        setOnCompletionListener { stopPreview() }
                                                        start()
                                                    }
                                                    previewPlayer = mp
                                                    previewing = true
                                                }.onFailure {
                                                    stopPreview()
                                                    Toast.makeText(context, "Preview unavailable for this codec", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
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
                            if (exporting) {
                                Row(
                                    Modifier.fillMaxWidth().height(48.dp)
                                        .clip(RoundedCornerShape(50))
                                        .liquidGlass(RoundedCornerShape(50), QtGlassIntensity.ELEVATED),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Exporting clip…", style = MaterialTheme.typography.labelLarge)
                                }
                            } else {
                                PillButton(
                                    text = if (audioOnly) "Export audio clip" else "Export video clip",
                                    icon = QtIcons.ContentCut,
                                    enabled = totalDurationMs > 1000L && clipMs >= 500L,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        stopPreview()
                                        exporting = true
                                        scope.launch {
                                            runCatching {
                                                val dir = settings.downloadDir.takeIf { it.isNotBlank() }?.let(::File)
                                                    ?: context.getExternalFilesDir("Download") ?: context.filesDir
                                                val saved = MediaTrimmer.trim(context, File(active.filePath), dir, startMs, endMs, audioOnly)
                                                MediaScannerConnection.scanFile(context, arrayOf(saved.absolutePath), null, null)
                                                val mime = if (audioOnly) "audio/mp4" else "video/mp4"
                                                library.addLocalFile(
                                                    DownloadTask(
                                                        title = saved.nameWithoutExtension,
                                                        pageUrl = active.pageUrl,
                                                        sourceHost = "Clips",
                                                        thumbnail = active.thumbnail,
                                                        url = saved.toURI().toString(),
                                                        audioUrl = null,
                                                        filePath = saved.absolutePath,
                                                        mimeType = mime,
                                                        type = if (audioOnly) ContentType.AUDIO else ContentType.VIDEO,
                                                        quality = active.quality,
                                                        totalBytes = saved.length(),
                                                        downloadedBytes = saved.length(),
                                                        durationSec = (clipMs / 1000L).coerceAtLeast(1L),
                                                        status = DownloadStatus.COMPLETED,
                                                        completedAt = System.currentTimeMillis(),
                                                    ),
                                                )
                                                saved
                                            }.onSuccess { saved ->
                                                Toast.makeText(context, "Saved & added to Play tab: Clips/${saved.name}", Toast.LENGTH_LONG).show()
                                            }.onFailure { err ->
                                                Toast.makeText(context, "Trim failed: ${err.message ?: "Unsupported format"}", Toast.LENGTH_LONG).show()
                                            }
                                            exporting = false
                                        }
                                    },
                                )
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
                    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(mediaItems, key = { it.id }) { item ->
                            val isSelected = selected?.id == item.id
                            val shape = RoundedCornerShape(ex.innerRadius)
                            Row(
                                Modifier.fillMaxWidth()
                                    .liquidGlass(
                                        shape = shape,
                                        intensity = if (isSelected) QtGlassIntensity.ELEVATED else QtGlassIntensity.SUBTLE,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else null,
                                    )
                                    .clickable { if (!exporting) selected = item }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
}
