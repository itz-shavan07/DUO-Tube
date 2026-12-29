package com.edureminder.quicktube.chat.matrix.data

import com.edureminder.quicktube.chat.matrix.push.MatrixNotificationDeduplicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MatrixModelsAndDeviceTest {
    @Test
    fun parsesDeviceListAndSortsCurrentDeviceFirst() {
        val json = """
            {
              "devices": [
                {"device_id": "OLD1", "display_name": "Old Phone", "last_seen_ts": 1000},
                {"device_id": "CUR1", "display_name": "DUO Tube", "last_seen_ts": 500},
                {"device_id": "NEW2", "display_name": "", "last_seen_ts": 2000}
              ]
            }
        """.trimIndent()
        val parsed = MatrixDeviceApi.parseDeviceListJson(json, currentDeviceId = "CUR1")
        assertEquals(3, parsed.size)
        assertEquals("CUR1", parsed[0].deviceId)
        assertTrue(parsed[0].isCurrent)
        assertEquals("NEW2", parsed[1].deviceId)
        assertEquals("NEW2", parsed[1].displayName)
        assertEquals("OLD1", parsed[2].deviceId)
        assertFalse(parsed[2].isCurrent)
    }

    @Test
    fun mergesAndRemovesOwnReactionsProperly() {
        val step1 = MatrixModelHelpers.mergeReactions(emptyList(), "👍", "@me:matrix.org")
        assertEquals(1, step1.size)
        assertEquals(1, step1[0].count)
        assertTrue(step1[0].reactedByMe)

        val step2 = MatrixModelHelpers.mergeReactions(
            listOf(MatrixReaction("👍", listOf("@other:matrix.org"), reactedByMe = false)),
            "👍",
            "@me:matrix.org",
        )
        assertEquals(2, step2[0].count)
        assertTrue(step2[0].reactedByMe)

        val step3 = MatrixModelHelpers.mergeReactions(step2, "👍", "@me:matrix.org")
        assertEquals(1, step3[0].count)
        assertFalse(step3[0].reactedByMe)

        val step4 = MatrixModelHelpers.mergeReactions(step1, "👍", "@me:matrix.org")
        assertTrue(step4.isEmpty())
    }

    @Test
    fun deduplicatorPreventsDuplicatesAndBoundsMemory() {
        val dedup = MatrixNotificationDeduplicator(maxEntries = 3)
        assertTrue(dedup.shouldShow("\$e1"))
        assertFalse(dedup.shouldShow("\$e1"))
        assertTrue(dedup.shouldShow("\$e2"))
        assertTrue(dedup.shouldShow("\$e3"))
        assertTrue(dedup.shouldShow("\$e4")) // evicts $e1
        assertTrue(dedup.shouldShow("\$e1"))
        dedup.clear()
        assertTrue(dedup.shouldShow("\$e4"))
    }
}
