package com.edureminder.quicktube.core.common

/**
 * Clean-room Shorts classification helper.
 * Official YouTube metadata does not expose a guaranteed `isShort` flag on every surface,
 * so classification combines explicit extractor flags, `/shorts/` permalinks, and bounded duration.
 */
object ShortsClassifier {
    const val DEFAULT_MAX_SHORT_SECONDS: Long = 60L
    const val SEARCH_MAX_SHORT_SECONDS: Long = 180L
    const val DEFAULT_MAX_SHORT_MS: Long = 65_000L

    fun isShort(
        url: String?,
        isShortFlag: Boolean = false,
        durationSec: Long = -1L,
        maxDurationSec: Long = DEFAULT_MAX_SHORT_SECONDS,
    ): Boolean = isShortFlag ||
        Urls.isYouTubeShortsUrl(url) ||
        durationSec in 1L..maxDurationSec

    fun isShortMs(
        url: String?,
        durationMs: Long,
        maxDurationMs: Long = DEFAULT_MAX_SHORT_MS,
    ): Boolean = Urls.isYouTubeShortsUrl(url) || durationMs in 1L..maxDurationMs
}

/**
 * Tracks seen item keys across paginated feed loads to prevent duplicate cards and infinite
 * pagination loops when upstream pages return only already-seen items or repeated empty pages.
 */
class FeedPaginationGuard(
    private val maxConsecutiveEmptyPages: Int = DEFAULT_MAX_EMPTY_PAGES,
) {
    private val seen = HashSet<String>()
    private var emptyPages = 0

    val seenCount: Int get() = seen.size
    val consecutiveEmptyPages: Int get() = emptyPages

    fun reset(initialUrls: Iterable<String> = emptyList()) {
        seen.clear()
        emptyPages = 0
        initialUrls.forEach { seen.add(canonicalKey(it)) }
    }

    /**
     * Filters [items] to entries not yet seen, updates empty-page counters, and returns
     * both the new unique items and whether pagination should continue for [upstreamNext].
     */
    fun <T> acceptPage(
        items: List<T>,
        upstreamNext: Any?,
        urlOf: (T) -> String,
    ): PageAcceptance<T> {
        val fresh = ArrayList<T>(items.size)
        for (item in items) {
            if (seen.add(canonicalKey(urlOf(item)))) {
                fresh.add(item)
            }
        }
        if (fresh.isEmpty()) {
            emptyPages++
        } else {
            emptyPages = 0
        }
        val allowMore = upstreamNext != null && emptyPages < maxConsecutiveEmptyPages
        return PageAcceptance(
            newItems = fresh,
            nextPage = if (allowMore) upstreamNext else null,
            stoppedByEmptyCap = upstreamNext != null && !allowMore,
        )
    }

    data class PageAcceptance<T>(
        val newItems: List<T>,
        val nextPage: Any?,
        val stoppedByEmptyCap: Boolean,
    )

    companion object {
        const val DEFAULT_PREFETCH_THRESHOLD: Int = 5
        const val DEFAULT_MAX_EMPTY_PAGES: Int = 5

        fun canonicalKey(url: String): String =
            Urls.youtubeVideoId(url)?.let { "yt:$it" } ?: url.trim().lowercase()

        /** True when [lastVisibleIndex] is within [threshold] items of the end of a non-empty list. */
        fun shouldPrefetch(
            totalItems: Int,
            lastVisibleIndex: Int,
            threshold: Int = DEFAULT_PREFETCH_THRESHOLD,
        ): Boolean = totalItems > 0 && lastVisibleIndex >= (totalItems - 1 - threshold.coerceAtLeast(0))
    }
}

/**
 * Bounded exponential backoff helper for transient HTTP and IO failures.
 * Never retries client/auth/captcha codes (401, 403, 404, 410, 429).
 */
object RetryBackoff {
    const val DEFAULT_INITIAL_DELAY_MS: Long = 500L
    const val DEFAULT_MAX_DELAY_MS: Long = 4_000L

    fun shouldRetryHttpStatus(code: Int): Boolean = code == 408 || code in 500..599

    fun delayMs(
        errorCount: Int,
        initialMs: Long = DEFAULT_INITIAL_DELAY_MS,
        maxMs: Long = DEFAULT_MAX_DELAY_MS,
    ): Long {
        if (errorCount <= 1) return initialMs.coerceAtMost(maxMs)
        val shift = (errorCount - 1).coerceAtMost(10)
        val factor = 1L shl shift
        val computed = if (initialMs > Long.MAX_VALUE / factor) maxMs else initialMs * factor
        return computed.coerceAtMost(maxMs)
    }
}

/** Maps raw network/extractor errors to concise, user-safe messages for feed/search/list UI. */
object FeedErrors {
    fun friendly(raw: String?, fallback: String = "Couldn't load right now. Tap to retry."): String {
        val e = raw.orEmpty()
        val low = e.lowercase()
        return when {
            e.isBlank() -> fallback
            "adult" in low || "restricted" in low || "blocked" in low -> e
            "unknownhost" in low || "unable to resolve host" in low || "no internet" in low || "network is unreachable" in low ->
                "You're offline. Check your connection and try again."
            "timeout" in low || "timed out" in low ->
                "Connection timed out. Tap to retry."
            "429" in e || "recaptcha" in low || "too many requests" in low ->
                "Too many requests right now. Wait a moment and try again."
            "500" in e || "502" in e || "503" in e || "504" in e ->
                "Service is temporarily busy. Try again shortly."
            "403" in e || "401" in e || "sign in" in low || "login" in low ->
                "Access unavailable right now. Please try again."
            "404" in e || "not found" in low ->
                "Content is no longer available."
            e.length <= 48 && '/' !in e && "Exception" !in e && "http" !in low && ':' !in e -> e
            else -> fallback
        }
    }
}
