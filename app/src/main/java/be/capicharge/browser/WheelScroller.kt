package be.capicharge.browser

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration

/** A fling is played out as this many wheel steps, one per frame. */
private const val FLING_STEPS = 24
private const val FRAME_MS = 16L

/** Each step of a fling moves this fraction of the step before it. */
private const val FLING_DECAY = 0.88f

/**
 * Scrolls with mouse-wheel events instead of a finger drag (§8.3), for pages that draw and scroll
 * everything themselves and ignore simulated touch drags: Flutter web apps such as Telenet TV.
 * The wheel is turned over the middle of the page, so the list there scrolls. The car's fling
 * becomes a few slowing wheel steps, as Chromium gives wheels no momentum of its own.
 */
class WheelScroller {
    private val main = Handler(Looper.getMainLooper())
    private var fling: Runnable? = null

    /** [dx]/[dy] are scroll distances in pixels: positive [dy] moves the content up. */
    fun scroll(view: View, dx: Float, dy: Float) {
        stopFling()
        send(view, dx, dy)
    }

    /** [velocityX]/[velocityY] as the car reports them: the opposite sign of the scroll distance. */
    fun fling(view: View, velocityX: Float, velocityY: Float) {
        stopFling()
        var stepX = -velocityX * FRAME_MS / 1000f
        var stepY = -velocityY * FRAME_MS / 1000f
        var left = FLING_STEPS
        val step = object : Runnable {
            override fun run() {
                if (left-- <= 0 || !view.isAttachedToWindow) return
                send(view, stepX, stepY)
                stepX *= FLING_DECAY
                stepY *= FLING_DECAY
                main.postDelayed(this, FRAME_MS)
            }
        }
        fling = step
        main.post(step)
    }

    fun stopFling() {
        fling?.let(main::removeCallbacks)
        fling = null
    }

    private fun send(view: View, dx: Float, dy: Float) {
        // Chromium moves the page by the view's scroll factor for each wheel unit.
        val config = ViewConfiguration.get(view.context)
        val properties = arrayOf(MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_MOUSE })
        val coords = arrayOf(
            MotionEvent.PointerCoords().apply {
                x = view.width / 2f
                y = view.height / 2f
                setAxisValue(MotionEvent.AXIS_VSCROLL, -dy / config.scaledVerticalScrollFactor)
                setAxisValue(MotionEvent.AXIS_HSCROLL, dx / config.scaledHorizontalScrollFactor)
            },
        )
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(
            now, now, MotionEvent.ACTION_SCROLL, 1, properties, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0,
        )
        view.dispatchGenericMotionEvent(event)
        event.recycle()
    }
}
