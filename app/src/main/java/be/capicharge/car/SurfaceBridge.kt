package be.capicharge.car

import android.graphics.Rect
import android.util.Log
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import be.capicharge.browser.BrowserHost
import be.capicharge.browser.BrowserInput

private const val TAG = "CapiBrowser"

/** Translates the car's surface callbacks into [BrowserHost] calls (§8.1, §8.3). */
class SurfaceBridge(
    private val host: BrowserHost,
    private val onSurfaceReady: () -> Unit,
) : SurfaceCallback {

    override fun onSurfaceAvailable(container: SurfaceContainer) {
        val surface = container.surface ?: return
        Log.i(TAG, "surface ${container.width}x${container.height} @ ${container.dpi} dpi")
        host.attach(surface, container.width, container.height, container.dpi)
        onSurfaceReady()
    }

    override fun onSurfaceDestroyed(container: SurfaceContainer) = host.detach()

    override fun onStableAreaChanged(stableArea: Rect) {
        // Layout keeps the top-right corner free for the host's one button; logged for tuning.
        Log.i(TAG, "stable area $stableArea")
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        Log.i(TAG, "visible area $visibleArea")
        host.setVisibleArea(visibleArea.left, visibleArea.right)
    }

    override fun onClick(x: Float, y: Float) = host.onInput(BrowserInput.Tap(x, y))

    override fun onScroll(distanceX: Float, distanceY: Float) {
        Log.d(TAG, "scroll $distanceX, $distanceY")
        host.onInput(BrowserInput.Scroll(distanceX, distanceY))
    }

    override fun onFling(velocityX: Float, velocityY: Float) {
        Log.d(TAG, "fling $velocityX, $velocityY")
        host.onInput(BrowserInput.Fling(velocityX, velocityY))
    }

    override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) {
        Log.i(TAG, "scale $scaleFactor at ($focusX, $focusY)")
        host.onInput(BrowserInput.Scale(focusX, focusY, scaleFactor))
    }
}
