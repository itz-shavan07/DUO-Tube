package com.edureminder.quicktube.chat.matrix.data

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.matrix.rustcomponents.sdk.AudioInfo
import org.matrix.rustcomponents.sdk.Client
import org.matrix.rustcomponents.sdk.FileInfo
import org.matrix.rustcomponents.sdk.ImageInfo
import org.matrix.rustcomponents.sdk.MediaFileHandle
import org.matrix.rustcomponents.sdk.MediaSource
import org.matrix.rustcomponents.sdk.UploadParameters
import org.matrix.rustcomponents.sdk.UploadSource
import org.matrix.rustcomponents.sdk.VideoInfo
import java.io.File
import java.security.MessageDigest
import java.time.Duration
import java.util.Locale

/** Prepared outgoing attachment file copied safely into app-private cache on [Dispatchers.IO]. */
data class PreparedAttachment(
    val file: File,
    val displayName: String,
    val mimeType: String,
    val kind: MatrixMediaKind,
    val sizeBytes: Long,
    val width: Int? = null,
    val height: Int? = null,
    val durationMs: Long? = null,
)

/**
 * Handles off-main-thread media staging, metadata extraction, SDK upload parameter creation,
 * authenticated/encrypted media downloads, thumbnails, and cache cleanup.
 */
class MatrixMediaManager(context: Context) {
    private val appContext = context.applicationContext
    private val outgoingDir = File(appContext.cacheDir, "matrix/outgoing")
    private val downloadCacheDir = File(appContext.cacheDir, "matrix/media")
    private val tempDir = File(appContext.cacheDir, "matrix/tmp")

