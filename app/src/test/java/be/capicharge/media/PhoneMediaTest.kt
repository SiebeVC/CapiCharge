package be.capicharge.media

import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneMediaTest {
    private val both = setOf(MediaKind.PHOTO, MediaKind.VIDEO)

    @Test
    fun `no accept list or a wildcard offers photos and videos`() {
        assertEquals(both, kindsFor(emptyList()))
        assertEquals(both, kindsFor(listOf("")))
        assertEquals(both, kindsFor(listOf("*/*")))
    }

    @Test
    fun `mime types pick the kind`() {
        assertEquals(setOf(MediaKind.PHOTO), kindsFor(listOf("image/*")))
        assertEquals(setOf(MediaKind.VIDEO), kindsFor(listOf("video/mp4")))
        assertEquals(both, kindsFor(listOf("image/png,video/*")))
    }

    @Test
    fun `extensions pick the kind`() {
        assertEquals(setOf(MediaKind.PHOTO), kindsFor(listOf(".jpg", ".PNG")))
        assertEquals(setOf(MediaKind.VIDEO), kindsFor(listOf(".mov")))
    }

    @Test
    fun `other files offer nothing`() {
        assertEquals(emptySet<MediaKind>(), kindsFor(listOf("application/pdf", ".docx")))
    }

    @Test
    fun `durations read like a player`() {
        assertEquals("0:07", durationText(7_400))
        assertEquals("12:05", durationText(725_000))
        assertEquals("1:02:09", durationText(3_729_000))
    }
}
