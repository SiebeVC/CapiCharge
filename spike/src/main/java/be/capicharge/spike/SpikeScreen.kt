package be.capicharge.spike

import android.annotation.SuppressLint
import android.app.Presentation
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate

private const val TAG = "CapiSpike"
private const val START_URL = "https://en.wikipedia.org/wiki/Capybara"

/**
 * Tests the core idea of ADR-1: take the navigation surface, put a VirtualDisplay on it,
 * show a Presentation with a WebView, and forward the car's touch input to it.
 *
 * Every step logs under the tag "CapiSpike" so the result can be checked with
 * `adb logcat -s CapiSpike`.
 */
class SpikeScreen(carContext: CarContext) : Screen(carContext), SurfaceCallback {

    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var webView: WebView? = null

    init {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
        Log.i(TAG, "Car API level ${carContext.carAppApiLevel}")
    }

    override fun onGetTemplate(): Template {
        val actions = ActionStrip.Builder()
            .addAction(
                Action.Builder().setTitle("Reload").setOnClickListener { webView?.reload() }.build()
            )
            .addAction(
                Action.Builder().setTitle("Back").setOnClickListener {
                    webView?.let { if (it.canGoBack()) it.goBack() }
                }.build()
            )
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(actions)
            .setMapActionStrip(ActionStrip.Builder().addAction(Action.PAN).build())
            .setPanModeListener { inPanMode -> Log.i(TAG, "P0.3 pan mode: $inPanMode") }
            .build()
    }

    // --- P0.1 + P0.2: surface -> VirtualDisplay -> Presentation -> WebView ---

    @SuppressLint("SetJavaScriptEnabled")
    override fun onSurfaceAvailable(container: SurfaceContainer) {
        val surface = container.surface
        Log.i(TAG, "P0.1 surface available: ${container.width}x${container.height} @ ${container.dpi} dpi, surface=$surface")
        if (surface == null) return
        release()

        val displayManager = carContext.getSystemService(DisplayManager::class.java)
        val display = displayManager.createVirtualDisplay(
            "CapiChargeSpike",
            container.width,
            container.height,
            container.dpi,
            surface,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY,
        )
        virtualDisplay = display
        Log.i(TAG, "P0.2 virtual display created: ${display.display.displayId}")

        val pres = Presentation(carContext, display.display)
        val web = WebView(pres.context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.setSupportZoom(true)
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    Log.i(TAG, "P0.2 page finished: $url")
                }
            }
            loadUrl(START_URL)
        }
        pres.setContentView(web)
        pres.show()
        presentation = pres
        webView = web
        Log.i(TAG, "P0.2 presentation shown")
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        Log.i(TAG, "visible area: $visibleArea")
    }

    override fun onStableAreaChanged(stableArea: Rect) {
        Log.i(TAG, "stable area: $stableArea")
    }

    override fun onSurfaceDestroyed(container: SurfaceContainer) {
        Log.i(TAG, "surface destroyed")
        release()
    }

    // --- P0.3: input ---

    override fun onClick(x: Float, y: Float) {
        Log.i(TAG, "P0.3 click at ($x, $y)")
        val root = presentation?.window?.decorView ?: return
        val downTime = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).forEach { action ->
            val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            root.dispatchTouchEvent(event)
            event.recycle()
        }
    }

    override fun onScroll(distanceX: Float, distanceY: Float) {
        Log.i(TAG, "P0.3 scroll ($distanceX, $distanceY)")
        webView?.scrollBy(distanceX.toInt(), distanceY.toInt())
    }

    override fun onFling(velocityX: Float, velocityY: Float) {
        Log.i(TAG, "P0.3 fling ($velocityX, $velocityY)")
        webView?.flingScroll(-velocityX.toInt(), -velocityY.toInt())
    }

    override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) {
        Log.i(TAG, "P0.3 scale $scaleFactor at ($focusX, $focusY)")
        if (scaleFactor in 0.02f..99f) webView?.zoomBy(scaleFactor)
    }

    private fun release() {
        webView?.destroy()
        webView = null
        presentation?.dismiss()
        presentation = null
        virtualDisplay?.release()
        virtualDisplay = null
    }
}
