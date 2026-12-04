package be.capicharge.browser

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import android.view.ViewGroup
import be.capicharge.media.PhoneMediaLibrary
import be.capicharge.session.PinnedSite
import be.capicharge.session.Sites
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiShape
import be.capicharge.ui.theme.CapiSize
import be.capicharge.ui.theme.CapiTheme
import be.capicharge.ui.theme.CapiType
import kotlinx.coroutines.flow.Flow

/**
 * What the car surface shows: the Home screen, the Browsing screen or the tab overview, in the
 * regular layout (as drawn) on the whole screen or the compact one when Android Auto shows a card
 * next to us ([CarLayout.choose]). Android Auto's one action button (Reload) floats at the top
 * right; every screen leaves that corner free of controls.
 */
@Composable
fun BrowserContent(
    tabs: TabController,
    pins: Flow<List<PinnedSite>>,
    actions: BrowserActions,
    overviewScroll: ScrollState,
    coveredLeftPx: Int = 0,
    coveredRightPx: Int = 0,
    drivingLocked: Boolean = false,
    lockSoundPlays: Boolean = true,
    lockUnlockAfterSeconds: Int = 15,
    media: PhoneMediaState = PhoneMediaState(),
    library: PhoneMediaLibrary? = null,
    mediaButton: Boolean = false,
) {
    val c = Capi.colors
    val pinList by pins.collectAsState(initial = emptyList())
    val coveredLeft = with(LocalDensity.current) { coveredLeftPx.toDp() }
    val coveredRight = with(LocalDensity.current) { coveredRightPx.toDp() }
    BoxWithConstraints(Modifier.fillMaxSize().background(c.bg).padding(start = coveredLeft, end = coveredRight)) {
        val carDensity = LocalDensity.current
        val layout = CarLayout.choose(constraints.maxHeight, carDensity.density, covered = coveredLeftPx > 0 || coveredRightPx > 0)
        // Only the Compose UI is scaled; pages keep the car's density.
        CompositionLocalProvider(LocalDensity provides Density(layout.density, carDensity.fontScale)) {
            Screens(tabs, pinList, actions, overviewScroll, layout.dimens, media.takeIf { mediaButton })
            // The phone's photos and videos (X.12), over the page whose upload button asked too.
            if (media.isOpen && library != null) Cover { PhoneMediaScreen(media, library, layout.dimens) }
            // Over everything, full-screen video included (X.11).
            if (drivingLocked) Cover { DrivingLockScreen(layout.dimens, lockSoundPlays, lockUnlockAfterSeconds) }
        }
    }
}

@Composable
private fun Screens(
    tabs: TabController,
    pinList: List<PinnedSite>,
    actions: BrowserActions,
    overviewScroll: ScrollState,
    d: CarDimens,
    mediaButton: PhoneMediaState?,
) {
    Box(Modifier.fillMaxSize()) {
        // Saved tabs are still loading (a few ms after app start).
        val tab = tabs.active ?: return@Box
        // The WebViews stay composed under Home and the overview: taking them out of the view
        // tree and back loses their GPU surface (blank page). The covers swallow the touches.
        val pinned = pinList.any { Sites.samePage(it.url, tab.url) }
        BrowsingScreen(tabs, tab, pinned, actions, d)
        if (tab.showingHome) {
            Cover { HomeScreen(
                    pinList, actions, d, tabCount = tabs.tabs.size, onShowTabs = tabs::showOverview,
                    onShowMedia = mediaButton?.let { it::openWatch },
                ) }
        }
        if (tabs.showingOverview) {
            Cover { TabOverview(tabs, pinList, d, overviewScroll) }
        }
        // Full screen (e.g. a video) covers everything, nav rail and address pill included.
        tab.fullscreenView?.let { view ->
            AndroidView(
                factory = {
                    (view.parent as? ViewGroup)?.removeView(view)
                    view
                },
                modifier = Modifier.fillMaxSize().background(Color.Black),
            )
        }
    }
}

/** A full-screen layer over the page that keeps touches from reaching it. */
@Composable
private fun Cover(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Capi.colors.bg).pointerInput(Unit) { awaitEachGesture { awaitFirstDown() } },
    ) { content() }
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
