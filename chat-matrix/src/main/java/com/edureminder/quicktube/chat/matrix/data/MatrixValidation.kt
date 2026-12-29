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

    /** Trims a Matrix login username / ID safely (preserves valid localpart or `@user:server`). */
    fun normalizeLoginUsername(raw: String): String =
        raw.trim().replace(Regex("""\s+"""), "")

    /** Infers `https://<domain>` when a user enters a full Matrix ID like `@alice:example.org`. */
    fun inferHomeserverFromMatrixId(raw: String): String? {
        val cleaned = normalizeLoginUsername(raw)
        if (!cleaned.startsWith("@") || !cleaned.contains(":")) return null
        val server = cleaned.substringAfter(":").trim().lowercase(Locale.ROOT)
        if (server.isEmpty() || CONTROL_CHAR_REGEX.containsMatchIn(server) || server.contains('/')) return null
        return runCatching { validateHomeserver("https://$server") }.getOrNull()
    }

    /** Returns the official account registration page for creating a new Matrix account. */
    fun registrationUrlForHomeserver(homeserver: String): String {
        val host = runCatching { URI(validateHomeserver(homeserver)).host?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
        return if (host == "matrix.org" || host == "matrix-client.matrix.org") {
            "https://account.matrix.org/register"
        } else {
            "https://app.element.io/#/register"
        }
    }

    /** Converts technical Matrix login failures into clear, actionable guidance without leaking secrets. */
    fun friendlyLoginError(raw: String?, homeserver: String = "https://matrix.org"): String {
        val safe = sanitizeErrorMessage(raw, "Could not sign in. Please check your details and try again.")
        val lower = safe.lowercase(Locale.ROOT)
        val isMatrixOrg = homeserver.contains("matrix.org", ignoreCase = true)
        return when {
            "m_forbidden" in lower || "invalid username" in lower || "invalid password" in lower || "403" in lower ->
                if (isMatrixOrg) {
                    "Incorrect username/password. Note: If you created your matrix.org account with Google, Apple, or GitHub, set a password first on account.matrix.org."
                } else {
                    "Incorrect username or password. Double-check your Matrix ID and password."
                }
            "deactivated" in lower -> "This Matrix account has been deactivated."
            "limit_exceeded" in lower || "429" in lower || "too many" in lower -> "Too many attempts. Please wait a minute and try again."
            "unknown host" in lower || "unable to resolve" in lower || "timeout" in lower || "failed to connect" in lower ->
                "Network error. Check your internet connection and homeserver URL."
            "oauth" in lower || "sso" in lower ->
                "This server requires browser (SSO/OAuth) sign-in. Open your account page or set a password if supported."
            else -> safe
        }
    }
}
