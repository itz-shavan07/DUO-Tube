package com.edureminder.quicktube.core.common

/** Pure-JVM routing decision for links shared into DUO Tube via Android ACTION_SEND. */
sealed interface ShareAction {
    data object Empty : ShareAction
    data object Blocked : ShareAction
    data class Bulk(val safeUrls: List<String>, val blockedCount: Int) : ShareAction
    data class OpenListOrChannel(val url: String) : ShareAction
    data class VideoChoice(val url: String, val platformTitle: String) : ShareAction
}

object ShareIntentRouter {
    /**
     * Classifies raw shared text so the UI can route cleanly between bulk downloads,
     * playlist/channel pages, blocked links, and the dual Play/Download bottom sheet.
     */
    fun classify(
        text: String?,
        isBlocked: (String) -> Boolean = AdultContentFilter::isBlockedUrlOrText,
        isListOrChannel: (String) -> Boolean = { false },
    ): ShareAction {
        val all = text?.let(Urls::extractUrls).orEmpty()
        if (all.size > 1) {
            val safe = all.filterNot(isBlocked)
            return if (safe.isEmpty()) ShareAction.Blocked
            else ShareAction.Bulk(safeUrls = safe, blockedCount = all.size - safe.size)
        }
        val url = Urls.extractUrl(text) ?: return ShareAction.Empty
        if (isBlocked(url)) return ShareAction.Blocked
        val normalized = Urls.normalize(url)
        if (isListOrChannel(normalized)) return ShareAction.OpenListOrChannel(url)
        return ShareAction.VideoChoice(url = url, platformTitle = Urls.platformOf(url).title)
    }

    /** Only allow http/https links when sending or opening streams in external TV/DLNA apps. */
    fun isSafeCastUrl(url: String?): Boolean {
        val trimmed = url?.trim()?.lowercase() ?: return false
        return trimmed.startsWith("https://") || trimmed.startsWith("http://")
    }

    /** Short display preview for the glass share sheet (host + trimmed path). */
    fun shortPreview(url: String, maxLength: Int = 52): String {
        val clean = url.removePrefix("https://").removePrefix("http://").removePrefix("www.")
        return if (clean.length <= maxLength) clean else clean.take(maxLength - 1) + "…"
    }
}
