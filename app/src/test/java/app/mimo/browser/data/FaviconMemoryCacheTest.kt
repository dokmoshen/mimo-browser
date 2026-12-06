package app.mimo.browser.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FaviconMemoryCacheTest {

    @Test
    fun evictsEldestEntry() {
        val cache = FaviconMemoryCache<String>(maxEntries = 2)
        cache.put("a", "A")
        cache.put("b", "B")
        cache.put("c", "C")
        assertNull(cache.peek("a"))
        assertEquals("B", cache.peek("b"))
        assertEquals("C", cache.peek("c"))
        assertEquals(2, cache.size())
    }

    @Test
    fun recentAccessSurvivesEviction() {
        val cache = FaviconMemoryCache<String>(maxEntries = 2)
        cache.put("a", "A")
        cache.put("b", "B")
        cache.peek("a")
        cache.put("c", "C")
        assertEquals("A", cache.peek("a"))
        assertNull(cache.peek("b"))
    }

    @Test
    fun evictAllClears() {
        val cache = FaviconMemoryCache<String>(maxEntries = 3)
        cache.put("a", "A")
        cache.evictAll()
        assertNull(cache.peek("a"))
        assertEquals(0, cache.size())
    }
}
