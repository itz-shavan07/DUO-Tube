package com.edureminder.quicktube.core.common

/** One timestamped line parsed from an `.lrc` lyrics file. */
data class LyricLine(val timeMs: Long, val text: String)

/** Pure-JVM parser and lookup helper for synced `.lrc` lyric files. */
object LrcParser {
    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

    /** Parses `.lrc` text into chronologically sorted lines, supporting multiple timestamps per line. */
    fun parse(raw: String): List<LyricLine> {
        if (raw.isBlank()) return emptyList()
        val parsed = mutableListOf<LyricLine>()
        raw.lineSequence().forEach { line ->
            val matches = TIMESTAMP_REGEX.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = line.replace(TIMESTAMP_REGEX, "").trim()
            if (text.isEmpty()) return@forEach
            matches.forEach { m ->
                val min = m.groupValues[1].toLongOrNull() ?: return@forEach
                val sec = m.groupValues[2].toLongOrNull() ?: return@forEach
                val fracRaw = m.groupValues.getOrNull(3).orEmpty()
                val fracMs = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val timeMs = (min * 60_000L) + (sec * 1_000L) + fracMs
                parsed += LyricLine(timeMs, text)
            }
        }
        return parsed.sortedBy { it.timeMs }
    }

    /** Returns the index of the active lyric line for [positionMs], or -1 before the first line. */
    fun findActiveIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || positionMs < lines.first().timeMs) return -1
        var lo = 0
        var hi = lines.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }
}
