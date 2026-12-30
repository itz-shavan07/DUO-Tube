package com.edureminder.quicktube.feature.player

import com.edureminder.quicktube.core.model.DownloadOption
import com.edureminder.quicktube.core.model.FormatKind
import com.edureminder.quicktube.core.model.MediaItem
import com.edureminder.quicktube.core.model.StreamProtocol
import com.edureminder.quicktube.core.model.VideoDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MusicPlayerHelpersTest {
    private fun details(
        playbackUrl: String? = null,
        hlsUrl: String? = null,
        options: List<DownloadOption> = emptyList(),
    ) = VideoDetails(
        item = MediaItem(url = "https://www.youtube.com/watch?v=abcdefghijk", title = "Song"),
        description = "",
        likeCount = 0,
        subscriberCount = 0,
        uploadDate = null,
        playbackUrl = playbackUrl,
        playbackMime = "video/mp4",
        hlsUrl = hlsUrl,
        dashUrl = null,
        audioPlaybackUrl = null,
        options = options,
        related = emptyList(),
        commentsUrl = null,
    )

    @Test
    fun resolvesSplit720pOrMuxedOrHlsForMvMode() {
        val split = DownloadOption(
            id = "v136",
            kind = FormatKind.VIDEO,
            title = "720p",
            info = "",
            ext = "mp4",
            mimeType = "video/mp4",
            url = "https://cdn.example/v720.mp4",
            audioUrl = "https://cdn.example/a128.m4a",
            height = 720,
            protocol = StreamProtocol.HTTP,
        )
        assertEquals("https://cdn.example/v720.mp4" to "https://cdn.example/a128.m4a", resolveMvStream(details(options = listOf(split))))
        assertEquals("https://cdn.example/muxed.mp4" to null, resolveMvStream(details(playbackUrl = "https://cdn.example/muxed.mp4")))
        assertEquals("https://cdn.example/live.m3u8" to null, resolveMvStream(details(hlsUrl = "https://cdn.example/live.m3u8")))
        assertNull(resolveMvStream(details()))
    }

    @Test
    fun formatsSleepLabelsCorrectly() {
        assertEquals("Off", formatSleepLabel(0L, nowMs = 1_000L))
        assertEquals("End of track", formatSleepLabel(-1L, nowMs = 1_000L))
        assertEquals("15m left", formatSleepLabel(1_000L + 14 * 60_000L + 5_000L, nowMs = 1_000L))
    }
}
