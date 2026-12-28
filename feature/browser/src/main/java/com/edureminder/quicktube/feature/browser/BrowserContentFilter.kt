package com.edureminder.quicktube.feature.browser

import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceResponse
import com.edureminder.quicktube.core.common.AdultContentFilter
import com.edureminder.quicktube.core.common.SecurityValidators
import java.net.IDN
import java.net.URI

/**
 * Conservative URL-level adult-content filter.
 *
 * This blocks known domains and explicit URL/search terms. It is not an image/video classifier
 * or a complete parental-control system; content hosted on allowed sites can still bypass it.
 */
private fun normalizedHost(uri: URI): String? {
    var host = uri.host
    if (host.isNullOrBlank()) {
        val authority = uri.rawAuthority ?: return null
        val withoutUserInfo = authority.substringAfterLast('@')
        // URI.host is null for some non-ASCII hostnames; don't attempt to reinterpret IPv6 literals.
        if (withoutUserInfo.startsWith("[")) return null
        host = withoutUserInfo.substringBeforeLast(':', withoutUserInfo)
    }
    val cleaned = host.trim().trimEnd('.').removePrefix("www.")
    if (cleaned.isBlank()) return null
    return runCatching { IDN.toASCII(cleaned).lowercase() }.getOrNull()
}

/** Returns true for known adult domains/subdomains or explicit adult terms in a URL/search string. */
internal fun duoBlockedUrl(raw: String): Boolean {
    val uri = runCatching { URI(raw) }.getOrNull()
    val scheme = uri?.scheme?.lowercase()
    val host = uri?.let(::normalizedHost)
    val hostBlocked = (scheme == "http" || scheme == "https") && host != null && AdultContentFilter.isBlockedHost(host)

    // Keyword checks use the shared bounded-decoding filter.
    val termBlocked = AdultContentFilter.isBlockedText(raw)
    return hostBlocked || termBlocked
}

/** Conservative list of common third-party ad/tracker domains for the built-in Privacy Shield. */
private val TRACKER_DOMAINS = setOf(
    "doubleclick.net",
    "googlesyndication.com",
    "google-analytics.com",
    "googletagmanager.com",
    "googletagservices.com",
    "adservice.google.com",
    "facebook.net",
    "scorecardresearch.com",
    "quantserve.com",
    "taboola.com",
    "outbrain.com",
    "adnxs.com",
    "criteo.com",
    "criteo.net",
    "pubmatic.com",
    "rubiconproject.com",
    "openx.net",
    "hotjar.com",
    "mixpanel.com",
    "amplitude.com",
    "segment.io",
    "sentry.io",
    "bugsnag.com",
    "popads.net",
    "popcash.net",
    "propellerads.com",
    "exoclick.com",
)

internal fun isBlockedTrackerUrl(raw: String): Boolean {
    val uri = runCatching { URI(raw) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase()
    if (scheme != "http" && scheme != "https") return false
    val host = normalizedHost(uri) ?: return false
    return TRACKER_DOMAINS.any { domain -> host == domain || host.endsWith(".$domain") }
}

/** Shared, cache-free block response for main browser and sign-in WebViews. */
internal fun duoBlockResponseHtml(): String = """<!doctype html><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>Blocked</title><body style="font-family:sans-serif;background:#111;color:#eee;padding:24px"><h2>DUO Safe Browsing</h2><p>This page or request was blocked because it may contain adult content.</p><p>Safe browsing protection is enabled.</p></body>"""

internal fun duoBlockResponse(): WebResourceResponse = WebResourceResponse(
    "text/html", "UTF-8", 403, "Blocked by DUO Safe Browsing",
    mapOf("Cache-Control" to "no-store"), java.io.ByteArrayInputStream(duoBlockResponseHtml().toByteArray(Charsets.UTF_8))
)

internal fun duoTrackerBlockResponse(): WebResourceResponse = WebResourceResponse(
    "text/plain", "UTF-8", 204, "Blocked by DUO Privacy Shield",
    mapOf("Cache-Control" to "no-store"), java.io.ByteArrayInputStream(ByteArray(0))
)

/** Accept only bounded HTTP(S) URLs from WebView JavaScript bridges; never pass script/file/data URLs to native media code. */
internal fun safeBridgeHttpUrl(raw: String?): String? = SecurityValidators.safeHttpUrl(raw)

/**
 * Safely parses an external/intent URI from a WebView navigation request to prevent Intent hijacking:
 * strips explicit component and selector, enforces CATEGORY_BROWSABLE, and blocks intents targeting this app.
 */
internal fun sanitizeExternalIntent(rawUri: String, ownPackageName: String): Intent? {
    val intent = runCatching {
        if (rawUri.startsWith("intent:", ignoreCase = true)) {
            Intent.parseUri(rawUri, Intent.URI_INTENT_SCHEME)
        } else {
            val scheme = rawUri.substringBefore(':', "").lowercase()
            if (scheme !in setOf("mailto", "tel", "sms", "market", "geo")) return null
            Intent(Intent.ACTION_VIEW, Uri.parse(rawUri))
        }
    }.getOrNull() ?: return null
    intent.component = null
    intent.selector = null
    intent.addCategory(Intent.CATEGORY_BROWSABLE)
    if (intent.`package` == ownPackageName) return null
    return intent
}

/** Validates an intent:// browser_fallback_url before loading it into the WebView. */
internal fun safeFallbackUrl(rawUri: String): String? {
    val parsed = runCatching { Intent.parseUri(rawUri, Intent.URI_INTENT_SCHEME) }.getOrNull() ?: return null
    val fallback = safeBridgeHttpUrl(parsed.getStringExtra("browser_fallback_url")) ?: return null
    return fallback.takeUnless(::duoBlockedUrl)
}

/** Bounds and sanitizes frame identifiers reported from the WebView JS sniffer. */
internal fun safeBridgeFrameId(raw: String?): String =
    raw.orEmpty().replace(Regex("[^a-zA-Z0-9._:-]"), "").take(128)

/** Strips CR/LF control characters and forbidden header names from JS bridge fetch headers. */
internal fun sanitizeBridgeHeaders(headers: Map<String, String>): Map<String, String> {
    val blocked = setOf("host", "cookie", "origin", "referer", "content-length", "transfer-encoding")
    val headerName = Regex("^[a-zA-Z0-9-]+$")
    return headers.entries.mapNotNull { (k, v) ->
        val key = k.trim()
        val value = v.trim()
        if (key.lowercase() in blocked || !headerName.matches(key) || value.length > 2048 || '\r' in value || '\n' in value) {
            null
        } else key to value
    }.toMap()
}
