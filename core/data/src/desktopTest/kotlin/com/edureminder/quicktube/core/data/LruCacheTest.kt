package com.edureminder.quicktube.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LruCacheTest {
    @Test
    fun evictsLeastRecentlyUsedAndSupportsClear() {
        val cache = LruCache<String, Int>(2)
        cache.put("a", 1)
        cache.put("b", 2)
        // Touch "a" so "b" becomes least recently used.
        assertEquals(1, cache.get("a"))
        cache.put("c", 3)

        assertEquals(2, cache.size())
        assertNull(cache.get("b"))
        assertEquals(1, cache.get("a"))
        assertEquals(3, cache.get("c"))

        assertEquals(1, cache.remove("a"))
        assertEquals(1, cache.size())
        cache.clear()
        assertEquals(0, cache.size())
    }
}
