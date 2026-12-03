package be.capicharge.session

import be.capicharge.browser.splitAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SitesTest {

    @Test
    fun hostDropsWwwAndCase() {
        assertEquals("youtube.com", Sites.host("https://www.YouTube.com/watch?v=1"))
        assertEquals("vrt.be", Sites.host("https://www.vrt.be/vrtmax/"))
        assertEquals("", Sites.host("not a url"))
    }

    @Test
    fun samePageIgnoresSchemeWwwAndTrailingSlash() {
        assertTrue(Sites.samePage("https://www.vrt.be/vrtmax/", "http://vrt.be/vrtmax"))
        assertTrue(Sites.samePage("https://www.youtube.com", "https://youtube.com/"))
        assertFalse(Sites.samePage("https://youtube.com", "https://youtube.com/watch?v=1"))
        assertFalse(Sites.samePage("https://vrt.be/vrtmax", "https://vrt.be/nws"))
    }

    @Test
    fun monogramIsFirstLetterOrDigit() {
        assertEquals('V', Sites.monogram("vrt max", "https://www.vrt.be"))
        assertEquals('Y', Sites.monogram("  ", "https://www.youtube.com"))
        assertEquals('3', Sites.monogram("3FM", "https://npo.nl"))
    }

    @Test
    fun tileIsStablePerHostAndInRange() {
        val a = Sites.tileIndex("https://www.wikipedia.org")
        assertEquals(a, Sites.tileIndex("https://wikipedia.org/wiki/Capybara"))
        repeat(50) { i -> assertTrue(Sites.tileIndex("https://site$i.com") in 0..7) }
    }

    @Test
    fun faviconFileNameIsSafe() {
        assertEquals("vtmgo.be.png", Sites.faviconFileName("https://www.vtmgo.be/kijk"))
    }

    @Test
    fun addressSplitsHostAndPath() {
        assertEquals("en.wikipedia.org" to "/wiki/Charging_station", splitAddress("https://en.wikipedia.org/wiki/Charging_station"))
        assertEquals("youtube.com" to "", splitAddress("https://www.youtube.com/"))
        assertEquals("example.com" to "/s?q=1", splitAddress("http://example.com/s?q=1"))
    }

    @Test
    fun defaultPinsAreTheUsersChoice() {
        assertEquals(listOf("YouTube", "Wikipedia", "VRT MAX", "VTM GO", "Telenet TV"), DEFAULT_PINS.map { it.first })
        assertTrue(DEFAULT_PINS.all { it.second.startsWith("https://") })
    }

    @Test
    fun siteHostDropsMobilePrefix() {
        assertEquals("youtube.com", Sites.siteHost("https://m.youtube.com/watch?v=1"))
        assertEquals("youtube.com", Sites.siteHost("https://www.youtube.com"))
        assertEquals("m.be", Sites.siteHost("https://m.be/"))
    }
}
