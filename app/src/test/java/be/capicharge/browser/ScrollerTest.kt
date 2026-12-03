package be.capicharge.browser

import android.content.Context
import android.os.Looper
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** A view that keeps a copy of every event it gets, like the WebView the scrollers drive. */
private class RecordingView(context: Context) : View(context) {
    val touches = mutableListOf<MotionEvent>()
    val wheels = mutableListOf<MotionEvent>()

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        touches += MotionEvent.obtain(event)
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        wheels += MotionEvent.obtain(event)
        return true
    }
}

/**
 * The car's scroll and fling input as the page gets it (§8.3, risk R7): a simulated finger drag
 * for normal pages, mouse-wheel steps for Flutter pages. Runs on the JVM, so it runs in CI.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ScrollerTest {
    private lateinit var view: RecordingView

    @Before
    fun setUp() {
        view = RecordingView(ApplicationProvider.getApplicationContext())
        view.layout(0, 0, 800, 600)
    }

    private fun idle(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    @Test
    fun `a car scroll becomes a finger drag from the middle of the page`() {
        val scroller = TouchScroller()
        scroller.scroll(view, 0f, 100f)
        scroller.scroll(view, 0f, 50f)

        val actions = view.touches.map { it.actionMasked }
        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_MOVE), actions)
        assertEquals(400f, view.touches[0].x)
        assertEquals(300f, view.touches[0].y)
        // Positive distanceY moves the content up, so the finger moves up.
        assertEquals(200f, view.touches[1].y)
        assertEquals(150f, view.touches[2].y)
        assertTrue(view.touches.all { it.source == InputDevice.SOURCE_TOUCHSCREEN })
        assertTrue(view.touches.all { it.downTime == view.touches[0].downTime })
    }

    @Test
    fun `the finger lifts when the car stops scrolling`() {
        val scroller = TouchScroller()
        scroller.scroll(view, 0f, 40f)
        idle(50)
        assertEquals(MotionEvent.ACTION_MOVE, view.touches.last().actionMasked)
        idle(200)
        assertEquals(MotionEvent.ACTION_UP, view.touches.last().actionMasked)

        // The next scroll is a new drag.
        scroller.scroll(view, 0f, 40f)
        assertEquals(MotionEvent.ACTION_DOWN, view.touches[view.touches.size - 2].actionMasked)
    }

    @Test
    fun `a fling lifts the finger at once`() {
        val scroller = TouchScroller()
        scroller.scroll(view, 0f, 40f)
        scroller.end()
        assertEquals(MotionEvent.ACTION_UP, view.touches.last().actionMasked)
        val count = view.touches.size
        idle(500)
        assertEquals("no second lift after the idle time", count, view.touches.size)
    }

    @Test
    fun `a long drag starts again in the middle instead of leaving the page`() {
        val scroller = TouchScroller()
        // From y = 300 the third step would put the finger on the page's top edge (y = 0).
        repeat(4) { scroller.scroll(view, 0f, 100f) }
        val actions = view.touches.map { it.actionMasked }
        assertEquals(
            listOf(
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_MOVE,
                MotionEvent.ACTION_UP, MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_MOVE,
            ),
            actions,
        )
        assertTrue(view.touches.all { it.y in 1f..599f })
        assertEquals(100f, view.touches.last().y)
    }

    @Test
    fun `a wheel scroll turns the wheel over the middle of the page`() {
        WheelScroller().scroll(view, 0f, 120f)

        val event = view.wheels.single()
        assertEquals(MotionEvent.ACTION_SCROLL, event.actionMasked)
        assertEquals(InputDevice.SOURCE_MOUSE, event.source)
        assertEquals(400f, event.x)
        assertEquals(300f, event.y)
        // Scrolling down (content up) is a negative wheel turn, in units of the scroll factor.
        val factor = ViewConfiguration.get(view.context).scaledVerticalScrollFactor
        assertEquals(-120f / factor, event.getAxisValue(MotionEvent.AXIS_VSCROLL), 0.001f)
    }

    @Test
    fun `a wheel fling is a few slowing steps, and a tap stops it`() {
        val activity = org.robolectric.Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val attached = RecordingView(activity)
        activity.setContentView(attached)
        attached.layout(0, 0, 800, 600)
        val wheel = WheelScroller()

        wheel.fling(attached, 0f, -2000f) // the car's velocity: negative = content up
        idle(16 * 5)
        val steps = attached.wheels.map { -it.getAxisValue(MotionEvent.AXIS_VSCROLL) }
        assertTrue("fling has started", steps.size >= 4)
        assertTrue("scrolls down", steps.all { it > 0 })
        assertTrue("slows down", steps.zipWithNext().all { (a, b) -> b < a })

        wheel.stopFling()
        val count = attached.wheels.size
        idle(1000)
        assertEquals(count, attached.wheels.size)
    }

    @Test
    fun `a wheel fling ends by itself`() {
        val activity = org.robolectric.Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val attached = RecordingView(activity)
        activity.setContentView(attached)
        WheelScroller().fling(attached, 0f, -2000f)
        idle(5000)
        assertEquals(24, attached.wheels.size)
    }
}
