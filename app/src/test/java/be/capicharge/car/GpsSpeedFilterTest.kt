package be.capicharge.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsSpeedFilterTest {
    private val filter = GpsSpeedFilter()

    /** km/h → m/s, for readable tests. */
    private fun ms(kmh: Float) = kmh / 3.6f

    @Test
    fun `speeds within the GPS's own error count as standing still`() {
        assertEquals(0f, filter.onSample(ms(4f), speedErrorMs = ms(6f), positionErrorM = 5f))
    }

    @Test
    fun `a poor position fix counts as standing still`() {
        assertEquals(0f, filter.onSample(ms(20f), speedErrorMs = null, positionErrorM = 80f))
    }

    @Test
    fun `one spike while parked doesn't lock`() {
        val detector = DrivingDetector()
        val speeds = listOf(0f, 0f, 14f, 0f, 0f, 0f)
        speeds.forEachIndexed { i, kmh -> detector.onSpeed(filter.onSample(ms(kmh), null, 5f), i * 1_000L) }
        assertFalse(detector.driving)
    }

    @Test
    fun `a spike as the very first sample doesn't lock`() {
        val detector = DrivingDetector()
        listOf(15f, 0f, 0f).forEachIndexed { i, kmh -> detector.onSpeed(filter.onSample(ms(kmh), null, 5f), i * 1_000L) }
        assertFalse(detector.driving)
    }

    @Test
    fun `a real drive locks within a few seconds`() {
        val detector = DrivingDetector()
        listOf(15f, 25f, 30f).forEachIndexed { i, kmh -> detector.onSpeed(filter.onSample(ms(kmh), null, 5f), i * 1_000L) }
        assertTrue(detector.driving)
    }

    @Test
    fun `wandering GPS while parked still unlocks`() {
        val detector = DrivingDetector()
        detector.onSpeed(50f, 0)
        // Parked: the GPS keeps reporting a few km/h, within its error margin, plus a spike.
        val wander = listOf(4f, 6f, 3f, 12f, 5f, 4f, 7f, 2f, 5f, 4f, 6f, 3f, 5f, 4f, 6f, 5f, 4f, 3f, 5f)
        wander.forEachIndexed { i, kmh ->
            detector.onSpeed(filter.onSample(ms(kmh), speedErrorMs = ms(8f), positionErrorM = 10f), (i + 1) * 1_000L)
        }
        assertFalse("unlocked after 15 s despite the wandering", detector.driving)
    }
}
