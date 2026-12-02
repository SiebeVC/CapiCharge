package be.capicharge.browser

import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private const val CRASH_LOOP_MS = 10_000L

/** Why the page couldn't be shown (P2.6). */
data class PageError(val url: String, val description: String)

/**
 * One tab. It outlives the car surface: the [WebView] only exists while a surface is attached,
 * and its back/forward history is kept in a [Bundle] in between. Persisting tabs to Room is P5.
 */
class BrowserTab(startUrl: String) {

    var url by mutableStateOf(startUrl); private set
    var title by mutableStateOf(""); private set
    var progress by mutableStateOf(0); private set
    var canGoBack by mutableStateOf(false); private set
    var canGoForward by mutableStateOf(false); private set
    var error by mutableStateOf<PageError?>(null); private set

    /** The live WebView, or null while no surface is attached. Compose shows whatever is here. */
    var webView by mutableStateOf<WebView?>(null); private set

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
        webView?.loadUrl(target)
    }

    fun back() { webView?.takeIf { it.canGoBack() }?.goBack() }
    fun forward() { webView?.takeIf { it.canGoForward() }?.goForward() }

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
            settings.applyCapiDefaults()
            webViewClient = Client()
            webChromeClient = Chrome()
        }
        val restored = restore && savedState?.let { view.restoreState(it) } != null
        savedState = null
        if (!restored && load) view.loadUrl(url)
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
        val back = view.canGoBack()
        val forward = view.canGoForward()
        canGoBack = back
        canGoForward = forward
    }

    private inner class Client : WebViewClient() {
        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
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

        override fun onReceivedTitle(view: WebView, title: String?) {
            this@BrowserTab.title = title.orEmpty()
        }
    }
}
