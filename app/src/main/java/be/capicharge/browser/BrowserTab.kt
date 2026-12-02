package be.capicharge.browser

import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject

private const val CRASH_LOOP_MS = 10_000L

/** Text fields on the page, reported by [FIELD_SCRIPT] (P4.3). */
interface FieldListener {
    fun onFieldFocused(field: TextTarget.WebField)
    fun onFieldTapped(field: TextTarget.WebField)
    fun onFieldBlurred()
}

/** Why the page couldn't be shown (P2.6). */
data class PageError(val url: String, val description: String)

/**
 * One tab. It outlives the car surface: the [WebView] only exists while a surface is attached,
 * and its back/forward history is kept in a [Bundle] in between. Persisting tabs to Room is P5.
 *
 * A tab starts on the Home screen (P3.5), which sits in front of the page: Back on the first page
 * returns to Home, Forward from Home returns to the page.
 */
class BrowserTab(startUrl: String? = null) {

    var url by mutableStateOf(startUrl.orEmpty()); private set
    var showingHome by mutableStateOf(startUrl == null); private set
    var title by mutableStateOf(""); private set
    var progress by mutableStateOf(0); private set
    var canGoBack by mutableStateOf(false); private set
    var canGoForward by mutableStateOf(false); private set
    var error by mutableStateOf<PageError?>(null); private set

    /** The live WebView, or null while no surface is attached. Compose shows whatever is here. */
    var webView by mutableStateOf<WebView?>(null); private set

    /** The page's full-screen view (e.g. a video), shown over the whole car screen; null when not. */
    var fullscreenView by mutableStateOf<View?>(null); private set
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    /** Called with the page URL when the page's icon arrives, to store favicons of pinned sites. */
    var onIcon: (pageUrl: String, icon: Bitmap) -> Unit = { _, _ -> }

    /** Told about focused and tapped text fields on the page. */
    var fieldListener: FieldListener? = null

    /** The frame that last reported a text field; [fillField] writes there. */
    private var fieldFrame: JavaScriptReplyProxy? = null

    private var webCanGoBack = false
    private var webCanGoForward = false

    private var context: Context? = null
    private var savedState: Bundle? = null
    private val main = Handler(Looper.getMainLooper())
    private var lastCrashAt = Long.MIN_VALUE / 2

    fun attach(context: Context) {
        this.context = context
        createWebView(restore = true)
    }

    /** Saves history and destroys the WebView. Call after it's removed from the screen. */
    fun detach() {
        exitFullscreen()
        webView?.let { view ->
            savedState = Bundle().also { view.saveState(it) }
            destroyLater(view)
        }
        webView = null
        context = null
    }

    fun load(input: String) {
        val target = Urls.normalize(input)
        if (target.isEmpty()) return
        error = null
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
        webView?.onResume()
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

    fun reload() {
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
            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                WebViewCompat.addWebMessageListener(this, FIELD_LISTENER, setOf("*")) { _, message, _, _, frame ->
                    message.data?.let { onFieldMessage(it, frame) }
                }
            }
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                WebViewCompat.addDocumentStartJavaScript(this, CHROME_OBJECT_SCRIPT, setOf("*"))
                WebViewCompat.addDocumentStartJavaScript(this, FIELD_SCRIPT, setOf("*"))
            }
            // Consent and login flows hop between domains (e.g. vtmgo.be -> myprivacy.dpgmedia.be).
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = Client()
            webChromeClient = Chrome()
        }
        if (showingHome) view.onPause()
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
        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            fieldFrame = null
            fieldListener?.onFieldBlurred()
            this@BrowserTab.url = url
            if (error?.url != url) error = null
        }

        override fun onPageFinished(view: WebView, url: String) {
            this@BrowserTab.url = url
            updateNavigation(view)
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
            onIcon(view.url ?: url, icon)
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

        override fun onReceivedTitle(view: WebView, title: String?) {
            this@BrowserTab.title = title.orEmpty()
        }
    }
}
