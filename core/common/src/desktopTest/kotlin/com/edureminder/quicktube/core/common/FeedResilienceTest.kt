package com.edureminder.quicktube.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedResilienceTest {
    @Test
    fun detectsYouTubeShortsUrls() {
        assertTrue(Urls.isYouTubeShortsUrl("https://www.youtube.com/shorts/abcdefghijk"))
        assertTrue(Urls.isYouTubeShortsUrl("https://m.youtube.com/shorts/AbCd_123-xy?feature=share"))
        assertTrue(Urls.isYouTubeShortsUrl("https://youtube.com/shorts/12345678901/"))
        assertFalse(Urls.isYouTubeShortsUrl("https://www.youtube.com/watch?v=abcdefghijk"))
        assertFalse(Urls.isYouTubeShortsUrl("https://www.youtube.com/shorts/tooShort"))
        assertFalse(Urls.isYouTubeShortsUrl("https://example.com/shorts/abcdefghijk"))
        assertFalse(Urls.isYouTubeShortsUrl(null))
    }

    @Test
    fun shortsClassifierUsesFlagUrlOrDuration() {
        assertTrue(ShortsClassifier.isShort("https://www.youtube.com/watch?v=abcdefghijk", isShortFlag = true))
        assertTrue(ShortsClassifier.isShort("https://www.youtube.com/shorts/abcdefghijk", durationSec = 95))
        assertTrue(ShortsClassifier.isShort("https://www.youtube.com/watch?v=abcdefghijk", durationSec = 60))
        assertFalse(ShortsClassifier.isShort("https://www.youtube.com/watch?v=abcdefghijk", durationSec = 61))
        assertTrue(
            ShortsClassifier.isShort(
                "https://www.youtube.com/watch?v=abcdefghijk",
                durationSec = 180,
                maxDurationSec = ShortsClassifier.SEARCH_MAX_SHORT_SECONDS,
            ),
        )
        assertFalse(ShortsClassifier.isShort("https://www.youtube.com/watch?v=abcdefghijk", durationSec = -1))
        assertTrue(ShortsClassifier.isShortMs("https://www.youtube.com/watch?v=abcdefghijk", durationMs = 45_000L))
        assertFalse(ShortsClassifier.isShortMs("https://www.youtube.com/watch?v=abcdefghijk", durationMs = 0L))
        assertFalse(ShortsClassifier.isShortMs("https://www.youtube.com/watch?v=abcdefghijk", durationMs = 90_000L))
    }

    @Test
    fun paginationGuardDeduplicatesByVideoIdAndCapsEmptyPages() {
        val guard = FeedPaginationGuard(maxConsecutiveEmptyPages = 3)
        val first = guard.acceptPage(
            items = listOf(
                "https://www.youtube.com/watch?v=aaaaaaaaaa1",
                "https://youtu.be/aaaaaaaaaa1",
                "https://www.youtube.com/shorts/bbbbbbbbbb2",
            ),
            upstreamNext = "tok1",
            urlOf = { it },
        )
        assertEquals(2, first.newItems.size)
        assertEquals("tok1", first.nextPage)
        assertFalse(first.stoppedByEmptyCap)
        assertEquals(2, guard.seenCount)

        // Two duplicate-only pages are allowed before the cap trips on the 3rd.
        val dup1 = guard.acceptPage(listOf("https://m.youtube.com/watch?v=bbbbbbbbbb2"), "tok2") { it }
        assertTrue(dup1.newItems.isEmpty())
        assertEquals("tok2", dup1.nextPage)
        assertEquals(1, guard.consecutiveEmptyPages)

        val dup2 = guard.acceptPage(emptyList<String>(), "tok3") { it }
        assertEquals("tok3", dup2.nextPage)
        assertEquals(2, guard.consecutiveEmptyPages)

        val dup3 = guard.acceptPage(listOf("https://www.youtube.com/watch?v=aaaaaaaaaa1"), "tok4") { it }
        assertNull(dup3.nextPage)
        assertTrue(dup3.stoppedByEmptyCap)

        // A reset clears seen keys and the empty counter.
        guard.reset()
        assertEquals(0, guard.seenCount)
        assertEquals(0, guard.consecutiveEmptyPages)
        val afterReset = guard.acceptPage(listOf("https://www.youtube.com/watch?v=aaaaaaaaaa1"), "tok5") { it }
        assertEquals(1, afterReset.newItems.size)
        assertNotNull(afterReset.nextPage)
    }

    @Test
    fun paginationGuardResetsEmptyStreakOnFreshItem() {
        val guard = FeedPaginationGuard(maxConsecutiveEmptyPages = 2)
        guard.acceptPage(listOf("https://www.youtube.com/watch?v=aaaaaaaaaa1"), "t1") { it }
        val dup = guard.acceptPage(listOf("https://www.youtube.com/watch?v=aaaaaaaaaa1"), "t2") { it }
        assertEquals(1, guard.consecutiveEmptyPages)
        assertEquals("t2", dup.nextPage)
        val fresh = guard.acceptPage(listOf("https://www.youtube.com/watch?v=cccccccccc3"), "t3") { it }
        assertEquals(0, guard.consecutiveEmptyPages)
        assertEquals("t3", fresh.nextPage)
    }

    @Test
    fun prefetchThresholdMatchesBoundary() {
        assertFalse(FeedPaginationGuard.shouldPrefetch(totalItems = 0, lastVisibleIndex = 0, threshold = 5))
        assertFalse(FeedPaginationGuard.shouldPrefetch(totalItems = 20, lastVisibleIndex = 13, threshold = 5))
        assertTrue(FeedPaginationGuard.shouldPrefetch(totalItems = 20, lastVisibleIndex = 14, threshold = 5))
        assertTrue(FeedPaginationGuard.shouldPrefetch(totalItems = 20, lastVisibleIndex = 19, threshold = 5))
    }

    @Test
    fun retryBackoffOnlyRetriesTransientErrorsAndCapsDelay() {
        assertTrue(RetryBackoff.shouldRetryHttpStatus(408))
        assertTrue(RetryBackoff.shouldRetryHttpStatus(500))
        assertTrue(RetryBackoff.shouldRetryHttpStatus(503))
        assertFalse(RetryBackoff.shouldRetryHttpStatus(401))
        assertFalse(RetryBackoff.shouldRetryHttpStatus(403))
        assertFalse(RetryBackoff.shouldRetryHttpStatus(404))
        assertFalse(RetryBackoff.shouldRetryHttpStatus(410))
        assertFalse(RetryBackoff.shouldRetryHttpStatus(429))

        assertEquals(500L, RetryBackoff.delayMs(1))
        assertEquals(1_000L, RetryBackoff.delayMs(2))
        assertEquals(2_000L, RetryBackoff.delayMs(3))
        assertEquals(4_000L, RetryBackoff.delayMs(4))
        assertEquals(4_000L, RetryBackoff.delayMs(12))
    }

    @Test
    fun feedErrorsHideTechnicalDetails() {
        assertEquals(
            "You're offline. Check your connection and try again.",
            FeedErrors.friendly("java.net.UnknownHostException: www.youtube.com"),
        )
        assertEquals(
            "Too many requests right now. Wait a moment and try again.",
            FeedErrors.friendly("reCaptcha Challenge requested (429)"),
        )
        assertEquals(
            "Connection timed out. Tap to retry.",
            FeedErrors.friendly("SocketTimeoutException: read timed out"),
        )
        assertEquals(
            "Service is temporarily busy. Try again shortly.",
            FeedErrors.friendly("HTTP 503 Service Unavailable"),
        )
        assertEquals(
            "Couldn't load right now. Tap to retry.",
            FeedErrors.friendly("java.io.IOException: /data/user/0/foo/bar: unexpected EOF"),
        )
    }
}
