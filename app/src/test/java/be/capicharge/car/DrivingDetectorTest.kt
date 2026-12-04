package be.capicharge.car

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrivingDetectorTest {
    private val detector = DrivingDetector()

    @Test
    fun `locks as soon as the car moves`() {
        assertFalse(detector.onSpeed(0f, 0))
        assertTrue(detector.onSpeed(12f, 1_000))
        assertTrue(detector.driving)
    }

    @Test
    fun `slow speeds and GPS jitter while parked don't lock`() {
        detector.onSpeed(2f, 0)
        detector.onSpeed(7f, 1_000)
        assertFalse(detector.driving)
    }

    @Test
    fun `a red light doesn't unlock, 15 seconds standing still does`() {
        detector.onSpeed(50f, 0)
        detector.onSpeed(0f, 1_000)
        detector.tick(15_000)
        assertTrue("14 s still: still driving", detector.driving)
        assertTrue(detector.tick(16_000))
        assertFalse(detector.driving)
    }

    @Test
    fun `moving again restarts the 15 seconds`() {
        detector.onSpeed(50f, 0)
        detector.onSpeed(0f, 1_000)
        detector.onSpeed(20f, 10_000)
        detector.onSpeed(0f, 12_000)
        detector.tick(26_000)
        assertTrue(detector.driving)
        detector.tick(27_000)
        assertFalse(detector.driving)
    }

    @Test
    fun `crawling in a queue keeps the lock`() {
        detector.onSpeed(50f, 0)
        detector.onSpeed(0f, 1_000)
        detector.onSpeed(6f, 10_000)
        detector.tick(30_000)
        assertTrue(detector.driving)
    }

    @Test
    fun `no samples keep the lock`() {
        detector.onSpeed(80f, 0)
        detector.tick(120_000)
        assertTrue(detector.driving)
    }

    @Test
    fun `the user's unlock time is used`() {
        detector.stopAfterMs = 60_000
        detector.onSpeed(50f, 0)
        detector.onSpeed(0f, 1_000)
        detector.tick(45_000)
        assertTrue(detector.driving)
        detector.tick(61_000)
        assertFalse(detector.driving)
    }

    @Test
    fun `unlock times read as words`() {
        org.junit.Assert.assertEquals("15 seconds", be.capicharge.browser.durationLabel(15))
        org.junit.Assert.assertEquals("1 minute", be.capicharge.browser.durationLabel(60))
        org.junit.Assert.assertEquals("1 minute 30 seconds", be.capicharge.browser.durationLabel(90))
        org.junit.Assert.assertEquals("2 minutes", be.capicharge.browser.durationLabel(120))
    }
}
