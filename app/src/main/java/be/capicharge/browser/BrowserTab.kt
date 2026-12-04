package be.capicharge.browser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Message
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import be.capicharge.media.kindsFor
import android.webkit.ValueCallback
import android.net.Uri
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.webkit.JavaScriptReplyProxy
import be.capicharge.adblock.ADBLOCK_LISTENER
import be.capicharge.adblock.ADBLOCK_TAG
import be.capicharge.adblock.AdBlocker
import be.capicharge.adblock.COSMETIC_SCRIPT
import be.capicharge.adblock.Domains
import be.capicharge.adblock.RequestTypes
import java.io.ByteArrayInputStream
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject

private const val CRASH_LOOP_MS = 10_000L

/** Tab previews in the tab overview are drawn at this fraction of the page's size (P5.3). */
private const val PREVIEW_SCALE = 0.4f

/** Pages that grow after loading (lazy content) get a second try at the restored scroll position. */
private const val SCROLL_RETRY_MS = 600L

/** Each `zoomOut()` step is 0.8×, so 20 steps take even a 50× zoom back to the page's minimum. */
private const val MAX_ZOOM_OUT_STEPS = 20

/** Text fields on the page, reported by [FIELD_SCRIPT] (P4.3). */
interface FieldListener {
    fun onFieldFocused(field: TextTarget.WebField)
    fun onFieldTapped(field: TextTarget.WebField)
    fun onFieldBlurred()
}

/** Why the page couldn't be shown (P2.6). */
data class PageError(val url: String, val description: String)

/**
 * One tab. It outlives the car surface: the [WebView] only exists while a surface is attached and
 * the tab is one of the few kept alive (P5.2); its back/forward history is kept in a [Bundle] in
 * between. `TabController` stores the URL, title and scroll position in Room (P5.4).
 *
 * A tab starts on the Home screen (P3.5), which sits in front of the page: Back on the first page
 * returns to Home, Forward from Home returns to the page.
 */
