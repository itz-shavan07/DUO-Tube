package com.edureminder.quicktube.feature.player

import com.edureminder.quicktube.core.common.LrcParser
import com.edureminder.quicktube.core.common.LyricLine
import com.edureminder.quicktube.core.model.FormatKind
import com.edureminder.quicktube.core.model.StreamProtocol
import com.edureminder.quicktube.core.model.VideoDetails
import java.io.File
import java.net.URI

/** Playback mode pill at the top center of the Music Player. */
enum class MusicPlaybackMode { SONG, MV }

val musicSpeedOptions: List<Float> = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

/** Picks the best inline playable video (+ optional separate audio) stream for MV mode. */
internal fun resolveMvStream(details: VideoDetails): Pair<String, String?>? {
    val muxed = details.playbackUrl?.takeIf { it.isNotBlank() }
    val split720 = details.options
        .filter { it.kind == FormatKind.VIDEO && it.protocol == StreamProtocol.HTTP && it.height in 360..720 }
        .maxByOrNull { if (it.audioUrl != null) it.height else it.height - 10 }
    return when {
        split720 != null -> split720.url to split720.audioUrl
        muxed != null -> muxed to null
        details.hlsUrl?.isNotBlank() == true -> details.hlsUrl!! to null
        else -> null
    }
}

/** Human-readable sleep timer chip label for the player menu. */
internal fun formatSleepLabel(sleepAtMs: Long, nowMs: Long = System.currentTimeMillis()): String = when {
    sleepAtMs == -1L -> "End of track"
    sleepAtMs <= 0L -> "Off"
    else -> {
        val remainMin = ((sleepAtMs - nowMs).coerceAtLeast(0L) / 60_000L) + 1L
        "${remainMin}m left"
    }
}

/** Reads a sibling `.lrc` sidecar next to a local `file://` audio track if present and bounded in size. */
internal fun loadLocalLrcLines(mediaUri: String?): Pair<String, List<LyricLine>>? {
    val uriStr = mediaUri?.takeIf { it.startsWith("file:") } ?: return null
    val path = runCatching { URI(uriStr).path }.getOrNull() ?: return null
    val audioFile = File(path)
    val sidecar = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
    if (!sidecar.exists() || !sidecar.isFile || sidecar.length() > 512_000L) return null
    val parsed = runCatching { LrcParser.parse(sidecar.readText(Charsets.UTF_8)) }.getOrNull()
    return parsed?.takeIf { it.isNotEmpty() }?.let { sidecar.name to it }
}
