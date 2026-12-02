package be.capicharge.browser

import android.webkit.WebSettings
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify

/** P2.7: the WebView can't reach files, content providers or app code. */
class WebViewSecurityTest {

    private val settings: WebSettings = mock(WebSettings::class.java).also { it.applyCapiDefaults() }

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
        verify(settings).setSupportMultipleWindows(false)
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
}