class BrowserTab(
    val id: Long,
    startUrl: String? = null,
    startTitle: String = "",
    startScrollY: Int = 0,
    home: Boolean = startUrl.isNullOrEmpty(),
) {

    var url by mutableStateOf(startUrl.orEmpty()); private set
    var showingHome by mutableStateOf(home); private set
    var title by mutableStateOf(startTitle); private set
    var progress by mutableStateOf(0); private set
    var canGoBack by mutableStateOf(false); private set
    var canGoForward by mutableStateOf(false); private set
    var error by mutableStateOf<PageError?>(null); private set

    /** The live WebView, or null while no surface is attached. Compose shows whatever is here. */
    var webView by mutableStateOf<WebView?>(null); private set

    /** The page's full-screen view (e.g. a video), shown over the whole car screen; null when not. */
    var fullscreenView by mutableStateOf<View?>(null); private set
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    /** The page as last seen, for the tab overview; null until the tab has been shown. */
    var preview by mutableStateOf<ImageBitmap?>(null); private set

    /** The page's icon, for the tab strip and overview. */
    var icon by mutableStateOf<ImageBitmap?>(null); private set

    /** Called with the page URL when the page's icon arrives, to store favicons of pinned sites. */
    var onIcon: (pageUrl: String, icon: Bitmap) -> Unit = { _, _ -> }

    /** A page finished loading: time to save the tab and flush cookies (P5.4, P5.6). */
    var onPageLoaded: () -> Unit = {}

    /**
     * The page opened a new window (a `target=_blank` link or `window.open` after a tap, P5.9).
     * Returns the WebView of a new tab, or null to refuse.
     */
    var onNewWindow: () -> WebView? = { null }

    /** The page closed its own window (`window.close()`), e.g. a sign-in popup that finished. */
    var onCloseWindow: () -> Unit = {}

    /** A file input on the page wants a photo or video (X.12): false when nobody can show the picker. */
    var onPickFile: (FilePick) -> Boolean = { false }

    /** Told about focused and tapped text fields on the page. */
    var fieldListener: FieldListener? = null

    /** The frame that last reported a text field; [fillField] writes there. */
    private var fieldFrame: JavaScriptReplyProxy? = null

    private var webCanGoBack = false
    private var webCanGoForward = false

    private var context: Context? = null
    private var savedState: Bundle? = null
    private var foreground = false

    /** Scroll position to go back to once [pendingScrollUrl] has loaded again (P5.5). */
    private var pendingScrollY = startScrollY
    private var pendingScrollUrl = startUrl.orEmpty()

    /** Scroll position of the page, in pixels; the stored one while the page isn't loaded. */
    val scrollY: Int get() = webView?.scrollY?.takeIf { pendingScrollY == 0 } ?: pendingScrollY

    val isAlive: Boolean get() = webView != null

    /**
     * Desktop site (X.1): sites see desktop Chrome. Changing it reloads the page, so the site
     * serves the other version.
     */
    var desktopSite = false
        set(value) {
            if (field == value) return
            field = value
            val view = webView ?: return
            applyUserAgent(view)
            if (url.isNotEmpty() && !showingHome) view.reload()
        }

    /** The WebView's own client hints (mobile, Android), to go back to when desktop site is off. */
    private var mobileMetadata: UserAgentMetadata? = null

    /**
     * User agent and client hints (`navigator.userAgentData`, `Sec-CH-UA-*`) for [desktopSite]:
     * sites check either one to tell phones from computers.
     */
    private fun applyUserAgent(view: WebView) {
        view.settings.userAgentString = capiUserAgent(WebSettings.getDefaultUserAgent(view.context), desktopSite)
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return
        val mobile = mobileMetadata ?: WebSettingsCompat.getUserAgentMetadata(view.settings).also { mobileMetadata = it }
        val metadata = if (!desktopSite) mobile else {
            UserAgentMetadata.Builder(mobile).setMobile(false).setPlatform("Linux").setPlatformVersion("").setModel("").build()
        }
        WebSettingsCompat.setUserAgentMetadata(view.settings, metadata)
    }

    /** Ad and tracker blocking (X.2); null blocks nothing. */
    var adBlocker: AdBlocker? = null

    /**
     * Host of the page in this tab, for ad blocking's third-party and per-site checks. Read on
     * WebView's network thread, so it's set from the main-frame request itself.
     */
    @Volatile private var pageHost = ""

    /** The page only scrolls from mouse-wheel events (a Flutter web app, §8.3). */
    var scrollsByWheel = false; private set

    /** Asks the page again whether it's a Flutter app; the answer applies from the next gesture. */
    fun refreshScrollMode() {
        val view = webView ?: return
        view.evaluateJavascript(FLUTTER_PAGE_SCRIPT) { result -> if (webView === view) scrollsByWheel = result == "true" }
    }
    private val main = Handler(Looper.getMainLooper())
    private var lastCrashAt = Long.MIN_VALUE / 2

    /** Creates the WebView. With [load] false it stays blank, for a new window the opener fills. */
    fun attach(context: Context, load: Boolean = true) {
        this.context = context
        createWebView(restore = true, load = load)
    }

    /** Saves history and destroys the WebView. Call after it's removed from the screen. */
    fun detach() {
        exitFullscreen()
        webView?.let { view ->
            capturePreview()
            if (pendingScrollY == 0) {
                pendingScrollY = view.scrollY
                pendingScrollUrl = url
            }
            savedState = Bundle().also { view.saveState(it) }
            destroyLater(view)
        }
        webView = null
        context = null
    }

    /**
     * The active tab runs; background tabs are paused and their video and audio stopped, since
     * they can't be seen or stopped from the car (P5.2).
     */
    fun setForeground(active: Boolean) {
        if (foreground == active) return
        foreground = active
        val view = webView ?: return
        if (active) {
            if (!showingHome) view.onResume()
        } else {
            capturePreview()
            exitFullscreen()
            view.evaluateJavascript(PAUSE_MEDIA_SCRIPT, null)
            view.onPause()
        }
    }

    /** Draws the visible part of the page into [preview], scaled down. */
    fun capturePreview() {
        val view = webView ?: return
        if (showingHome || view.width <= 0 || view.height <= 0) return
        runCatching {
            val bitmap = Bitmap.createBitmap(
                (view.width * PREVIEW_SCALE).toInt().coerceAtLeast(1),
                (view.height * PREVIEW_SCALE).toInt().coerceAtLeast(1),
                Bitmap.Config.ARGB_8888,
            )
            val canvas = Canvas(bitmap)
            canvas.scale(PREVIEW_SCALE, PREVIEW_SCALE)
            canvas.translate(-view.scrollX.toFloat(), -view.scrollY.toFloat())
            view.draw(canvas)
            // Pages drawn on the GPU (WebGL, Flutter apps) come out as one flat colour: keep the
            // site's tile instead.
            if (!isBlank(bitmap)) preview = bitmap.asImageBitmap()
        }
    }

    fun load(input: String) {
        val target = Urls.normalize(input)
        if (target.isEmpty()) return
        error = null
        pendingScrollY = 0
        url = target
        leaveHome()
        webView?.loadUrl(target)
        refreshButtons()
    }

    /**
     * Home covers the page but keeps it loaded, so Forward returns to the same spot. Video and
     * audio are paused, because the page can no longer be seen or stopped; play resumes by hand.
     */
    fun showHome() {
        exitFullscreen()
        showingHome = true
        webView?.let { view ->
            view.evaluateJavascript(PAUSE_MEDIA_SCRIPT, null)
            view.onPause()
        }
        refreshButtons()
    }

    private fun leaveHome() {
        if (!showingHome) return
        showingHome = false
        if (foreground) webView?.onResume()
    }

    fun back() {
        when {
            fullscreenView != null -> exitFullscreen()
            showingHome -> Unit
            webCanGoBack -> webView?.goBack()
            else -> showHome()
        }
    }

    fun forward() {
        when {
            showingHome && url.isNotEmpty() -> { leaveHome(); refreshButtons() }
            webCanGoForward -> webView?.goForward()
        }
    }

    /** Leaves full screen; the page gets its `fullscreenchange` event. */
    fun exitFullscreen() {
        val callback = fullscreenCallback ?: return
        fullscreenCallback = null
        fullscreenView = null
        callback.onCustomViewHidden()
    }

    /** Writes [text] into the page's last focused text field, then presses Enter (P4.4). */
    fun fillField(text: String) {
        val frame = fieldFrame ?: return
        frame.postMessage(JSONObject().put("type", "fill").put("text", text).toString())
    }

    private fun onFieldMessage(data: String, frame: JavaScriptReplyProxy) {
        // Never log `data`: it can hold what the user typed.
        val msg = runCatching { JSONObject(data) }.getOrNull() ?: return
        fun field() = TextTarget.WebField(msg.optString("label"), msg.optString("value"), msg.optBoolean("password"))
        when (msg.optString("type")) {
            "focus" -> { fieldFrame = frame; fieldListener?.onFieldFocused(field()) }
            "tap" -> { fieldFrame = frame; fieldListener?.onFieldTapped(field()) }
            "blur" -> fieldListener?.onFieldBlurred()
            "filled" -> pressEnter()
        }
    }

    /** A real Enter key, so the page submits its form or runs its own Enter handling. */
    private fun pressEnter() {
        val view = webView ?: return
        view.requestFocus()
        val now = SystemClock.uptimeMillis()
        view.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER, 0))
        view.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER, 0))
    }

    /**
     * Reloads and zooms all the way out: WebView keeps the zoom through a reload, and a page
     * zoomed in by accident (up to its `maximum-scale`, e.g. 5× on play.tv) is hard to pinch back
     * on a car screen.
     */
    fun reload() {
        webView?.let { view -> repeat(MAX_ZOOM_OUT_STEPS) { if (!view.zoomOut()) return@let } }
        if (error != null) retry() else webView?.reload()
    }

    fun retry() {
        val target = error?.url ?: url
        error = null
        webView?.loadUrl(target)
    }

    private fun createWebView(restore: Boolean, load: Boolean = true) {
        val ctx = context ?: return
        val view = WebView(ctx).apply {
            // Compose's AndroidView would give it WRAP_CONTENT, and a wrap-content WebView tells
            // pages its height is 0: CSS `100vh` became 0 px, hiding consent dialogs and
            // collapsing scroll containers (VRT MAX, VTM GO).
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            settings.applyCapiDefaults()
            applyUserAgent(this)
            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                WebViewCompat.addWebMessageListener(this, FIELD_LISTENER, setOf("*")) { _, message, _, _, frame ->
                    message.data?.let { onFieldMessage(it, frame) }
                }
                WebViewCompat.addWebMessageListener(this, ADBLOCK_LISTENER, setOf("*")) { _, _, origin, isMainFrame, frame ->
                    val frameHost = origin.host.orEmpty().lowercase()
                    val page = if (isMainFrame) frameHost else pageHost
                    frame.postMessage(adBlocker?.cosmeticCss(frameHost, page).orEmpty())
                }
            }
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                WebViewCompat.addDocumentStartJavaScript(this, CHROME_OBJECT_SCRIPT, setOf("*"))
                WebViewCompat.addDocumentStartJavaScript(this, DRM_FALLBACK_SCRIPT, setOf("*"))
                WebViewCompat.addDocumentStartJavaScript(this, SPEECH_STUB_SCRIPT, setOf("*"))
                WebViewCompat.addDocumentStartJavaScript(this, FIELD_SCRIPT, setOf("*"))
                WebViewCompat.addDocumentStartJavaScript(this, COSMETIC_SCRIPT, setOf("*"))
            }
            // Consent and login flows hop between domains (e.g. vtmgo.be -> myprivacy.dpgmedia.be).
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = Client()
            webChromeClient = Chrome()
        }
        if (showingHome || !foreground) view.onPause()
        val restored = restore && savedState?.let { view.restoreState(it) } != null
        savedState = null
        if (!restored && load && url.isNotEmpty()) view.loadUrl(url)
        webView = view
        updateNavigation(view)
    }

    /**
     * The renderer died (crash or low memory): throw the WebView away and reload the page once
     * (P2.6). A second crash within [CRASH_LOOP_MS] shows the error page instead of looping.
     */
    private fun recoverFromCrash(dead: WebView) {
        if (webView !== dead) return
        webView = null
        destroyLater(dead)
        val now = SystemClock.elapsedRealtime()
        val looping = now - lastCrashAt < CRASH_LOOP_MS
        lastCrashAt = now
        if (looping) {
            error = PageError(url, "The page crashed")
            createWebView(restore = false, load = false)
        } else {
            createWebView(restore = false)
        }
    }

    /** Destroy after Compose has removed the view from its parent. */
    private fun destroyLater(view: WebView) = main.post {
        (view.parent as? ViewGroup)?.removeView(view)
        view.destroy()
    }

    /** True when a grid of samples across the bitmap all have the same colour. */
    private fun isBlank(bitmap: Bitmap): Boolean {
        val first = bitmap.getPixel(0, 0)
        for (i in 1..7) for (j in 1..7) {
            if (bitmap.getPixel(bitmap.width * i / 8, bitmap.height * j / 8) != first) return false
        }
        return true
    }

    /**
     * Back to where the page was scrolled before it was restored (P5.5); once now and once more
     * after content that loads late has had a moment.
     */
    private fun restoreScroll(view: WebView) {
        val y = pendingScrollY
        if (y <= 0) return
        if (url != pendingScrollUrl) {
            // The user went to another page before the old one came back.
            pendingScrollY = 0
            return
        }
        view.scrollTo(0, y)
        main.postDelayed({
            if (webView === view && pendingScrollY == y) {
                view.scrollTo(0, y)
                pendingScrollY = 0
            }
        }, SCROLL_RETRY_MS)
    }

    private fun updateNavigation(view: WebView) {
        webCanGoBack = view.canGoBack()
        webCanGoForward = view.canGoForward()
        refreshButtons()
    }

    private fun refreshButtons() {
        canGoBack = !showingHome
        canGoForward = if (showingHome) url.isNotEmpty() else webCanGoForward
    }

    private inner class Client : WebViewClient() {
        /** Ad blocking (X.2): runs on WebView's network thread for every request. */
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val blocker = adBlocker ?: return null
            val url = request.url.toString()
            if (request.isForMainFrame) {
                pageHost = Domains.hostOf(url)
                return null
            }
            if (!blocker.shouldBlock(url, pageHost, RequestTypes.of(url, request.requestHeaders.orEmpty()))) return null
            if (Log.isLoggable(ADBLOCK_TAG, Log.DEBUG)) Log.d(ADBLOCK_TAG, "Blocked $url")
            // Fails like a blocked request in a desktop ad blocker: the page's error handling runs.
            return WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(ByteArray(0)))
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            pageHost = Domains.hostOf(url)
            scrollsByWheel = false
            fieldFrame = null
            fieldListener?.onFieldBlurred()
            this@BrowserTab.url = url
            if (error?.url != url) error = null
        }

        override fun onPageFinished(view: WebView, url: String) {
            this@BrowserTab.url = url
            updateNavigation(view)
            restoreScroll(view)
            refreshScrollMode()
            onPageLoaded()
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            this@BrowserTab.url = url
            updateNavigation(view)
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, err: WebResourceError) {
            if (request.isForMainFrame) {
                error = PageError(request.url.toString(), err.description?.toString().orEmpty())
            }
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            recoverFromCrash(view)
            return true
        }
    }

    private inner class Chrome : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            progress = newProgress
        }

        /** DRM video (Widevine, e.g. VRT MAX) needs this; every other permission stays denied. */
        override fun onPermissionRequest(request: PermissionRequest) {
            val drm = PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
            if (request.resources.contains(drm)) request.grant(arrayOf(drm)) else request.deny()
        }

        override fun onReceivedIcon(view: WebView, icon: Bitmap) {
            // A late icon of the page before can arrive after the next page started (the YouTube
            // pin got VTM GO's icon): only take the icon of the page the WebView shows now.
            val current = view.favicon
            if (current == null || !current.sameAs(icon)) return
            this@BrowserTab.icon = icon.asImageBitmap()
            onIcon(view.url ?: url, icon)
        }

        /** Only after a tap: pages can't open windows on their own (popup blocking). */
        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
            if (!isUserGesture) return false
            val newView = onNewWindow() ?: return false
            (resultMsg.obj as WebView.WebViewTransport).webView = newView
            resultMsg.sendToTarget()
            return true
        }

        override fun onCloseWindow(window: WebView) {
            if (window === webView) onCloseWindow()
        }

        /** The page asked for full screen (`requestFullscreen`, e.g. a video player's button). */
        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            if (fullscreenView != null) { callback.onCustomViewHidden(); return }
            fullscreenCallback = callback
            fullscreenView = view
        }

        override fun onHideCustomView() {
            fullscreenCallback = null
            fullscreenView = null
        }

        /**
         * An upload button (`<input type=file>`, X.12): the car's own picker of the phone's photos
         * and videos, since Android's file picker would open on the phone. One file, even for
         * `multiple`; the camera (`capture`) isn't offered.
         */
        override fun onShowFileChooser(
            view: WebView,
            callback: ValueCallback<Array<Uri>>,
            params: FileChooserParams,
        ): Boolean {
            val site = view.url?.let { Uri.parse(it).host }?.removePrefix("www.")
            val request = FilePick(kindsFor(params.acceptTypes.orEmpty().toList()), site) { uri ->
                callback.onReceiveValue(uri?.let { arrayOf(it) })
            }
            if (!onPickFile(request)) request.finish(null)
            return true
        }

        override fun onReceivedTitle(view: WebView, title: String?) {
            this@BrowserTab.title = title.orEmpty()
        }
    }
}
