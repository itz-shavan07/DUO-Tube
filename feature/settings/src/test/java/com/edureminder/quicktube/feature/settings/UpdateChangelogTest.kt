package com.edureminder.quicktube.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateChangelogTest {
    @Test
    fun parsesMarkdownBulletsAndSkipsHeaders() {
        val raw = """
            ## What's New
            - Glassmorphism Me hub
            * Custom Update Screen
            • Built-in Instagram viewer

            ## Internal
            Plain summary line
        """.trimIndent()
        assertEquals(
            listOf(
                "Glassmorphism Me hub",
                "Custom Update Screen",
                "Built-in Instagram viewer",
                "Plain summary line",
            ),
            parseChangelogLines(raw),
        )
    }

    @Test
    fun capsChangelogLinesAtTwelve() {
        val raw = (1..20).joinToString("\n") { "- Change $it" }
        assertEquals(12, parseChangelogLines(raw).size)
    }
}
