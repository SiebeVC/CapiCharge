package be.capicharge.browser

import android.app.Presentation
import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import android.view.Surface
import androidx.compose.foundation.ScrollState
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
import be.capicharge.media.PhoneMediaLibrary
import be.capicharge.session.PinnedSite
import be.capicharge.ui.theme.CapiTheme
import kotlinx.coroutines.flow.Flow

private const val TAG = "CapiBrowser"

/** Scroll events further apart than this belong to separate gestures. */
private const val NEW_GESTURE_MS = 300L

/** Less than this at the right edge is Android Auto's normal margin, not a card covering us. */
private const val COVER_MIN_PX = 64

/**
 * Draws the browser on the car's surface (§8.1, P2.1): surface → private VirtualDisplay →
 * Presentation → ComposeView. Knows nothing about Android Auto; `car.SurfaceBridge` feeds it.
 */
class BrowserHost(
    private val context: Context,
    val tabs: TabController,
    private val pins: Flow<List<PinnedSite>>,
) {

    private var dark by mutableStateOf(true)

    /** The optional driving lock (X.11) covers everything; [lockSoundPlays] tells the lock screen what it says. */
    var drivingLocked by mutableStateOf(false)
        private set
    private var lockSoundPlays by mutableStateOf(true)
    private var lockUnlockAfter by mutableStateOf(15)

    /** The phone's photos and videos (X.12): the grid and viewer, and Home's Photos button (a setting). */
    val media = PhoneMediaState()
    private val library = PhoneMediaLibrary(context)
    var mediaButton by mutableStateOf(false)

    init {
        tabs.onPickFile = { request ->
            // Without a car screen nobody can choose.
            if (presentation == null) false else true.also { media.openPick(request) }
        }
    }

    /**
     * Pixels at the right of the surface that Android Auto covers with its own cards (split
     * screen on wide displays, e.g. the media card). The UI stays out of them.
     */
    /** Pixels covered by an Android Auto card at the left and right edge (split screen). */
    private var coveredLeft by mutableStateOf(0)
    private var coveredRight by mutableStateOf(0)
    private var visibleLeft = 0
    private var visibleRight: Int? = null
    private val scroller = TouchScroller()
    private val wheel = WheelScroller()

    /** When the last car scroll event came, to tell a new gesture from the next step of one. */
    private var lastScrollAt = 0L

    /** Scroll position of the tab overview's grid; car drags move it (P5.3). */
    private val overviewScroll = ScrollState(0)

    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var composeView: ComposeView? = null
    private var owner: HostOwner? = null
    private var size: Triple<Int, Int, Int>? = null

    val isAttached: Boolean get() = presentation != null

    /** Set by the car screen before the surface arrives. */
    var actions: BrowserActions? = null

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
        updateCovered()

        val vd = context.getSystemService(DisplayManager::class.java).createVirtualDisplay(
            "CapiCharge", width, height, dpi, surface, DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY,
        )
        val pres = Presentation(context, vd.display)
        val hostOwner = HostOwner().also { it.start() }
        tabs.attach(pres.context)

        val view = ComposeView(pres.context).apply {
            setViewTreeLifecycleOwner(hostOwner)
            setViewTreeSavedStateRegistryOwner(hostOwner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                CapiTheme(dark = dark) {
                    BrowserContent(
                        tabs, pins, actions ?: error("actions not set"), overviewScroll, coveredLeft, coveredRight,
                        drivingLocked, lockSoundPlays, lockUnlockAfter, media, library, mediaButton,
                    )
                }
            }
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
        media.close()
        presentation?.dismiss()
        composeView?.disposeComposition()
        tabs.detach()
        owner?.stop()
        virtualDisplay?.release()
        presentation = null
        composeView = null
        owner = null
        virtualDisplay = null
        size = null
        Log.i(TAG, "detached")
    }

    /** The part of the surface the user can see (§8.1); the rest is under Android Auto's own UI. */
    fun setVisibleArea(left: Int, right: Int) {
        visibleLeft = left
        visibleRight = right
        updateCovered()
    }

    private fun updateCovered() {
        val width = size?.first ?: return
        val right = visibleRight ?: return
        // A few pixels of margin are normal; only a card counts as covered. The card sits on the
        // right when we're the main app, and we're the card on the right when another app is.
        coveredLeft = visibleLeft.takeIf { it > COVER_MIN_PX } ?: 0
        coveredRight = (width - right).takeIf { it > COVER_MIN_PX } ?: 0
    }

    fun setDrivingLock(locked: Boolean, soundPlays: Boolean, unlockAfterSeconds: Int) {
        drivingLocked = locked
        lockSoundPlays = soundPlays
        lockUnlockAfter = unlockAfterSeconds
        if (locked) wheel.stopFling()
    }

    fun setDarkMode(isDark: Boolean) {
        dark = isDark
    }

    /** Car touch input, already in surface pixels (= virtual display pixels) (§8.3, P2.3). */
    fun onInput(input: BrowserInput) {
        // Locked while driving (X.11): taps reach the lock screen, which swallows them; nothing scrolls.
        if (drivingLocked && input !is BrowserInput.Tap) return
        if (input is BrowserInput.Tap) {
            wheel.stopFling()
            return tap(input.x, input.y)
        }
        if (media.isOpen) {
            if (input is BrowserInput.Scroll && media.viewing == null) media.grid.dispatchRawDelta(input.distanceY)
            return
        }
        if (tabs.showingOverview) {
            if (input is BrowserInput.Scroll) overviewScroll.dispatchRawDelta(input.distanceY)
            return
        }
        val tab = tabs.active ?: return
        if (tab.showingHome) return
        val view = tab.webView
        when (input) {
            is BrowserInput.Scroll -> if (view != null) {
                val now = SystemClock.uptimeMillis()
                // A new gesture: check again whether the page needs the wheel (Flutter apps load late).
                if (now - lastScrollAt > NEW_GESTURE_MS) tab.refreshScrollMode()
                lastScrollAt = now
                if (tab.scrollsByWheel) {
                    wheel.scroll(view, input.distanceX, input.distanceY)
                } else {
                    scroller.scroll(view, input.distanceX, input.distanceY)
                }
            }
            is BrowserInput.Fling -> if (view != null && tab.scrollsByWheel) {
                wheel.fling(view, input.velocityX, input.velocityY)
            } else {
                scroller.end()
            }
            is BrowserInput.Scale -> if (!isDoubleTap(input) && input.factor in 0.02f..50f) tab.webView?.zoomBy(input.factor)
            is BrowserInput.Tap -> Unit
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
