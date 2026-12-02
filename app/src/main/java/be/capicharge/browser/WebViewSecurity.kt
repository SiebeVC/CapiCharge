package be.capicharge.browser

import android.annotation.SuppressLint
import android.webkit.WebSettings

/**
 * WebView settings for every tab (§8.7, P2.7). JavaScript is on because the web needs it; every
 * way for a page to reach the phone's files or app code is off. No `addJavascriptInterface` is
 * ever added.
 */
@SuppressLint("SetJavaScriptEnabled")
fun WebSettings.applyCapiDefaults() {
    javaScriptEnabled = true
    domStorageEnabled = true

    allowFileAccess = false
    allowContentAccess = false
    @Suppress("DEPRECATION")
    allowFileAccessFromFileURLs = false
    @Suppress("DEPRECATION")
    allowUniversalAccessFromFileURLs = false
    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    safeBrowsingEnabled = true
    setGeolocationEnabled(false)
    javaScriptCanOpenWindowsAutomatically = false
    setSupportMultipleWindows(false)

    // Pinch zoom comes from the car (onScale -> zoomBy). No wide viewport: that also turns off
    // double-tap zoom, which quick taps on the car screen kept triggering.
    setSupportZoom(true)
    builtInZoomControls = true
    displayZoomControls = false
    useWideViewPort = false
    loadWithOverviewMode = false
}
