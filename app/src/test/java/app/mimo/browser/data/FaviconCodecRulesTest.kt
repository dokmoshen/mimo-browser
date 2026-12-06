package app.mimo.browser.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FaviconCodecRulesTest {

    @Test
    fun neverUpscales() {
        assertEquals(16 to 16, FaviconCodecRules.targetSize(16, 16))
        assertEquals(32 to 32, FaviconCodecRules.targetSize(32, 32))
    }

    @Test
    fun scalesDownProportionally() {
        assertEquals(96 to 96, FaviconCodecRules.targetSize(180, 180))
        assertEquals(96 to 48, FaviconCodecRules.targetSize(200, 100))
    }

    @Test
    fun rejectsImpossibleDimensions() {
        assertNull(FaviconCodecRules.targetSize(0, 16))
        assertNull(FaviconCodecRules.targetSize(16, -1))
        assertNull(FaviconCodecRules.targetSize(4097, 16))
    }

    @Test
    fun byteLimit() {
        assertTrue(FaviconCodecRules.shouldStore(ByteArray(100)))
        assertFalse(FaviconCodecRules.shouldStore(ByteArray(64_001)))
        assertFalse(FaviconCodecRules.shouldStore(ByteArray(0)))
    }
}
