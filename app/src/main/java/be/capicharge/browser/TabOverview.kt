package be.capicharge.browser

import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.capicharge.R
import be.capicharge.session.PinnedSite
import be.capicharge.session.Sites
import be.capicharge.ui.SiteIcon
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiShape
import be.capicharge.ui.theme.CapiSize
import be.capicharge.ui.theme.CapiType

private const val GRID_COLUMNS = 4

/** Narrower than this (CapiCharge as the card beside another app), cards come 2 per row. */
private val NARROW_CARDS_WIDTH = 640.dp

/** The active card's accent halo, outside its 2 dp ring. */
private val HALO = 6.dp

/**
 * The Tab overview (P5.3, design: *Tab overview*): "Your tabs" with Close all and New tab, the
 * pinned sites as chips (each opens in a new tab), and the tabs as 4-column cards with a preview
 * and a close button. The active tab has the accent ring. Tapping a card switches to it. The
 * design's Open / Private switch is extra X.5. Car drags scroll the cards through [scroll].
 */
@Composable
fun TabOverview(tabs: TabController, pins: List<PinnedSite>, d: CarDimens, scroll: ScrollState) {
    val c = Capi.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .padding(
                start = if (d.compact) d.screenPadding else 36.dp,
                end = if (d.compact) d.screenPadding else 36.dp,
                top = if (d.compact) d.screenPadding else 28.dp,
                bottom = if (d.compact) d.screenPadding else 32.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(d.overviewGap),
    ) {
        Header(tabs, d)
        if (pins.isNotEmpty()) PinnedChips(pins, d) { site -> tabs.open(site.url); tabs.hideOverview() }
        Cards(tabs, d, scroll, Modifier.fillMaxWidth().weight(1f))
    }
}