    suspend fun prepareOutgoingAttachment(uri: Uri): PreparedAttachment = withContext(Dispatchers.IO) {
        outgoingDir.mkdirs()
        val rawName = queryDisplayName(uri) ?: uri.lastPathSegment
        val safeName = MatrixValidation.sanitizeFilename(rawName, "attachment")
        val resolverMime = appContext.contentResolver.getType(uri)
        val mimeType = if (!resolverMime.isNullOrBlank()) {
            MatrixValidation.normalizeMimeType(resolverMime)
        } else {
            inferMimeTypeFromFilename(safeName)
        }
        val kind = MatrixValidation.classifyMediaKind(mimeType)
        val tempFile = File(outgoingDir, "${System.currentTimeMillis()}-$safeName")
        try {
            val input = appContext.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Could not read the selected file.")
            input.use { src ->
                tempFile.outputStream().use { dst ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val read = src.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MatrixValidation.MAX_ATTACHMENT_BYTES) {
                            throw IllegalArgumentException(
                                "Files larger than ${MatrixValidation.formatFileSize(MatrixValidation.MAX_ATTACHMENT_BYTES)} are not supported.",
                            )
                        }
                        dst.write(buffer, 0, read)
                    }
                }
            }
            val size = tempFile.length()
            MatrixValidation.validateAttachmentSize(size)
            val meta = extractMetadata(tempFile, kind)
            PreparedAttachment(
                file = tempFile,
                displayName = safeName,
                mimeType = mimeType,
                kind = kind,
                sizeBytes = size,
                width = meta.width,
                height = meta.height,
                durationMs = meta.durationMs,
            )
        } catch (error: Throwable) {
            tempFile.delete()
            throw error
        }
    }

    fun buildUploadParameters(
        prepared: PreparedAttachment,
        caption: String? = null,
        inReplyToEventId: String? = null,
    ): UploadParameters = UploadParameters(
        source = UploadSource.File(prepared.file.absolutePath),
        caption = caption?.takeIf { it.isNotBlank() },
        formattedCaption = null,
        mentions = null,
        inReplyTo = inReplyToEventId?.takeIf { it.isNotBlank() },
        extraContentJson = null,
    )

    fun buildImageInfo(prepared: PreparedAttachment): ImageInfo = ImageInfo(
        height = prepared.height?.takeIf { it > 0 }?.toULong(),
        width = prepared.width?.takeIf { it > 0 }?.toULong(),
        mimetype = prepared.mimeType,
        size = prepared.sizeBytes.toULong(),
        thumbnailInfo = null,
        thumbnailSource = null,
        blurhash = null,
        isAnimated = prepared.mimeType == "image/gif",
    )

    fun buildVideoInfo(prepared: PreparedAttachment): VideoInfo = VideoInfo(
        duration = prepared.durationMs?.takeIf { it > 0L }?.let { Duration.ofMillis(it) },
        height = prepared.height?.takeIf { it > 0 }?.toULong(),
        width = prepared.width?.takeIf { it > 0 }?.toULong(),
        mimetype = prepared.mimeType,
        size = prepared.sizeBytes.toULong(),
        thumbnailInfo = null,
        thumbnailSource = null,
        blurhash = null,
        circle = false,
    )

    fun buildAudioInfo(prepared: PreparedAttachment): AudioInfo = AudioInfo(
        duration = prepared.durationMs?.takeIf { it > 0L }?.let { Duration.ofMillis(it) },
        size = prepared.sizeBytes.toULong(),
        mimetype = prepared.mimeType,
    )

    fun buildFileInfo(prepared: PreparedAttachment): FileInfo = FileInfo(
        mimetype = prepared.mimeType,
        size = prepared.sizeBytes.toULong(),
        thumbnailInfo = null,
        thumbnailSource = null,
    )

    /** Downloads (and decrypts via SDK when E2EE) a media attachment into app-private cache. */
    suspend fun downloadMedia(
        client: Client,
        media: MatrixMediaInfo,
    ): File = withContext(Dispatchers.IO) {
        val source = requireNotNull(media.source) { "Media source is unavailable." }
        downloadCacheDir.mkdirs()
        tempDir.mkdirs()
        val safeName = MatrixValidation.sanitizeFilename(media.filename, "media")
        val cacheKey = sha256Short("${source.url()}|$safeName")
        val cachedTarget = File(downloadCacheDir, "$cacheKey-$safeName")
        if (cachedTarget.isFile && cachedTarget.length() > 0L) return@withContext cachedTarget

        val handle: MediaFileHandle = client.getMediaFile(
            source,
            safeName,
            MatrixValidation.normalizeMimeType(media.mimeType),
            true,
            tempDir.absolutePath,
        )
        val stagingTarget = File(downloadCacheDir, "$cacheKey-${System.nanoTime()}.part")
        try {
            val persisted = runCatching { handle.persist(stagingTarget.absolutePath) }.getOrDefault(false)
            if (!persisted || !stagingTarget.isFile || stagingTarget.length() <= 0L) {
                stagingTarget.delete()
                val srcFile = File(handle.path())
                require(srcFile.isFile) { "Downloaded media file was not found." }
                srcFile.copyTo(stagingTarget, overwrite = true)
            }
            require(stagingTarget.isFile && stagingTarget.length() > 0L) {
                "Downloaded media file is empty."
            }
            if (!stagingTarget.renameTo(cachedTarget)) {
                if (cachedTarget.isFile && cachedTarget.length() > 0L) {
                    stagingTarget.delete()
                } else {
                    cachedTarget.delete()
                    check(stagingTarget.renameTo(cachedTarget)) { "Could not finalize downloaded media file." }
                }
            }
            cachedTarget
        } catch (error: Throwable) {
            stagingTarget.delete()
            throw error
        } finally {
            stagingTarget.delete()
            runCatching { handle.close() }
        }
    }

    /** Downloads a preview thumbnail byte array via the SDK (encrypted-safe). */
    suspend fun downloadThumbnail(
        client: Client,
        source: MediaSource,
        maxWidth: Long = 480L,
        maxHeight: Long = 480L,
    ): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { client.getMediaThumbnail(source, maxWidth.toULong(), maxHeight.toULong()) }.getOrNull()
    }

    /** Deletes temporary staged uploads and cached media files safely. */
    fun clearAllCaches() {
        runCatching { outgoingDir.deleteRecursively() }
        runCatching { downloadCacheDir.deleteRecursively() }
        runCatching { tempDir.deleteRecursively() }
    }

    /** Deletes an individual staged outgoing file after send completes or fails. */
    fun deleteTempFile(file: File?) {
        runCatching { file?.delete() }
    }

    private fun inferMimeTypeFromFilename(filename: String): String {
        val ext = filename.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val mapped = if (ext.isNotEmpty()) MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) else null
        return MatrixValidation.normalizeMimeType(mapped)
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    private data class MediaMeta(val width: Int? = null, val height: Int? = null, val durationMs: Long? = null)

    private fun extractMetadata(file: File, kind: MatrixMediaKind): MediaMeta = when (kind) {
        MatrixMediaKind.IMAGE -> runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            MediaMeta(
                width = opts.outWidth.takeIf { it > 0 },
                height = opts.outHeight.takeIf { it > 0 },
            )
        }.getOrDefault(MediaMeta())
        MatrixMediaKind.VIDEO, MatrixMediaKind.AUDIO -> {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                val width = if (kind == MatrixMediaKind.VIDEO) {
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                } else null
                val height = if (kind == MatrixMediaKind.VIDEO) {
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                } else null
                MediaMeta(width = width, height = height, durationMs = duration)
            } catch (_: Throwable) {
                MediaMeta()
            } finally {
                runCatching { retriever.release() }
            }
        }
        MatrixMediaKind.FILE -> MediaMeta()
    }

    private fun sha256Short(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
