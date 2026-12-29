package com.edureminder.quicktube.core.common

import java.net.URI
import java.security.MessageDigest

/** Shared, pure-JVM security validation helpers for updates, links, WebView bridges, and playback URIs. */
object SecurityValidators {
    private const val MAX_URL_LENGTH = 4096
    private const val TRUSTED_RELEASE_PREFIX = "https://github.com/itz-shavan07/DUO-Tube/releases/download/"
    private val ALLOWED_UPDATE_REDIRECT_HOSTS = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
    )
    private val SAFE_HTTP_SCHEMES = setOf("http", "https")
    private val TRUSTED_MEDIA_SCHEMES = setOf("http", "https", "content", "file", "asset", "qtaudio")
    private val UNTRUSTED_MEDIA_SCHEMES = setOf("http", "https")
    private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")

    /** Only official DUO Tube GitHub Release asset URLs over HTTPS. */
    fun isTrustedUpdateUrl(raw: String?): Boolean {
        val value = raw?.trim() ?: return false
        if (value.isEmpty() || value.length > MAX_URL_LENGTH) return false
        if (!value.startsWith(TRUSTED_RELEASE_PREFIX)) return false
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        return uri.scheme?.lowercase() == "https" &&
            uri.host?.lowercase() == "github.com" &&
            uri.userInfo == null
    }

    /** Validates redirect targets during APK update downloads so redirects cannot downgrade to HTTP or untrusted hosts. */
    fun isAllowedUpdateRedirect(raw: String?): Boolean {
        val value = raw?.trim() ?: return false
        if (value.isEmpty() || value.length > MAX_URL_LENGTH) return false
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return uri.scheme?.lowercase() == "https" &&
            uri.userInfo == null &&
            host in ALLOWED_UPDATE_REDIRECT_HOSTS
    }

    fun isValidSha256Hex(raw: String?): Boolean = raw != null && SHA256_REGEX.matches(raw.trim())

    fun matchesSha256(actualHex: String, expectedHex: String): Boolean {
        if (!isValidSha256Hex(actualHex) || !isValidSha256Hex(expectedHex)) return false
        return MessageDigest.isEqual(
            actualHex.trim().lowercase().toByteArray(Charsets.UTF_8),
            expectedHex.trim().lowercase().toByteArray(Charsets.UTF_8),
        )
    }

    /** Accepts only bounded HTTP(S) URLs without embedded credentials. */
    fun safeHttpUrl(raw: String?): String? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_URL_LENGTH } ?: return null
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        if (uri.scheme?.lowercase() !in SAFE_HTTP_SCHEMES || uri.host.isNullOrBlank() || uri.userInfo != null) return null
        return value
    }

    /**
     * Checks whether a MediaSession playback URI is allowed for the requesting controller.
     * Untrusted external controllers are restricted to http/https URIs and may never pass file:// or content:// URIs.
     */
    fun isAllowedMediaUri(raw: String?, trustedCaller: Boolean): Boolean {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_URL_LENGTH } ?: return false
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        return if (trustedCaller) scheme in TRUSTED_MEDIA_SCHEMES else scheme in UNTRUSTED_MEDIA_SCHEMES && !uri.host.isNullOrBlank() && uri.userInfo == null
    }

    /**
     * Rejects URLs that could be interpreted as CLI options (e.g. starting with '-') or use non-HTTP(S) schemes
     * before passing them to external extractor binaries like yt-dlp.
     */
    fun isSafeExtractorUrl(raw: String?): Boolean {
        val safe = safeHttpUrl(raw) ?: return false
        return !safe.startsWith("-")
    }

    /** Returns true when Whole-App Lock should engage on launch or after returning from background. */
    fun shouldLockOnResume(
        enabled: Boolean,
        hasPin: Boolean,
        backgroundedAtMs: Long,
        timeoutSec: Int,
        nowMs: Long,
    ): Boolean {
        if (!enabled || !hasPin) return false
        if (backgroundedAtMs <= 0L) return true
        val elapsedMs = (nowMs - backgroundedAtMs).coerceAtLeast(0L)
        return elapsedMs >= timeoutSec.coerceAtLeast(0) * 1000L
    }
}