@Composable
private fun Header(tabs: TabController, d: CarDimens) {
    val c = Capi.colors
    BoxWithConstraints {
    val narrow = maxWidth < NARROW_CARDS_WIDTH
    Row(
        modifier = Modifier.fillMaxWidth().height(d.overviewHeader),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (d.compact) 12.dp else 20.dp),
    ) {
        LogoTile(d)
        // In a narrow side card the buttons need the room.
        if (!narrow) Text("Your tabs", style = CapiType.screenTitle.copy(fontSize = d.overviewTitle), color = c.text, maxLines = 1)
        Spacer(Modifier.weight(1f))
        val shape = RoundedCornerShape(CapiShape.button)
        Box(
            modifier = Modifier
                .height(CapiSize.minTouch)
                .clip(shape)
                .border(1.dp, c.borderStrong, shape)
                .clickable(onClick = tabs::closeAll)
                .padding(horizontal = 22.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Close all", style = CapiType.button.copy(fontSize = 18.sp), color = c.textSecondary, maxLines = 1)
        }
        Row(
            modifier = Modifier
                .height(CapiSize.minTouch)
                .clip(shape)
                .background(c.accent)
                .clickable { tabs.newTab(); tabs.hideOverview() }
                .padding(start = 22.dp, end = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(painterResource(R.drawable.ic_plus), contentDescription = null, tint = c.onAccent, modifier = Modifier.size(24.dp))
            Text("New tab", style = CapiType.button.copy(fontWeight = FontWeight(700)), color = c.onAccent, maxLines = 1)
        }
        // Android Auto's action button floats here.
        Spacer(Modifier.width(d.actionCorner))
    }
    }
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

/** Pinned sites as chips; the ones that don't fit are cut off at the edge. */
@Composable
private fun PinnedChips(pins: List<PinnedSite>, d: CarDimens, onOpen: (PinnedSite) -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("PINNED", style = CapiType.sectionLabel.copy(fontSize = 14.sp), color = c.textMuted, modifier = Modifier.padding(end = 8.dp))
        pins.forEach { site ->
            Row(
                modifier = Modifier
                    .height(CapiSize.minTouch)
                    .clip(shape)
                    .background(c.surface)
                    .border(1.dp, c.border, shape)
                    .clickable(onClickLabel = "Open ${site.label} in a new tab") { onOpen(site) }
                    .padding(start = 10.dp, end = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SiteIcon(site, d.pinChipIcon, 14.dp)
                Text(site.label, style = CapiType.button.copy(fontSize = 17.sp), color = c.text, maxLines = 1)
            }
        }
    }
}

/** Tab cards, 4 per row (2 in a narrow side card); a row fills the space as drawn, more rows scroll. */
@Composable
private fun Cards(tabs: TabController, d: CarDimens, scroll: ScrollState, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        // Room for the active card's halo around the grid.
        val rowHeight = maxHeight - HALO * 2
        val columns = if (maxWidth < NARROW_CARDS_WIDTH) 2 else GRID_COLUMNS
        // Open on the active tab's row.
        val activeRow = tabs.tabs.indexOf(tabs.active).coerceAtLeast(0) / columns
        val rowStep = with(LocalDensity.current) { (rowHeight + d.tabCardGap).roundToPx() }
        LaunchedEffect(Unit) { scroll.scrollTo(activeRow * rowStep) }
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(scroll).padding(HALO),
            verticalArrangement = Arrangement.spacedBy(d.tabCardGap),
        ) {
            tabs.tabs.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth().height(rowHeight), horizontalArrangement = Arrangement.spacedBy(d.tabCardGap)) {
                    row.forEach { tab ->
                        TabCard(
                            tab,
                            active = tab === tabs.active,
                            d,
                            Modifier.weight(1f),
                            onOpen = { tabs.select(tab) },
                            onClose = { tabs.close(tab) },
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun TabCard(tab: BrowserTab, active: Boolean, d: CarDimens, modifier: Modifier, onOpen: () -> Unit, onClose: () -> Unit) {
    val c = Capi.colors
    val radius = CapiShape.cardLarge
    val shape = RoundedCornerShape(radius)
    val halo = c.accent.copy(alpha = 0.10f)
    Column(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                if (active) {
                    val h = HALO.toPx()
                    drawRoundRect(
                        halo,
                        topLeft = Offset(-h, -h),
                        size = Size(size.width + 2 * h, size.height + 2 * h),
                        cornerRadius = CornerRadius(radius.toPx() + h),
                    )
                }
            }
            .clip(shape)
            .background(c.surface)
            .border(if (active) 2.dp else 1.dp, if (active) c.accent else c.border, shape)
            .clickable(onClickLabel = "Switch to ${tab.label}", onClick = onOpen)
            .padding(if (d.compact) 8.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (d.compact) 6.dp else 12.dp),
    ) {
        Preview(tab, Modifier.fillMaxWidth().weight(1f))
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = if (d.compact) 2.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (d.compact) 8.dp else 14.dp),
        ) {
            SiteIcon(tab.url, tab.title, tab.icon, d.tabCardIcon, if (d.compact) 11.dp else 15.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    tab.label,
                    style = CapiType.button.copy(fontSize = if (d.compact) 16.sp else 19.sp),
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!d.compact && tab.url.isNotEmpty()) {
                    Text(Sites.displayHost(tab.url), style = CapiType.caption, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            CloseButton(tab.label, onClose)
        }
    }
}

/** The page as last seen; Home tabs and pages not shown yet get the site's tile instead. */
@Composable
private fun Preview(tab: BrowserTab, modifier: Modifier) {
    val c = Capi.colors
    Box(
        modifier = modifier.clip(RoundedCornerShape(22.dp)).background(c.surfaceRaised),
        contentAlignment = Alignment.Center,
    ) {
        val image = tab.preview
        when {
            tab.url.isEmpty() || tab.showingHome ->
                Image(painterResource(R.drawable.ic_capicharge_logo), contentDescription = null, Modifier.size(64.dp))
            image != null ->
                Image(image, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
            else -> SiteIcon(tab.url, tab.title, tab.icon, 72.dp, 22.dp)
        }
    }
}

/** 56 dp control as drawn, inside a 64 dp touch target (QS-5). */
@Composable
private fun CloseButton(label: String, onClick: () -> Unit) {
    val c = Capi.colors
    Box(
        modifier = Modifier
            .size(CapiSize.minTouch)
            .clip(RoundedCornerShape(CapiShape.button))
            .clickable(onClickLabel = "Close $label", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.size(56.dp).background(c.control, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = "Close tab", tint = c.textSecondary, modifier = Modifier.size(22.dp))
        }
    }
}
