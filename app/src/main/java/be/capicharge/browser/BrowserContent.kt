package be.capicharge.browser

import android.graphics.Rect
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import be.capicharge.R
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiShape
import be.capicharge.ui.theme.CapiSize
import be.capicharge.ui.theme.CapiTheme
import be.capicharge.ui.theme.CapiType

/**
 * What the car surface shows: the design's left nav rail and the page next to it (P2.4, P2.5).
 * Both start at the top of the surface; Android Auto's one remaining button (Reload) floats over
 * the page's top-right corner. Only the host's edge margin from the stable area is kept.
 * The rail gets Tabs and the address pill arrives in P3.1.
 */
@Composable
fun BrowserContent(tab: BrowserTab, stableArea: Rect?, onHome: () -> Unit) {
    val c = Capi.colors
    val margin = with(LocalDensity.current) { (stableArea?.left ?: 0).toDp() }

    Row(Modifier.fillMaxSize().background(c.bg).padding(margin)) {
        NavRail(tab, onHome)
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(CapiShape.card))) {
            val view = tab.webView
            if (view != null) {
                key(view) { AndroidView(factory = { view }, modifier = Modifier.fillMaxSize()) }
            }
            val error = tab.error
            if (error != null) {
                ErrorPage(error, onRetry = tab::retry)
            } else if (tab.progress in 1..99) {
                Box(Modifier.fillMaxWidth().height(4.dp).background(c.track)) {
                    Box(Modifier.fillMaxWidth(tab.progress / 100f).height(4.dp).background(c.accent))
                }
            }
            if (error == null && Urls.isInsecure(tab.url)) {
                NotSecureMark(Modifier.align(Alignment.BottomStart).padding(12.dp))
            }
        }
    }
}

/** Left nav rail (design: *Browsing*). Buttons are 72 dp, above the 64 dp minimum (QS-5). */
@Composable
private fun NavRail(tab: BrowserTab, onHome: () -> Unit) {
    Column(
        modifier = Modifier.width(CapiSize.navRail).fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        RailButton(R.drawable.ic_back, "Back", enabled = tab.canGoBack, onClick = tab::back)
        RailButton(R.drawable.ic_forward, "Forward", enabled = tab.canGoForward, onClick = tab::forward)
        RailButton(R.drawable.ic_home, "Home", onClick = onHome)
    }
}

@Composable
private fun RailButton(@DrawableRes icon: Int, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Capi.colors
    Box(
        modifier = Modifier
            .size(CapiSize.control)
            .clip(RoundedCornerShape(CapiShape.button))
            .background(c.control)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = label,
            tint = if (enabled) c.text else c.textDisabled,
            modifier = Modifier.size(32.dp),
        )
    }
}

@Composable
private fun NotSecureMark(modifier: Modifier = Modifier) {
    val c = Capi.colors
    Text(
        "Not secure",
        style = CapiType.caption,
        color = c.warning,
        modifier = modifier
            .background(c.surfaceRaised, RoundedCornerShape(CapiShape.button))
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** Error page with Retry (P2.6). */
@Composable
fun ErrorPage(error: PageError, onRetry: () -> Unit) {
    val c = Capi.colors
    Column(
        modifier = Modifier.fillMaxSize().background(c.bg).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text("This page didn't load", style = CapiType.screenTitle, color = c.text, textAlign = TextAlign.Center)
        Text(
            listOf(error.description, error.url).filter { it.isNotBlank() }.joinToString("\n"),
            style = CapiType.caption,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
        )
        Box(
            modifier = Modifier
                .heightIn(min = CapiSize.control)
                .widthIn(min = 200.dp)
                .clip(RoundedCornerShape(CapiShape.buttonLarge))
                .background(c.accent)
                .clickable(onClick = onRetry)
                .padding(horizontal = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Retry", style = CapiType.button, color = c.onAccent)
        }
    }
}

@Preview(name = "Error page", widthDp = 800, heightDp = 400)
@Composable
private fun ErrorPagePreview() = CapiTheme(dark = true) {
    ErrorPage(PageError("https://example.com", "net::ERR_INTERNET_DISCONNECTED"), onRetry = {})
}
