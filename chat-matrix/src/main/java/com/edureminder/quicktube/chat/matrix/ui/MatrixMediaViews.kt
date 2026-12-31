package com.edureminder.quicktube.chat.matrix.ui

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.edureminder.quicktube.chat.matrix.data.MatrixMediaDownloadState
import com.edureminder.quicktube.chat.matrix.data.MatrixMediaInfo
import com.edureminder.quicktube.chat.matrix.data.MatrixMediaKind
import com.edureminder.quicktube.chat.matrix.data.MatrixValidation
import com.edureminder.quicktube.core.designsystem.icon.QtIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Renders an image, video, audio, or generic file attachment bubble with real SDK-backed
 * previews, playback, download progress, retry on failure, and safe save-to-Downloads export.
 */
@Composable
internal fun MatrixMediaBubbleContent(
    media: MatrixMediaInfo,
    caption: String,
    downloadState: MatrixMediaDownloadState,
    onRequestDownload: () -> Unit,
    onRequestThumbnail: suspend (org.matrix.rustcomponents.sdk.MediaSource) -> ByteArray?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fullscreenImagePath by remember { mutableStateOf<String?>(null) }
    var playingVideoPath by remember { mutableStateOf<String?>(null) }

    val thumbSource = media.thumbnailSource ?: if (media.kind == MatrixMediaKind.IMAGE) media.source else null
    var thumbnailBytes by remember(thumbSource?.url()) { mutableStateOf<ByteArray?>(null) }
    LaunchedEffect(thumbSource?.url()) {
        if (thumbSource != null && downloadState !is MatrixMediaDownloadState.Ready) {
            thumbnailBytes = runCatching { onRequestThumbnail(thumbSource) }.getOrNull()
        }
    }

    val sizeLabel = MatrixValidation.formatFileSize(media.sizeBytes)
    val durationLabel = media.durationMs?.takeIf { it > 0L }?.let { ms ->
        val totalSec = ms / 1000L
        "%d:%02d".format(totalSec / 60L, totalSec % 60L)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when (media.kind) {
            MatrixMediaKind.IMAGE -> {
                val readyFile = (downloadState as? MatrixMediaDownloadState.Ready)?.localPath?.let(::File)
                val model: Any? = readyFile ?: thumbnailBytes
                Box(
                    Modifier.widthIn(min = 180.dp, max = 260.dp)
                        .aspectRatio(
                            if (media.width != null && media.height != null && media.height > 0) {
                                (media.width.toFloat() / media.height.toFloat()).coerceIn(0.65f, 1.8f)
                            } else 1.25f,
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable {
                            if (readyFile != null) fullscreenImagePath = readyFile.absolutePath
                            else onRequestDownload()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (model != null) {
                        AsyncImage(
                            model = model,
                            contentDescription = media.filename,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(QtIcons.Image, contentDescription = null, modifier = Modifier.size(34.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    when (downloadState) {
                        is MatrixMediaDownloadState.Loading -> CircularProgressIndicator(
                            modifier = Modifier.size(32.dp),
                            strokeWidth = 2.5.dp,
                            color = Color.White,
                        )
                        is MatrixMediaDownloadState.Idle -> OverlayActionBadge(QtIcons.Download, "View")
                        is MatrixMediaDownloadState.Failed -> OverlayActionBadge(QtIcons.Refresh, "Retry")
                        is MatrixMediaDownloadState.Ready -> Unit
                    }
                }
                MediaMetaRow(media.filename, listOf(sizeLabel, media.mimeType.substringAfter('/')).filter(String::isNotBlank).joinToString(" · "))
            }

            MatrixMediaKind.VIDEO -> {
                val readyPath = (downloadState as? MatrixMediaDownloadState.Ready)?.localPath
                Box(
                    Modifier.widthIn(min = 200.dp, max = 260.dp)
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF14161D))
                        .clickable {
                            if (readyPath != null) playingVideoPath = readyPath
                            else onRequestDownload()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (thumbnailBytes != null) {
                        AsyncImage(
                            model = thumbnailBytes,
                            contentDescription = media.filename,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
                    }
                    when (downloadState) {
                        is MatrixMediaDownloadState.Loading -> CircularProgressIndicator(
                            modifier = Modifier.size(34.dp),
                            strokeWidth = 2.5.dp,
                            color = Color.White,
                        )
                        is MatrixMediaDownloadState.Failed -> OverlayActionBadge(QtIcons.Refresh, "Retry")
                        is MatrixMediaDownloadState.Ready -> Box(
                            Modifier.size(48.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.62f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(QtIcons.Play, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        is MatrixMediaDownloadState.Idle -> OverlayActionBadge(QtIcons.Download, durationLabel ?: "Video")
                    }
                }
                MediaMetaRow(
                    media.filename,
                    listOfNotNull(durationLabel, sizeLabel.takeIf(String::isNotBlank), "Video").joinToString(" · "),
                )
            }

            MatrixMediaKind.AUDIO -> {
                val readyPath = (downloadState as? MatrixMediaDownloadState.Ready)?.localPath
                InlineAudioPlayerCard(
                    media = media,
                    localPath = readyPath,
                    downloadState = downloadState,
                    durationLabel = durationLabel,
                    sizeLabel = sizeLabel,
                    onDownloadOrRetry = onRequestDownload,
                )
            }

            MatrixMediaKind.FILE -> {
                val readyPath = (downloadState as? MatrixMediaDownloadState.Ready)?.localPath
                Row(
                    Modifier.widthIn(min = 210.dp, max = 270.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f))
                        .border(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .clickable {
                            if (readyPath != null) {
                                scope.launch {
                                    val result = saveToPublicDownloads(context, File(readyPath), media.filename, media.mimeType)
                                    Toast.makeText(
                                        context,
                                        if (result.ok) "Saved to Downloads/${media.filename}" else (result.errorMessage ?: "Could not save file."),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            } else {
                                onRequestDownload()
                            }
                        }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (downloadState) {
                            is MatrixMediaDownloadState.Loading -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            is MatrixMediaDownloadState.Ready -> Icon(QtIcons.DownloadDone, "Save file", tint = MaterialTheme.colorScheme.primary)
                            is MatrixMediaDownloadState.Failed -> Icon(QtIcons.Refresh, "Retry download", tint = MaterialTheme.colorScheme.error)
                            is MatrixMediaDownloadState.Idle -> Icon(QtIcons.Download, "Download file", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(media.filename, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            when (downloadState) {
                                is MatrixMediaDownloadState.Loading -> downloadState.label
                                is MatrixMediaDownloadState.Failed -> "Failed · tap to retry"
                                is MatrixMediaDownloadState.Ready -> "Tap to save · $sizeLabel"
                                is MatrixMediaDownloadState.Idle -> listOf(sizeLabel, media.mimeType.substringAfter('/')).filter(String::isNotBlank).joinToString(" · ")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (downloadState is MatrixMediaDownloadState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (downloadState is MatrixMediaDownloadState.Failed && media.kind != MatrixMediaKind.FILE) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(downloadState.message, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                TextButton(onClick = onRequestDownload) { Text("Retry") }
            }
        }

        if (caption.isNotBlank() && caption != media.filename) {
            Text(caption, style = MaterialTheme.typography.bodyMedium)
        }
    }

    fullscreenImagePath?.let { path ->
        FullscreenImageDialog(
            path = path,
            title = media.filename,
            onSave = {
                scope.launch {
                    val result = saveToPublicDownloads(context, File(path), media.filename, media.mimeType)
                    Toast.makeText(
                        context,
                        if (result.ok) "Saved to Downloads" else (result.errorMessage ?: "Could not save image."),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onDismiss = { fullscreenImagePath = null },
        )
    }

    playingVideoPath?.let { path ->
        FullscreenVideoDialog(
            path = path,
            title = media.filename,
            onDismiss = { playingVideoPath = null },
        )
    }
}

@Composable
private fun OverlayActionBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Row(
        Modifier.clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.62f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(16.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun MediaMetaRow(filename: String, meta: String) {
    Column(Modifier.widthIn(max = 260.dp)) {
        Text(filename, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (meta.isNotBlank()) {
            Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun InlineAudioPlayerCard(
    media: MatrixMediaInfo,
    localPath: String?,
    downloadState: MatrixMediaDownloadState,
    durationLabel: String?,
    sizeLabel: String,
    onDownloadOrRetry: () -> Unit,
) {
    val context = LocalContext.current
    var playing by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var totalMs by remember { mutableLongStateOf(media.durationMs ?: 0L) }

    val exoPlayer = remember(localPath) {
        localPath?.let { path ->
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path))))
                prepare()
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY && exoPlayer != null && exoPlayer.duration > 0) {
                    totalMs = exoPlayer.duration
                }
                if (playbackState == Player.STATE_ENDED) {
                    playing = false
                    positionMs = 0L
                    exoPlayer?.seekTo(0L)
                    exoPlayer?.pause()
                }
            }
        }
        exoPlayer?.addListener(listener)
        onDispose {
            exoPlayer?.removeListener(listener)
            exoPlayer?.release()
        }
    }

    LaunchedEffect(playing, exoPlayer) {
        while (playing && exoPlayer != null) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            delay(250L)
        }
    }

    Row(
        Modifier.widthIn(min = 220.dp, max = 270.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable {
                    if (exoPlayer == null) onDownloadOrRetry()
                    else if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                },
            contentAlignment = Alignment.Center,
        ) {
            when (downloadState) {
                is MatrixMediaDownloadState.Loading -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                is MatrixMediaDownloadState.Failed -> Icon(QtIcons.Refresh, "Retry audio", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                is MatrixMediaDownloadState.Idle -> Icon(QtIcons.Download, "Download audio", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                is MatrixMediaDownloadState.Ready -> Icon(
                    if (playing) QtIcons.Pause else QtIcons.Play,
                    contentDescription = if (playing) "Pause audio" else "Play audio",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(media.filename, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (downloadState is MatrixMediaDownloadState.Ready) {
                val progress = if (totalMs > 0L) (positionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)))
            }
            Text(
                listOfNotNull(
                    durationLabel ?: if (totalMs > 0L) "%d:%02d".format((totalMs / 1000) / 60, (totalMs / 1000) % 60) else null,
                    sizeLabel.takeIf(String::isNotBlank),
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SecureDialogWindow() {
    val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
    DisposableEffect(dialogWindow) {
        dialogWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {}
    }
}

@Composable
private fun FullscreenImageDialog(
    path: String,
    title: String,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            securePolicy = SecureFlagPolicy.SecureOn,
        ),
    ) {
        SecureDialogWindow()
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AsyncImage(
                model = File(path),
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
                    .onSizeChanged { boxSize = it }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 4f)
                            val newOffset = if (newScale > 1f) {
                                val maxX = (boxSize.width * (newScale - 1f)) / 2f
                                val maxY = (boxSize.height * (newScale - 1f)) / 2f
                                Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                                )
                            } else {
                                Offset.Zero
                            }
                            scale = newScale
                            offset = newOffset
                        }
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
            Row(
                Modifier.fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) { Icon(QtIcons.Close, "Close", tint = Color.White) }
                Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                IconButton(onClick = onSave) { Icon(QtIcons.Download, "Save to Downloads", tint = Color.White) }
            }
        }
    }
}

@Composable
private fun FullscreenVideoDialog(
    path: String,
    title: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val player = remember(path) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path))))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            securePolicy = SecureFlagPolicy.SecureOn,
        ),
    ) {
        SecureDialogWindow()
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } },
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            )
            Row(
                Modifier.fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) { Icon(QtIcons.Close, "Close video", tint = Color.White) }
                Spacer(Modifier.width(8.dp))
                Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private data class SaveDownloadResult(val ok: Boolean, val errorMessage: String? = null)

private suspend fun saveToPublicDownloads(
    context: Context,
    source: File,
    filename: String,
    mimeType: String,
): SaveDownloadResult = withContext(Dispatchers.IO) {
    if (!source.isFile) return@withContext SaveDownloadResult(false, "Downloaded file is unavailable.")
    val safeName = MatrixValidation.sanitizeFilename(filename, "matrix_file")
    val normalizedMime = MatrixValidation.normalizeMimeType(mimeType)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, safeName)
            put(MediaStore.Downloads.MIME_TYPE, normalizedMime)
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/DUO/Matrix")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = runCatching {
            context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return@withContext SaveDownloadResult(false, "Could not create Downloads entry.")
        try {
            val out = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Could not open Downloads output stream.")
            out.use { dst ->
                source.inputStream().use { input -> input.copyTo(dst) }
            }
            val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            context.contentResolver.update(uri, done, null, null)
            SaveDownloadResult(true)
        } catch (_: Throwable) {
            runCatching { context.contentResolver.delete(uri, null, null) }
            SaveDownloadResult(false, "Could not save file to Downloads.")
        }
    } else {
        val hasWrite = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasWrite) {
            return@withContext SaveDownloadResult(
                false,
                "Storage permission is required to save files to Downloads on Android 9 and earlier.",
            )
        }
        runCatching {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "DUO/Matrix").apply { mkdirs() }
            source.copyTo(File(dir, safeName), overwrite = true)
            SaveDownloadResult(true)
        }.getOrElse {
            SaveDownloadResult(false, "Could not save file to Downloads.")
        }
    }
}
