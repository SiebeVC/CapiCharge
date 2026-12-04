package be.capicharge.browser

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import be.capicharge.R
import be.capicharge.session.PinnedSite
import be.capicharge.ui.SiteIcon
import be.capicharge.ui.Wordmark
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiShadow
import be.capicharge.ui.theme.CapiShape
import be.capicharge.ui.theme.CapiSize
import be.capicharge.ui.theme.CapiTheme
import be.capicharge.ui.theme.CapiType

/** Pins on Home: the design's 4 × 2 grid. */
private const val GRID_COLUMNS = 4
private const val GRID_MAX = 8

/** Narrower than this (CapiCharge as the card beside another app), Home drops the headline and stacks its pins. */
private val NARROW_WIDTH = 640.dp

/**
 * The Home screen (P3.5, design: *Home · Pinned sites*): header with logo, wordmark and the tab
 * counter (P5.3), "Where to, next?", search bar and the pinned-site grid with "Edit pins". The
 * design's tab strip on Home (the Browsing screen has one), "Parked" chip (the optional
 * driving lock has its own screen, ADR-7), voice button, "Pick up where you left off", Read aloud and History (extras) aren't
 * built here.
 */
@Composable
fun HomeScreen(
    pins: List<PinnedSite>,
    actions: BrowserActions,
    d: CarDimens,
    tabCount: Int,
    onShowTabs: () -> Unit,
    onShowMedia: (() -> Unit)? = null,
) {
    val c = Capi.colors
    var editing by remember { mutableStateOf(false) }

    BoxWithConstraints {
    val narrow = maxWidth < NARROW_WIDTH
    Column(
        // The design's right column holds extras only (not built yet), so the left column takes
        // the whole width instead of leaving 40 % of the screen empty.
        modifier = Modifier.fillMaxHeight().fillMaxWidth().padding(d.screenPadding),
        verticalArrangement = Arrangement.spacedBy(d.sectionGap),
    ) {
        Row(Modifier.fillMaxWidth().height(d.headerHeight), verticalAlignment = Alignment.CenterVertically) {
            LogoTile(d)
            Spacer(Modifier.size(12.dp))
            Wordmark()
            if (narrow) {
                Spacer(Modifier.weight(1f))
            } else if (d.compact) {
                Spacer(Modifier.size(28.dp))
                Headline(d)
                Spacer(Modifier.size(20.dp))
            } else {
                Spacer(Modifier.weight(1f))
            }
            // The phone's photos and videos (X.12), when switched on in the phone's settings.
            if (onShowMedia != null) {
                PhotosButton(onShowMedia)
                Spacer(Modifier.size(12.dp))
            }
            // The design's tab counter; on compact screens it stays clear of Android Auto's button.
            TabCounterButton(tabCount, d, onClick = onShowTabs)
            // Android Auto's action button (Reload) floats in the top-right corner.
            if (!d.compact) Spacer(Modifier.width(d.actionCorner))
        }
        if (!d.compact) Headline(d)

        SearchBar(d, onClick = actions::typeAddress)

        Column(verticalArrangement = Arrangement.spacedBy(d.groupGap)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("PINNED", style = CapiType.sectionLabel, color = c.textMuted, modifier = Modifier.weight(1f))
                if (pins.isNotEmpty()) {
                    TextButton(if (editing) "Done" else "Edit pins") { editing = !editing }
                }
            }
            if (pins.isEmpty()) {
                Text(
                    "No pinned sites yet. Open a page and tap the pin in the address bar.",
                    style = CapiType.body,
                    color = c.textSecondary,
                )
            } else {
                PinGrid(pins.take(GRID_MAX), d, editing, narrow, onClick = { site ->
                    if (editing) actions.unpin(site) else actions.open(site)
                })
            }
        }
    }
    }
}

/** Opens the phone's photos and videos (X.12); styled like the tab counter next to it. */
@Composable
private fun PhotosButton(onClick: () -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .size(CapiSize.minTouch)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.borderStrong, shape)
            .clickable(onClickLabel = "Photos and videos", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_photos), contentDescription = "Photos and videos", tint = c.text, modifier = Modifier.size(30.dp))
    }
}

@Composable
private fun Headline(d: CarDimens) {
    val c = Capi.colors
    Text(
        buildAnnotatedString {
            append("Where to, ")
            withStyle(SpanStyle(color = c.accent)) { append("next?") }
        },
        style = CapiType.display.copy(fontSize = d.headline),
        color = c.text,
        maxLines = 1,
    )
}

@Composable
private fun LogoTile(d: CarDimens) {
    val c = Capi.colors
    Box(
        modifier = Modifier
            .size(d.logoTile)
            .background(c.surfaceRaised, RoundedCornerShape(CapiShape.logoTile))
            .border(2.dp, c.accent, RoundedCornerShape(CapiShape.logoTile)),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.ic_capicharge_logo), contentDescription = "CapiCharge", Modifier.size(d.logoImage))
    }
}

