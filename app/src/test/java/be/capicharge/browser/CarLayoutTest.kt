package be.capicharge.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CarLayoutTest {

    @Test
    fun wideCarScreenAt200DpiGetsRegularLayoutScaledToFit() {
        // 1920 x 720, 10.25 inch: Android Auto gives a 1790 x 690 surface at 200 dpi (density 1.25).
        val layout = CarLayout.choose(heightPx = 690, density = 1.25f, covered = false)
        assertSame(CarDimens.Regular, layout.dimens)
        assertEquals(690 / 720f, layout.density, 0.001f)
    }

    @Test
    fun designSizedScreenIsDrawnAsDesigned() {
        val layout = CarLayout.choose(heightPx = 720, density = 1f, covered = false)
        assertSame(CarDimens.Regular, layout.dimens)
        assertEquals(1f, layout.density, 0.001f)
    }

    @Test
    fun tallerScreenKeepsCarDensity() {
        val layout = CarLayout.choose(heightPx = 1080, density = 1f, covered = false)
        assertSame(CarDimens.Regular, layout.dimens)
        assertEquals(1f, layout.density, 0.001f)
    }

    @Test
    fun splitScreenGetsCompactLayoutAtCarDensity() {
        val layout = CarLayout.choose(heightPx = 690, density = 1.25f, covered = true)
        assertSame(CarDimens.Compact, layout.dimens)
        assertEquals(1.25f, layout.density, 0.001f)
    }

    @Test
    fun smallScreenGetsCompactLayout() {
        // 800 x 400 DHU at 160 dpi: the design would shrink to 56 %.
        val layout = CarLayout.choose(heightPx = 400, density = 1f, covered = false)
        assertSame(CarDimens.Compact, layout.dimens)
        assertEquals(1f, layout.density, 0.001f)
    }
}
