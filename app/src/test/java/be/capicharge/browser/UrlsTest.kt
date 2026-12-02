package be.capicharge.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlsTest {

    @Test
    fun bareAddressGetsHttps() {
        assertEquals("https://example.com", Urls.normalize("example.com"))
        assertEquals("https://example.com/a?b=c", Urls.normalize("  example.com/a?b=c "))
        assertEquals("https://localhost:8080/x", Urls.normalize("localhost:8080/x"))
    }

    @Test
    fun addressWithSchemeIsKept() {
        assertEquals("http://example.com", Urls.normalize("http://example.com"))
        assertEquals("https://example.com", Urls.normalize("https://example.com"))
        assertEquals("about:blank", Urls.normalize("about:blank"))
    }

    @Test
    fun emptyStaysEmpty() = assertEquals("", Urls.normalize("   "))

    @Test
    fun onlyPlainHttpIsInsecure() {
        assertTrue(Urls.isInsecure("http://example.com"))
        assertTrue(Urls.isInsecure("HTTP://example.com"))
        assertFalse(Urls.isInsecure("https://example.com"))
        assertFalse(Urls.isInsecure(null))
    }
}
