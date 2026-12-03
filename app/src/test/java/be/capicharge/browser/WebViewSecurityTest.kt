package be.capicharge.browser

import android.webkit.WebSettings
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify

/** P2.7: the WebView can't reach files, content providers or app code. */
class WebViewSecurityTest {

    private val settings: WebSettings = mock(WebSettings::class.java).also {
        `when`(it.userAgentString).thenReturn(WEBVIEW_UA)
        it.applyCapiDefaults()
    }

    @Test
    fun blocksLocalAccess() {
        verify(settings).allowFileAccess = false
        verify(settings).allowContentAccess = false
        @Suppress("DEPRECATION")
        verify(settings).allowFileAccessFromFileURLs = false
        @Suppress("DEPRECATION")
        verify(settings).allowUniversalAccessFromFileURLs = false
    }

    @Test
    fun blocksMixedContentAndPopups() {
        verify(settings).mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        verify(settings).safeBrowsingEnabled = true
        verify(settings).setGeolocationEnabled(false)
        verify(settings).javaScriptCanOpenWindowsAutomatically = false
        verify(settings).setSupportMultipleWindows(true)
    }

    @Test
    fun keepsTheWebWorking() {
        verify(settings).javaScriptEnabled = true
        verify(settings).domStorageEnabled = true
        verify(settings).setSupportZoom(true)
    }

    @Test
    fun noDoubleTapZoom() {
        verify(settings).useWideViewPort = false
    }

    @Test
    fun userAgentLooksLikeChrome() {
        verify(settings).userAgentString = CHROME_UA
        assertEquals(CHROME_UA, chromeUserAgent(CHROME_UA))
    }

    @Test
    fun desktopSiteLooksLikeDesktopChrome() {
        assertEquals(DESKTOP_UA, capiUserAgent(WEBVIEW_UA, desktopSite = true))
        assertEquals(CHROME_UA, capiUserAgent(WEBVIEW_UA, desktopSite = false))
    }

    private companion object {
        const val WEBVIEW_UA = "Mozilla/5.0 (Linux; Android 17; SM-S931B Build/CP2A.260605.016; wv) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/158.0.8127.51 Mobile Safari/537.36"
        const val CHROME_UA = "Mozilla/5.0 (Linux; Android 17; SM-S931B Build/CP2A.260605.016) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/158.0.8127.51 Mobile Safari/537.36"
        const val DESKTOP_UA = "Mozilla/5.0 (X11; Linux x86_64) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/158.0.8127.51 Safari/537.36"
    }
}
