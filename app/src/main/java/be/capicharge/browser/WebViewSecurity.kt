package be.capicharge.browser

import android.annotation.SuppressLint
import android.webkit.WebSettings

/**
 * WebView settings for every tab (§8.7, P2.7). JavaScript is on because the web needs it; every
 * way for a page to reach the phone's files or app code is off. No `addJavascriptInterface` is
 * ever added.
 */
@SuppressLint("SetJavaScriptEnabled")
fun WebSettings.applyCapiDefaults(desktopSite: Boolean = false) {
    userAgentString = capiUserAgent(userAgentString, desktopSite)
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
    // New windows open as tabs, but only after a tap (P5.9): pages can't pop windows up on their own.
    javaScriptCanOpenWindowsAutomatically = false
    setSupportMultipleWindows(true)

    // Pinch zoom comes from the car (onScale -> zoomBy). No wide viewport: that also turns off
    // double-tap zoom, which quick taps on the car screen kept triggering.
    setSupportZoom(true)
    builtInZoomControls = true
    displayZoomControls = false
    useWideViewPort = false
    loadWithOverviewMode = false
}

/**
 * The WebView's user agent without the WebView markers (`; wv` and `Version/4.0`), so sites treat
 * CapiCharge as Chrome; Google sign-in refuses embedded WebViews.
 */
fun chromeUserAgent(webViewUserAgent: String): String =
    webViewUserAgent
        .replace("; wv)", ")")
        .replace(Regex("""Version/[\d.]+ """), "")

/**
 * Desktop Chrome on Linux (X.1): the device part becomes `X11; Linux x86_64` and `Mobile` goes, so
 * sites serve their desktop version. Netflix, for one, won't play in mobile browsers. Linux, not
 * Windows, because Android is Linux and Widevine works there; the Chrome version stays real.
 */
fun desktopUserAgent(chromeUserAgent: String): String =
    chromeUserAgent
        .replaceFirst(Regex("""\([^)]*\)"""), "(X11; Linux x86_64)")
        .replace(" Mobile Safari/", " Safari/")

/** The user agent CapiCharge sends: Chrome on Android, or desktop Chrome with [desktopSite] on. */
fun capiUserAgent(webViewUserAgent: String, desktopSite: Boolean): String =
    chromeUserAgent(webViewUserAgent).let { if (desktopSite) desktopUserAgent(it) else it }

/**
 * Runs at the start of every page and frame. Chrome has a `window.chrome` object and WebView
 * doesn't; sites such as VRT MAX check for it and otherwise take the browser for Safari. VRT MAX
 * then picked its FairPlay HLS stream, which can't play here ("Error 200", Shaka 4040), instead of
 * the Widevine DASH stream.
 */
const val CHROME_OBJECT_SCRIPT = "if (!window.chrome) { window.chrome = {}; }"

/**
 * True on Flutter web apps (e.g. Telenet TV after signing in). They handle input themselves and
 * don't scroll from simulated touch drags, only from wheel events (§8.3).
 */
const val FLUTTER_PAGE_SCRIPT = "!!document.querySelector('flutter-view, flt-glass-pane')"

/** Pauses every video and audio element, including ones inside web components' shadow roots. */
const val PAUSE_MEDIA_SCRIPT = """
(function pause(root) {
  root.querySelectorAll('video, audio').forEach(function (m) { m.pause(); });
  root.querySelectorAll('*').forEach(function (e) { if (e.shadowRoot) pause(e.shadowRoot); });
})(document);
"""
