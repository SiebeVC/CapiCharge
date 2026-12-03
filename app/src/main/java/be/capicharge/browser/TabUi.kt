package be.capicharge.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import be.capicharge.session.Sites
import be.capicharge.session.TabOrder
import be.capicharge.ui.SiteIcon
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiSize
import be.capicharge.ui.theme.CapiType

/** Gap between tab chips, as drawn. */
private val CHIP_GAP = 10.dp

/** What a tab shows as its name: the page title, else its host, else "New tab" (Home). */
internal val BrowserTab.label: String
    get() = when {
        url.isEmpty() -> "New tab"
        title.isNotBlank() -> title
        else -> Sites.displayHost(url)
    }

/**
 * The Browsing screen's compact tab strip (P5.3): as many tab chips as fit, always including the
 * active tab. Tapping one switches to it.
 */
@Composable
fun TabStrip(tabs: TabController, d: CarDimens, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val list = tabs.tabs
        val fit = ((maxWidth + CHIP_GAP) / (d.tabChipMin + CHIP_GAP)).toInt().coerceAtMost(list.size)
        if (fit <= 0) return@BoxWithConstraints
        val activeIndex = list.indexOf(tabs.active).coerceAtLeast(0)
        val start = TabOrder.stripStart(list.size, activeIndex, fit)
        val chipWidth = min(d.tabChipMax, (maxWidth - CHIP_GAP * (fit - 1)) / fit)
        Row(horizontalArrangement = Arrangement.spacedBy(CHIP_GAP)) {
            list.subList(start, start + fit).forEach { tab ->
                TabChip(tab, active = tab === tabs.active, d, chipWidth) { tabs.select(tab) }
            }
        }
    }
}

@Composable
private fun TabChip(tab: BrowserTab, active: Boolean, d: CarDimens, width: Dp, onClick: () -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier
            .width(width)
            .height(d.addressBar)
            .clip(shape)
            .background(if (active) c.surfaceRaised else Color.Transparent)
            .border(1.dp, if (active) c.borderStrong else Color.Transparent, shape)
            .clickable(onClickLabel = tab.label, onClick = onClick)
            .padding(start = 12.dp, end = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SiteIcon(tab.url, tab.title, tab.icon, d.tabChipIcon, 12.dp)
        Text(
            tab.label,
            style = CapiType.body.copy(fontSize = if (d.compact) 16.sp else 18.sp, fontWeight = FontWeight(500)),
            color = if (active) c.text else c.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The tab count in a rounded square, as on the design's Tabs buttons. */
@Composable
fun TabCount(count: Int, size: Dp, color: Color) {
    Box(
        modifier = Modifier.size(size).border(2.5.dp, color, RoundedCornerShape(size * 0.31f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (count > 99) "99+" else count.toString(),
            style = CapiType.button.copy(fontSize = if (count > 9) 13.sp else 16.sp, fontWeight = FontWeight(700)),
            color = color,
        )
    }
}

/** Home's tab counter (design: *Home*, header): outlined 64 dp button that opens the overview. */
@Composable
fun TabCounterButton(count: Int, d: CarDimens, onClick: () -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .size(CapiSize.minTouch)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.borderStrong, shape)
            .clickable(onClickLabel = "Show all $count tabs", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        TabCount(count, d.tabCountBox - 2.dp, c.text)
    }
}
