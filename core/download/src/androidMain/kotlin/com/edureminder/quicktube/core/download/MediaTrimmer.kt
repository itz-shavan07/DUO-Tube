package com.edureminder.quicktube.core.download

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Trims local video/audio files into short MP4 clips or M4A audio clips/ringtones using Media3 Transformer. */
@OptIn(UnstableApi::class)
object MediaTrimmer {
    /** Reads the media duration in milliseconds, or 0 if unavailable. */
    suspend fun durationMs(file: File): Long = withContext(Dispatchers.IO) {
        runCatching {
            MediaMetadataRetriever().use { retriever ->
                retriever.setDataSource(file.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            }
        }.getOrDefault(0L)
    }

    /**
     * Exports `[startMs, endMs]` from [input] into [outputDir].
     * When [audioOnly] is true, strips video and saves an `.m4a` clip suitable for music clips or ringtones.
     */
    suspend fun trim(
        context: Context,
        input: File,
        outputDir: File,
        startMs: Long,
        endMs: Long,
        audioOnly: Boolean,
    ): File {
        require(input.exists() && input.isFile) { "Source file not found" }
        require(startMs >= 0L && endMs > startMs + 500L) { "Selected clip must be at least 0.5 seconds long" }
        val clipsDir = File(outputDir, "Clips").apply { mkdirs() }
        val ext = if (audioOnly) "m4a" else "mp4"
        val baseName = sanitizeClipName(input.nameWithoutExtension)
        val output = uniqueFile(clipsDir, "${baseName}_clip", ext)

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.fromFile(input))
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs)
                    .setEndPositionMs(endMs)
                    .build(),
            )
            .build()
        val edited = EditedMediaItem.Builder(mediaItem)
            .setRemoveVideo(audioOnly)
            .build()

        try {
            export(context, edited, output, audioOnly)
            if (!output.exists() || output.length() == 0L) {
                throw IOException("Exported clip is empty")
            }
            MediaScannerConnection.scanFile(context, arrayOf(output.absolutePath), null, null)
            return output
        } catch (t: Throwable) {
            output.delete()
            throw t
        }
    }

    private suspend fun export(
        context: Context,
        edited: EditedMediaItem,
        output: File,
        audioOnly: Boolean,
    ) = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val builder = Transformer.Builder(context)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        if (cont.isActive) cont.resume(Unit)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException,
                    ) {
                        if (cont.isActive) {
                            cont.resumeWithException(
                                IOException("Couldn't export clip (${exportException.errorCodeName})", exportException),
                            )
                        }
                    }
                })
            if (!audioOnly) {
                builder.setVideoMimeType(MimeTypes.VIDEO_H264)
            }
            val transformer = builder.build()
            cont.invokeOnCancellation { transformer.cancel() }
            transformer.start(edited, output.absolutePath)
        }
    }

    internal fun sanitizeClipName(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._ -]"), "_")
            .trim()
            .take(48)
            .ifBlank { "duo_clip" }

    private fun uniqueFile(dir: File, base: String, ext: String): File {
        var candidate = File(dir, "$base.$ext")
        var n = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($n).$ext")
            n++
        }
        return candidate
    }
}
