package be.capicharge.browser

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.util.Log

/** A drag ends this long after the last scroll event from the car. */
private const val GESTURE_IDLE_MS = 120L

/**
 * Turns the car's scroll events into a simulated finger drag on the WebView (§8.3).
 * `WebView.scrollBy` only moves the document, so pages that scroll an inner element (VRT MAX,
 * VTM GO and most web apps) didn't scroll. A real drag lets Chromium scroll whatever is under the
 * finger and fling with the drag's own speed.
 */
class TouchScroller {
    private val main = Handler(Looper.getMainLooper())
    private var target: View? = null
    private var downTime = 0L
    private var x = 0f
    private var y = 0f
    private val endGesture = Runnable { end() }

    /** [dx]/[dy] are scroll distances: positive [dy] moves the content up, so the finger moves up. */
    fun scroll(view: View, dx: Float, dy: Float) {
        if (target !== view) begin(view)
        var nextX = x - dx
        var nextY = y - dy
        if (!inside(view, nextX, nextY)) {
            // The virtual finger would leave the page: lift it and start again in the middle.
            end()
            begin(view)
            nextX = x - dx
            nextY = y - dy
        }
        x = nextX
        y = nextY
        send(view, MotionEvent.ACTION_MOVE)
        main.removeCallbacks(endGesture)
        main.postDelayed(endGesture, GESTURE_IDLE_MS)
    }

    /** Lift the finger now; Chromium flings if the last moves were fast. */
    fun end() {
        main.removeCallbacks(endGesture)
        val view = target ?: return
        send(view, MotionEvent.ACTION_UP)
        target = null
    }

    private fun begin(view: View) {
        target = view
        downTime = SystemClock.uptimeMillis()
        x = view.width / 2f
        y = view.height / 2f
        send(view, MotionEvent.ACTION_DOWN)
    }

    private fun inside(view: View, px: Float, py: Float) =
        px >= 1f && py >= 1f && px <= view.width - 1f && py <= view.height - 1f

    private fun send(view: View, action: Int) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        val handled = view.dispatchTouchEvent(event)
        if (action != MotionEvent.ACTION_MOVE) Log.d("CapiBrowser", "drag ${MotionEvent.actionToString(action)} at ($x, $y) handled=$handled")
        event.recycle()
    }
}
