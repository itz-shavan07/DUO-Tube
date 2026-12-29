package com.edureminder.quicktube.chat.matrix.data

import java.net.URI
import java.util.Locale

/** Pure-JVM validation and classification helpers for Matrix inputs and attachments. */
object MatrixValidation {
    const val MAX_ATTACHMENT_BYTES: Long = 100L * 1024L * 1024L
    const val MAX_SAFE_FILENAME_LENGTH: Int = 100
    const val MAX_EMOJI_LENGTH: Int = 32

    private val CONTROL_CHAR_REGEX = Regex("""[\u0000-\u001F\u007F\s]""")
    private val ROOM_ID_REGEX = Regex("""^![^:\s]+:[^\s]+$""")
    private val ROOM_ALIAS_REGEX = Regex("""^#[^:\s]+:[^\s]+$""")
    private val SAFE_FILENAME_REGEX = Regex("""[^A-Za-z0-9._-]""")
    private val DEVICE_ID_REGEX = Regex("""^[A-Za-z0-9._\-=+]{1,128}$""")

    /**
     * Validates a Matrix homeserver URL strictly over HTTPS, rejecting whitespace, control chars,
     * embedded userinfo (`user:pass@`), fragments, queries, and non-HTTPS schemes.
     */
    fun validateHomeserver(raw: String): String {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Enter your Matrix homeserver URL." }
        require(!CONTROL_CHAR_REGEX.containsMatchIn(trimmed)) {
            "Homeserver URL cannot contain spaces or control characters."
        }
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            throw IllegalArgumentException("Use a valid HTTPS homeserver address, such as https://matrix.org.")
        }
        require(uri.scheme?.equals("https", ignoreCase = true) == true) {
            "Homeserver URL must use HTTPS (for example, https://matrix.org)."
        }
        require(!uri.host.isNullOrBlank()) {
            "Use a valid HTTPS homeserver address, such as https://matrix.org."
        }
        require(uri.rawUserInfo == null) {
            "Homeserver URL must not include embedded credentials."
        }
        require(uri.rawQuery == null && uri.rawFragment == null) {
            "Homeserver URL should not contain query parameters or fragments."
        }
        val port = if (uri.port != -1) ":${uri.port}" else ""
        val path = uri.rawPath.orEmpty().trimEnd('/')
        return "https://${uri.host.lowercase(Locale.ROOT)}$port$path"
    }

    /** Validates a Matrix room ID (`!id:server`) or room alias (`#alias:server`). */
    fun validateRoomIdOrAlias(raw: String): String {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Enter a Matrix room ID or alias." }
        require(ROOM_ID_REGEX.matches(trimmed) || ROOM_ALIAS_REGEX.matches(trimmed)) {
            "Use a valid room ID (!id:server) or alias (#name:server)."
        }
        return trimmed
    }

    /** Validates a Matrix device ID before constructing REST API paths. */
    fun isValidDeviceId(deviceId: String): Boolean =
        DEVICE_ID_REGEX.matches(deviceId) && deviceId != "." && !deviceId.contains("..")

    /** Validates an attachment size against positive bounds and [maxBytes]. */
    fun validateAttachmentSize(sizeBytes: Long, maxBytes: Long = MAX_ATTACHMENT_BYTES) {
        require(sizeBytes > 0L) { "Selected file is empty or unavailable." }
        require(sizeBytes <= maxBytes) {
            "Files larger than ${formatFileSize(maxBytes)} are not supported."
        }
    }

    /** Validates a reaction emoji/key string. */
    fun validateReactionKey(raw: String): String {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty() && trimmed.length <= MAX_EMOJI_LENGTH) {
            "Choose a valid reaction."
        }
        return trimmed
    }

    /** Classifies a MIME type into a concrete Matrix attachment kind. */
    fun classifyMediaKind(mimeType: String?): MatrixMediaKind {
        val normalized = normalizeMimeType(mimeType)
        return when {
            normalized.startsWith("image/") -> MatrixMediaKind.IMAGE
            normalized.startsWith("video/") -> MatrixMediaKind.VIDEO
            normalized.startsWith("audio/") -> MatrixMediaKind.AUDIO
            else -> MatrixMediaKind.FILE
        }
    }

    /** Normalizes a MIME type string safely to lowercase `type/subtype` without parameters. */
    fun normalizeMimeType(mimeType: String?): String {
        val base = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return if (base.contains('/') && !CONTROL_CHAR_REGEX.containsMatchIn(base)) base else "application/octet-stream"
    }

    /** Produces a safe single-segment filename without path traversal characters. */
    fun sanitizeFilename(raw: String?, fallback: String = "attachment"): String {
        val base = raw
            ?.replace('\\', '/')
            ?.substringAfterLast('/')
            ?.replace(SAFE_FILENAME_REGEX, "_")
            ?.trim('_', '.')
            ?.take(MAX_SAFE_FILENAME_LENGTH)
            .orEmpty()
        return base.ifBlank { fallback }
    }

    /** Returns a human-readable size label (e.g. `1.4 MB`). */
    fun formatFileSize(bytes: Long?): String {
        if (bytes == null || bytes < 0L) return ""
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    /** Redacts sensitive values so errors or logs never expose tokens, passwords, or keys. */
    fun sanitizeErrorMessage(message: String?, fallback: String): String {
        val cleaned = message?.trim().orEmpty()
        if (cleaned.isEmpty()) return fallback
        return cleaned
            .replace(Regex("""(?i)(bearer|access_token|refresh_token|password|recovery[_ -]?key)\s*[:=]\s*\S+"""), "$1=[redacted]")
            .replace(Regex("""syt_[A-Za-z0-9._-]+"""), "[redacted-token]")
            .take(240)
    }

    /** Checks whether a URL is a valid HTTPS push gateway endpoint (no embedded credentials). */
    fun isValidHttpsEndpoint(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || CONTROL_CHAR_REGEX.containsMatchIn(trimmed)) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        return uri.scheme?.equals("https", ignoreCase = true) == true &&
            !uri.host.isNullOrBlank() &&
            uri.rawUserInfo == null
    }
}