/** The design's 96 dp search bar. Tapping it opens the car keyboard. */
@Composable
private fun SearchBar(d: CarDimens, onClick: () -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(CapiShape.panel)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(d.searchBar)
            .dropShadow(shape, CapiShadow.searchBar)
            .clip(shape)
            .background(c.field)
            .border(1.dp, c.track, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = if (d.compact) 22.dp else 32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = c.textMuted, modifier = Modifier.size(30.dp))
        Text("Search or enter a website", style = CapiType.searchInput.copy(fontSize = d.searchText), color = c.textMuted)
    }
}

@Composable
private fun PinGrid(pins: List<PinnedSite>, d: CarDimens, editing: Boolean, narrow: Boolean, onClick: (PinnedSite) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(d.groupGap)) {
        pins.chunked(GRID_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(d.groupGap)) {
                row.forEach { site ->
                    if (narrow) {
                        StackedPinTile(site, d, editing, Modifier.weight(1f)) { onClick(site) }
                    } else {
                        PinTile(site, d, editing, Modifier.weight(1f)) { onClick(site) }
                    }
                }
                repeat(GRID_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun PinTile(site: PinnedSite, d: CarDimens, editing: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(CapiShape.card)
    Row(
        modifier = modifier
            .height(d.pinTile)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, if (editing) c.borderStrong else c.border, shape)
            .clickable(onClickLabel = if (editing) "Unpin ${site.label}" else site.label, onClick = onClick)
            .padding(horizontal = if (d.compact) 12.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (d.compact) 12.dp else 16.dp),
    ) {
        SiteIcon(site, d.pinIcon, d.pinIconRadius)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(site.label, style = CapiType.button, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!d.compact || !editing) {
                Text(site.host, style = CapiType.caption, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (editing) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(24.dp))
        }
    }
}

/** A pin as icon over name, like an app launcher, for a narrow Home. */
@Composable
private fun StackedPinTile(site: PinnedSite, d: CarDimens, editing: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(CapiShape.card)
    Column(
        modifier = modifier
            .height(d.pinTile + 24.dp)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, if (editing) c.borderStrong else c.border, shape)
            .clickable(onClickLabel = if (editing) "Unpin ${site.label}" else site.label, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Box {
            SiteIcon(site, d.pinIcon, d.pinIconRadius)
            if (editing) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    contentDescription = null,
                    tint = c.textSecondary,
                    modifier = Modifier.align(Alignment.TopEnd).size(18.dp).background(c.surface, RoundedCornerShape(9.dp)),
                )
            }
        }
        Text(
            site.label,
            style = CapiType.caption,
            color = c.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TextButton(label: String, onClick: () -> Unit) {
    val c = Capi.colors
    Box(
        modifier = Modifier
            .heightIn(min = CapiSize.minTouch)
            .widthIn(min = CapiSize.minTouch)
            .clip(RoundedCornerShape(CapiShape.button))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = CapiType.body, color = c.textSecondary)
    }
}

private val previewPins = listOf(
    PinnedSite(1, "YouTube", "https://www.youtube.com", null),
    PinnedSite(2, "Wikipedia", "https://www.wikipedia.org", null),
    PinnedSite(3, "VRT MAX", "https://www.vrt.be/vrtmax/", null),
    PinnedSite(4, "VTM GO", "https://www.vtmgo.be", null),
    PinnedSite(5, "Telenet TV", "https://www.telenet.tv", null),
)

private object NoActions : BrowserActions {
    override fun home() = Unit
    override fun open(site: PinnedSite) = Unit
    override fun togglePin() = Unit
    override fun unpin(site: PinnedSite) = Unit
    override fun typeAddress() = Unit
}

@Preview(name = "Home · regular", widthDp = 1920, heightDp = 720)
@Composable
private fun HomeRegularPreview() = CapiTheme(dark = true) { HomeScreen(previewPins, NoActions, CarDimens.Regular, tabCount = 3, onShowTabs = {}, onShowMedia = {}) }

@Preview(name = "Home · compact", widthDp = 800, heightDp = 400)
@Composable
private fun HomeCompactPreview() = CapiTheme(dark = true) { HomeScreen(previewPins, NoActions, CarDimens.Compact, tabCount = 3, onShowTabs = {}) }

@Preview(name = "Home · narrow card", widthDp = 468, heightDp = 504)
@Composable
private fun HomeNarrowPreview() = CapiTheme(dark = true) { HomeScreen(previewPins, NoActions, CarDimens.Compact, tabCount = 3, onShowTabs = {}) }
