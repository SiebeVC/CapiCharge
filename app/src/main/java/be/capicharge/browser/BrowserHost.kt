package be.capicharge.browser

import android.app.Presentation
import android.content.Context
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import android.view.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import be.capicharge.ui.theme.CapiTheme

private const val TAG = "CapiBrowser"

/**
 * Draws the browser on the car's surface (§8.1, P2.1): surface → private VirtualDisplay →
 * Presentation → ComposeView. Knows nothing about Android Auto; `car.SurfaceBridge` feeds it.
 */
class BrowserHost(private val context: Context, val tab: BrowserTab) {

    /** Surface pixels covered by host chrome (action strips); content stays inside (P2.4). */
    private var stable by mutableStateOf<Rect?>(null)
    private var dark by mutableStateOf(true)

    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var composeView: ComposeView? = null
    private var owner: HostOwner? = null
    private var size: Triple<Int, Int, Int>? = null

    val isAttached: Boolean get() = presentation != null

    /** Home button in the nav rail; the car screen knows where home is. */
    var onHome: () -> Unit = {}

    fun attach(surface: Surface, width: Int, height: Int, dpi: Int) {
        val newSize = Triple(width, height, dpi)
        val display = virtualDisplay
        if (display != null && newSize == size) {
            // Same size: just move the display to the new surface, the page keeps running.
            display.surface = surface
            Log.i(TAG, "surface swapped ${width}x$height")
            return
        }
        // A Presentation dismisses itself when its display's metrics change, so rebuild.
        detach()
        size = newSize

        val vd = context.getSystemService(DisplayManager::class.java).createVirtualDisplay(
            "CapiCharge", width, height, dpi, surface, DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY,
        )
        val pres = Presentation(context, vd.display)
        val hostOwner = HostOwner().also { it.start() }
        tab.attach(pres.context)

        val view = ComposeView(pres.context).apply {
            setViewTreeLifecycleOwner(hostOwner)
            setViewTreeSavedStateRegistryOwner(hostOwner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent { CapiTheme(dark = dark) { BrowserContent(tab, stable, onHome = { onHome() }) } }
        }
        pres.setContentView(view)
        pres.show()

        virtualDisplay = vd
        presentation = pres
        composeView = view
        owner = hostOwner
        Log.i(TAG, "attached ${width}x$height @ $dpi dpi")
    }

    fun detach() {
        if (presentation == null && virtualDisplay == null) return
        presentation?.dismiss()
        composeView?.disposeComposition()
        tab.detach()
        owner?.stop()
        virtualDisplay?.release()
        presentation = null
        composeView = null
        owner = null
        virtualDisplay = null
        size = null
        Log.i(TAG, "detached")
    }

    fun setStableArea(area: Rect) {
        stable = Rect(area)
    }

    fun setDarkMode(isDark: Boolean) {
        dark = isDark
    }

    /** Car touch input, already in surface pixels (= virtual display pixels) (§8.3, P2.3). */
    fun onInput(input: BrowserInput) {
        when (input) {
            is BrowserInput.Tap -> tap(input.x, input.y)
            is BrowserInput.Scroll -> tab.webView?.scrollBy(input.distanceX.toInt(), input.distanceY.toInt())
            is BrowserInput.Fling -> tab.webView?.flingScroll(-input.velocityX.toInt(), -input.velocityY.toInt())
            is BrowserInput.Scale -> if (!isDoubleTap(input) && input.factor in 0.02f..50f) tab.webView?.zoomBy(input.factor)
        }
    }

    /**
     * Android Auto turns a double tap into a single scale event of exactly 2.0 (map-style zoom in),
     * which the user doesn't want on web pages. Pinches arrive as small steps around 1.0.
     */
    private fun isDoubleTap(input: BrowserInput.Scale) = input.factor == 2f

    /** A tap goes through the whole Compose tree, so it hits buttons as well as the page. */
    private fun tap(x: Float, y: Float) {
        val root = presentation?.window?.decorView ?: return
        val downTime = SystemClock.uptimeMillis()
        for (action in intArrayOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            root.dispatchTouchEvent(event)
            event.recycle()
        }
    }
}

/** Lifecycle and saved-state owner for a ComposeView that lives outside an Activity. */
private class HostOwner : SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry get() = savedState.savedStateRegistry

    fun start() {
        savedState.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun stop() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}
