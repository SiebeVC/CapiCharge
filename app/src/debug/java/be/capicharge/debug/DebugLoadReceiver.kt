package be.capicharge.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import be.capicharge.appGraph
import be.capicharge.browser.BrowserInput

/**
 * Debug builds only: drive the car browser from adb, for testing without touching the head unit.
 *
 * Open a URL (e.g. the renderer-crash test of P2.6):
 *
 *     adb shell am broadcast -n be.capicharge.debug/be.capicharge.debug.DebugLoadReceiver --es url chrome://crash
 *
 * Send text as if typed on the car keyboard or the phone:
 *
 *     adb shell am broadcast -n be.capicharge.debug/be.capicharge.debug.DebugLoadReceiver --es send 'example.com'
 *
 * Run JavaScript in the page; the result is logged under `CapiDebug`:
 *
 *     adb shell am broadcast -n be.capicharge.debug/be.capicharge.debug.DebugLoadReceiver --es js 'document.title'
 *
 * Pretend the car drives at a speed in km/h, for the optional driving lock (X.11; needs the lock
 * turned on and the car screen open). 50 locks; 0 unlocks after 15 seconds:
 *
 *     adb shell am broadcast -n be.capicharge.debug/be.capicharge.debug.DebugLoadReceiver --ef speed 50
 *
 * Zoom the page as if pinched on the car screen:
 *
 *     adb shell am broadcast -n be.capicharge.debug/be.capicharge.debug.DebugLoadReceiver --ef zoom 5
 *
 * Replay a car scroll gesture: total distance in px, split into steps 16 ms apart, the way
 * Android Auto delivers a drag (`--ei` values; positive dy scrolls the content up):
 *
 *     adb shell am broadcast -n be.capicharge.debug/be.capicharge.debug.DebugLoadReceiver --ei dy 300 --ei steps 60
 */
class DebugLoadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val graph = context.appGraph
        intent.getStringExtra("url")?.let { graph.tabs.active?.load(it) }
        // Same path as pressing Search on the car keyboard or Send on the phone (--es send 'text').
        intent.getStringExtra("send")?.let { graph.textInput.send(it) }
        // Run JavaScript in the page and log the result under "CapiDebug" (--es js '...', or --es js64 <base64> to avoid shell quoting).
        val js = intent.getStringExtra("js")
            ?: intent.getStringExtra("js64")?.let { String(Base64.decode(it, Base64.DEFAULT)) }
        js?.let { js ->
            graph.tabs.active?.webView?.evaluateJavascript(js) { Log.i("CapiDebug", it) }
        }

        // A speed as if from the car (--ef speed 50), for the driving lock (X.11).
        if (intent.hasExtra("speed")) {
            graph.driving.testSpeed?.invoke(intent.getFloatExtra("speed", 0f)) ?: Log.i("CapiDebug", "driving lock is off")
            return
        }

        // Zoom the page like a pinch from the car (--ef zoom 5 zooms in 5x; capped by the page's maximum-scale).
        val zoom = intent.getFloatExtra("zoom", 0f)
        if (zoom > 0f) {
            graph.tabs.active?.webView?.zoomBy(zoom)
            return
        }

        // A mouse wheel turn on the page centre (--ei wheel <clicks>, positive scrolls down).
        val wheel = intent.getIntExtra("wheel", 0)
        if (wheel != 0) {
            graph.tabs.active?.webView?.let { view ->
                val props = arrayOf(android.view.MotionEvent.PointerProperties().apply { id = 0; toolType = android.view.MotionEvent.TOOL_TYPE_MOUSE })
                val coords = arrayOf(android.view.MotionEvent.PointerCoords().apply {
                    x = view.width / 2f; y = view.height / 2f
                    setAxisValue(android.view.MotionEvent.AXIS_VSCROLL, -wheel.toFloat())
                })
                val now = android.os.SystemClock.uptimeMillis()
                val event = android.view.MotionEvent.obtain(now, now, android.view.MotionEvent.ACTION_SCROLL, 1, props, coords, 0, 0, 1f, 1f, 0, 0, android.view.InputDevice.SOURCE_MOUSE, 0)
                Log.i("CapiDebug", "wheel handled=" + view.dispatchGenericMotionEvent(event))
                event.recycle()
            }
            return
        }

        val dy = intent.getIntExtra("dy", 0)
        val dx = intent.getIntExtra("dx", 0)
        if (dx == 0 && dy == 0) return
        val input = graph.carInput ?: return
        val steps = intent.getIntExtra("steps", 30).coerceAtLeast(1)
        val interval = intent.getIntExtra("interval", 16).toLong()
        val main = Handler(Looper.getMainLooper())
        repeat(steps) { i ->
            main.postDelayed({ input(BrowserInput.Scroll(dx / steps.toFloat(), dy / steps.toFloat())) }, i * interval)
        }
        if (intent.getBooleanExtra("fling", false)) {
            main.postDelayed({ input(BrowserInput.Fling(-dx * 4f, -dy * 4f)) }, steps * interval)
        }
    }
}
