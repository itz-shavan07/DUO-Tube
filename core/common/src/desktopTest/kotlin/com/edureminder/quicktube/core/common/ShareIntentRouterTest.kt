package com.edureminder.quicktube.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareIntentRouterTest {
    @Test
    fun emptyOrPlainTextReturnsEmpty() {
        assertEquals(ShareAction.Empty, ShareIntentRouter.classify(null))
        assertEquals(ShareAction.Empty, ShareIntentRouter.classify(""))
        assertEquals(ShareAction.Empty, ShareIntentRouter.classify("hello world without link"))
    }

    @Test
    fun blockedSingleUrlReturnsBlocked() {
        val res = ShareIntentRouter.classify(
            text = "https://blocked.example/video",
            isBlocked = { it.contains("blocked.example") },
        )
        assertEquals(ShareAction.Blocked, res)
    }

    @Test
    fun multipleLinksFilterBlockedAndReturnBulk() {
        val text = "https://youtu.be/aaaaaaaaaaa\nhttps://blocked.example/x\nhttps://youtu.be/bbbbbbbbbbb"
        val res = ShareIntentRouter.classify(
            text = text,
            isBlocked = { it.contains("blocked.example") },
        )
        assertTrue(res is ShareAction.Bulk)
        val bulk = res as ShareAction.Bulk
        assertEquals(listOf("https://youtu.be/aaaaaaaaaaa", "https://youtu.be/bbbbbbbbbbb"), bulk.safeUrls)
        assertEquals(1, bulk.blockedCount)
    }

    @Test
    fun allBlockedBulkReturnsBlocked() {
        val text = "https://blocked.example/1\nhttps://blocked.example/2"
        val res = ShareIntentRouter.classify(
            text = text,
            isBlocked = { it.contains("blocked.example") },
        )
        assertEquals(ShareAction.Blocked, res)
    }

    @Test
    fun playlistOrChannelOpensDirectlyInApp() {
        val res = ShareIntentRouter.classify(
            text = "https://www.youtube.com/playlist?list=PL123456",
            isBlocked = { false },
            isListOrChannel = { it.contains("playlist?list=") },
        )
        assertEquals(ShareAction.OpenListOrChannel("https://www.youtube.com/playlist?list=PL123456"), res)
    }

    @Test
    fun singleVideoLinkRoutesToDualPlayDownloadChoice() {
        val yt = ShareIntentRouter.classify(
            text = "Watch this! https://youtu.be/dQw4w9WgXcQ",
            isBlocked = { false },
        )
        assertEquals(ShareAction.VideoChoice("https://youtu.be/dQw4w9WgXcQ", "YouTube"), yt)

        val ig = ShareIntentRouter.classify(
            text = "https://www.instagram.com/reel/AbCdEf123/",
            isBlocked = { false },
        )
        assertEquals(ShareAction.VideoChoice("https://www.instagram.com/reel/AbCdEf123/", "Instagram"), ig)
    }

    @Test
    fun castUrlValidationAllowsOnlyHttpAndHttps() {
        assertTrue(ShareIntentRouter.isSafeCastUrl("https://www.youtube.com/watch?v=abcdefghijk"))
        assertTrue(ShareIntentRouter.isSafeCastUrl("  http://192.168.1.5:8080/video.mp4 "))
        assertFalse(ShareIntentRouter.isSafeCastUrl("file:///sdcard/video.mp4"))
        assertFalse(ShareIntentRouter.isSafeCastUrl("content://media/external/video/1"))
        assertFalse(ShareIntentRouter.isSafeCastUrl("javascript:alert(1)"))
        assertFalse(ShareIntentRouter.isSafeCastUrl(null))
        assertFalse(ShareIntentRouter.isSafeCastUrl(""))
    }

    @Test
    fun shortPreviewStripsSchemeAndTruncatesCleanly() {
        assertEquals(
            "youtu.be/dQw4w9WgXcQ",
            ShareIntentRouter.shortPreview("https://www.youtu.be/dQw4w9WgXcQ"),
        )
        val longUrl = "https://example.com/" + "a".repeat(80)
        val preview = ShareIntentRouter.shortPreview(longUrl, maxLength = 30)
        assertEquals(30, preview.length)
        assertTrue(preview.endsWith("…"))
    }
}
