package be.capicharge.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import be.capicharge.session.PinnedSite
import be.capicharge.ui.theme.CapiSiteTiles
import be.capicharge.ui.theme.SpaceGrotesk

/**
 * A site's icon (P3.4): its favicon on the neutral grey tile, or the design's letter monogram on
 * a pastel tile when there's no favicon.
 */
@Composable
fun SiteIcon(site: PinnedSite, size: Dp, radius: Dp, letterSize: TextUnit = (size.value * 0.43f).sp) {
    val favicon = remember(site.faviconPath) {
        site.faviconPath?.let { path -> runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
    }
    val tile = if (favicon != null) CapiSiteTiles.colors[1] else CapiSiteTiles.colors[site.tileIndex]
    Box(
        modifier = Modifier.size(size).background(tile, RoundedCornerShape(radius)),
        contentAlignment = Alignment.Center,
    ) {
        if (favicon != null) {
            Image(favicon.asImageBitmap(), contentDescription = null, Modifier.size(size * 0.6f))
        } else {
            Text(
                site.monogram.toString(),
                color = CapiSiteTiles.text,
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight(700),
                fontSize = letterSize,
            )
        }
    }
}
