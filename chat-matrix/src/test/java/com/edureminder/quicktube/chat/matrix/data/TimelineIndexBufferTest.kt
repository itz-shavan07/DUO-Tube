package com.edureminder.quicktube.chat.matrix.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineIndexBufferTest {
    @Test
    fun keepsSdkIndicesAlignedWhenNonMessagePlaceholdersArePresent() {
        val buffer = TimelineIndexBuffer<String>()
        // Index 0 = date divider (null), 1 = msg A, 2 = state event (null), 3 = msg B
        buffer.reset(listOf(null, "A", null, "B"))
        assertEquals(4, buffer.rawSize)
        assertEquals(listOf("A", "B"), buffer.visibleItems())

        // SDK updates index 3 ("B" -> "B-edited")
        buffer.set(3, "B-edited")
        assertEquals(listOf("A", "B-edited"), buffer.visibleItems())

        // SDK inserts message at index 2 (between A and state event)
        buffer.insert(2, "A2")
        assertEquals(listOf("A", "A2", "B-edited"), buffer.visibleItems())

        // SDK removes index 1 ("A")
        buffer.remove(1)
        assertEquals(listOf("A2", "B-edited"), buffer.visibleItems())

        // SDK pushes null divider to front and message to back
        buffer.pushFront(null)
        buffer.pushBack("C")
        assertEquals(listOf("A2", "B-edited", "C"), buffer.visibleItems())

        // SDK pops front divider and truncates back
        buffer.popFront()
        buffer.truncate(2)
        assertEquals(listOf("A2"), buffer.visibleItems())

        buffer.append(listOf(null, "D"))
        assertEquals(listOf("A2", "D"), buffer.visibleItems())

        buffer.popBack()
        assertEquals(listOf("A2"), buffer.visibleItems())

        buffer.clear()
        assertEquals(emptyList<String>(), buffer.visibleItems())
        assertEquals(0, buffer.rawSize)
    }
}
