package be.capicharge.browser

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.min
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import be.capicharge.R
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiShape
import be.capicharge.ui.theme.CapiType
import java.net.URI

/**
 * The Browsing screen (P3.1, design: *Browsing*): left nav rail with the Tabs button, address
 * pill with lock and pin toggle, the compact tab strip (P5.3), and the page. Reload is Android
 * Auto's one action at the top right, so it isn't in the rail and that corner stays free. The
 * reader view and side panel are extras.
 */
@Composable
fun BrowsingScreen(tabs: TabController, tab: BrowserTab, pinned: Boolean, actions: BrowserActions, d: CarDimens) {
    val c = Capi.colors
    Row(
        modifier = Modifier.fillMaxSize().background(c.bg).padding(d.screenPadding),
        horizontalArrangement = Arrangement.spacedBy(d.screenPadding),
    ) {
        NavRail(tab, tabs, actions, d)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(if (d.compact) 10.dp else 20.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // The pill as drawn, but it leaves room for at least part of the tab strip.
                val pillWidth = min(d.addressWidth, maxWidth * 0.6f)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    AddressPill(tab, pinned, actions, d, Modifier.width(pillWidth))
                    TabStrip(tabs, d, Modifier.weight(1f))
                    Spacer(Modifier.width(d.actionCorner - 14.dp))
                }
            }
            Page(tabs, Modifier.fillMaxWidth().weight(1f))
        }
    }
}

@Composable
private fun NavRail(tab: BrowserTab, tabs: TabController, actions: BrowserActions, d: CarDimens) {
    val c = Capi.colors
    val shape = RoundedCornerShape(CapiShape.panel)
    Column(
        modifier = Modifier
            .width(d.navRail)
            .fillMaxHeight()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.border, shape)
            .padding(vertical = if (d.compact) 12.dp else 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RailButton(R.drawable.ic_back, "Back", d, enabled = tab.canGoBack, filled = tab.canGoBack, onClick = tab::back)
        RailButton(R.drawable.ic_forward, "Forward", d, enabled = tab.canGoForward, onClick = tab::forward)
        RailButton(R.drawable.ic_home, "Home", d, onClick = actions::home)
        Spacer(Modifier.weight(1f))
        TabsButton(tabs.tabs.size, d, onClick = tabs::showOverview)
    }
}

/** The rail's last button: the tab count on the accent fill; opens the tab overview (P5.3). */
@Composable
private fun TabsButton(count: Int, d: CarDimens, onClick: () -> Unit) {
    val c = Capi.colors
    Box(
        modifier = Modifier
            .size(d.railButton)
            .clip(RoundedCornerShape(CapiShape.buttonLarge))
            .background(c.accent)
            .clickable(onClickLabel = "Show all $count tabs", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        TabCount(count, d.tabCountBox, c.onAccent)
    }
}

/** Rail button as drawn: Back has the `control` fill, the others are transparent. */
@Composable
private fun RailButton(
    @DrawableRes icon: Int,
    label: String,
    d: CarDimens,
    enabled: Boolean = true,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
    val c = Capi.colors
    Box(
        modifier = Modifier
            .size(d.railButton)
            .clip(RoundedCornerShape(CapiShape.buttonLarge))
            .background(if (filled) c.control else Color.Transparent)
            .clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = label,
            tint = if (enabled) c.text else c.textDisabled,
            modifier = Modifier.size(d.railIcon),
        )
    }
}

/** Address pill: lock (or "Not secure"), host + path, and the pin toggle (P3.3). */
@Composable
private fun AddressPill(tab: BrowserTab, pinned: Boolean, actions: BrowserActions, d: CarDimens, modifier: Modifier) {
    val c = Capi.colors
    val shape = RoundedCornerShape(CapiShape.buttonLarge)
    val insecure = Urls.isInsecure(tab.url)
    Row(
        modifier = modifier
            .height(d.addressBar)
            .clip(shape)
            .background(c.field)
            .border(1.dp, c.track, shape)
            .padding(start = if (d.compact) 16.dp else 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (insecure) {
            Text("Not secure", style = CapiType.caption, color = c.warning)
        } else {
            Icon(painterResource(R.drawable.ic_lock), contentDescription = "Secure", tint = c.accent, modifier = Modifier.size(22.dp))
        }
        val (host, rest) = splitAddress(tab.url)
        // The whole text area opens the car keyboard with the address (P4.2).
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = c.text, fontWeight = FontWeight(600))) { append(host) }
                withStyle(SpanStyle(color = c.textMuted)) { append(rest) }
            },
            style = CapiType.body.copy(fontSize = d.addressText),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(onClickLabel = "Edit address", onClick = actions::typeAddress)
                .wrapContentHeight(Alignment.CenterVertically),
        )
        PinToggle(pinned, d, onClick = actions::togglePin)
    }
}

/** Full pill height is the touch target (64 dp in compact); the visible chip sits inside it. */
@Composable
private fun PinToggle(pinned: Boolean, d: CarDimens, onClick: () -> Unit) {
    val c = Capi.colors
    Box(
        modifier = Modifier
            .size(d.addressBar)
            .clickable(onClickLabel = if (pinned) "Unpin page" else "Pin page", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(d.addressBar - 18.dp)
                .background(if (pinned) c.accent.copy(alpha = 0.12f) else Color.Transparent, RoundedCornerShape(CapiShape.button)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(if (pinned) R.drawable.ic_pin else R.drawable.ic_pin_outline),
                contentDescription = if (pinned) "Pinned" else "Not pinned",
                tint = if (pinned) c.accent else c.textSecondary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/**
 * The active tab's page, with progress bar and error page (P2.6). The other tabs that still have
 * a WebView (P5.2) stay composed underneath: taking a WebView out of the view tree and putting it
 * back loses its GPU surface, which shows as a blank page.
 */
@Composable
private fun Page(tabs: TabController, modifier: Modifier) {
    val c = Capi.colors
    val tab = tabs.active ?: return
    Box(modifier.clip(RoundedCornerShape(CapiShape.panel)).background(c.surface)) {
        // Stable order (ids only grow), so views aren't moved around in the tree.
        tabs.tabs.sortedBy { it.id }.forEach { t ->
            val view = t.webView ?: return@forEach
            key(view) {
                AndroidView(factory = { view }, modifier = Modifier.fillMaxSize().zIndex(if (t === tab) 1f else 0f))
            }
        }
        val error = tab.error
        if (error != null) {
            Box(Modifier.zIndex(2f)) { ErrorPage(error, onRetry = tab::retry) }
        } else if (tab.progress in 1..99) {
            Box(Modifier.zIndex(2f).fillMaxWidth().height(4.dp).background(c.track)) {
                Box(Modifier.fillMaxWidth(tab.progress / 100f).height(4.dp).background(c.accent))
            }
        }
    }
}

/** "en.wikipedia.org" + "/wiki/Charging_station", as the design's pill shows it. */
internal fun splitAddress(url: String): Pair<String, String> {
    val uri = runCatching { URI(url) }.getOrNull()
    val host = uri?.host ?: return url to ""
    val rest = (uri.rawPath ?: "").let { if (it == "/") "" else it } + (uri.rawQuery?.let { "?$it" } ?: "")
    return host.removePrefix("www.") to rest
}
