package com.edureminder.quicktube.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {
    @Test
    fun parsesAndSortsTimestampedLinesIncludingMultiTags() {
        val raw = """
            [ti:Sample Song]
            [ar:Artist]
            [00:10.50][01:00.00]Chorus line
            [00:05.2]Intro line
            [00:20.123]Verse line
            [00:25.00]
        """.trimIndent()
        val lines = LrcParser.parse(raw)
        assertEquals(4, lines.size)
        assertEquals(5_200L, lines[0].timeMs)
        assertEquals("Intro line", lines[0].text)
        assertEquals(10_500L, lines[1].timeMs)
        assertEquals("Chorus line", lines[1].text)
        assertEquals(20_123L, lines[2].timeMs)
        assertEquals("Verse line", lines[2].text)
        assertEquals(60_000L, lines[3].timeMs)
        assertEquals("Chorus line", lines[3].text)
    }

    @Test
    fun findsActiveLineForPlaybackPosition() {
        val lines = LrcParser.parse("[00:05.00]One\n[00:10.00]Two\n[00:20.00]Three")
        assertEquals(-1, LrcParser.findActiveIndex(lines, 1_000L))
        assertEquals(0, LrcParser.findActiveIndex(lines, 5_000L))
        assertEquals(0, LrcParser.findActiveIndex(lines, 9_999L))
        assertEquals(1, LrcParser.findActiveIndex(lines, 12_000L))
        assertEquals(2, LrcParser.findActiveIndex(lines, 99_000L))
        assertTrue(LrcParser.parse("").isEmpty())
    }
}
