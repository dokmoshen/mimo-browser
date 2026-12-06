package app.mimo.browser.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FaviconKeyTest {

    @Test
    fun schemesShareOneKey() {
        assertEquals("example.com", FaviconKey.of("https://example.com/page"))
        assertEquals("example.com", FaviconKey.of("http://example.com/other"))
    }

    @Test
    fun stripsWwwPortAndNoise() {
        assertEquals("example.com", FaviconKey.of("https://www.example.com:8080/a?b=1#c"))
        assertEquals("example.com", FaviconKey.of("https://user:pass@Example.COM./path"))
        assertEquals("example.com", FaviconKey.of("  HTTPS://WWW.EXAMPLE.COM  "))
    }

    @Test
    fun rejectsNonHttpAndEmpty() {
        assertNull(FaviconKey.of(""))
        assertNull(FaviconKey.of("   "))
        assertNull(FaviconKey.of("data:image/png;base64,abc"))
        assertNull(FaviconKey.of("about:blank"))
        assertNull(FaviconKey.of("file:///sdcard/page.html"))
        assertNull(FaviconKey.of("content://media/item"))
        assertNull(FaviconKey.of("javascript:alert(1)"))
        assertNull(FaviconKey.of("https://"))
        assertNull(FaviconKey.of("https://www."))
    }

    @Test
    fun keepsIpAndLocalhost() {
        assertEquals("192.168.1.10", FaviconKey.of("http://192.168.1.10:8080/"))
        assertEquals("localhost", FaviconKey.of("http://localhost:3000/"))
        assertEquals("[::1]", FaviconKey.of("http://[::1]:8080/"))
    }

    @Test
    fun keepsPunycodeAndPlainHost() {
        assertEquals("xn--80ak6aa92e.com", FaviconKey.of("https://xn--80ak6aa92e.com/"))
        assertEquals("пример.рф", FaviconKey.of("https://пример.рф/"))
    }
}
