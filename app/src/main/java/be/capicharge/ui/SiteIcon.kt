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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import java.io.File
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import be.capicharge.session.PinnedSite
import be.capicharge.session.Sites
import be.capicharge.ui.theme.CapiSiteTiles
import be.capicharge.ui.theme.SpaceGrotesk

/**
 * A site's icon (P3.4): its favicon on the neutral grey tile, or the design's letter monogram on
 * a pastel tile when there's no favicon.
 */
@Composable
fun SiteIcon(site: PinnedSite, size: Dp, radius: Dp, letterSize: TextUnit = (size.value * 0.43f).sp) {
    val favicon = remember(site.faviconPath) {
        site.faviconPath?.let { path -> runCatching { BitmapFactory.decodeFile(path) }.getOrNull()?.asImageBitmap() }
    }
    SiteTile(favicon, site.monogram, site.tileIndex, size, radius, letterSize)
}

/**
 * A tab's icon (P5.3): the page's favicon once it arrived, else the stored favicon of the site
 * (pinned sites have one), else the monogram of its host, or of [title] for pages without a host.
 */
@Composable
fun SiteIcon(url: String, title: String, icon: ImageBitmap?, size: Dp, radius: Dp, letterSize: TextUnit = (size.value * 0.43f).sp) {
    val filesDir = LocalContext.current.filesDir
    val site = Sites.siteHost(url)
    val stored = remember(site) {
        val file = File(File(filesDir, "favicons"), Sites.faviconFileName("https://$site"))
        if (site.isEmpty() || !file.exists()) null
        else runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull()?.asImageBitmap()
    }
    SiteTile(icon ?: stored, Sites.monogram(site.ifEmpty { title }, url), Sites.tileIndex("https://$site"), size, radius, letterSize)
}

@Composable
private fun SiteTile(favicon: ImageBitmap?, monogram: Char, tileIndex: Int, size: Dp, radius: Dp, letterSize: TextUnit) {
    val tile = if (favicon != null) CapiSiteTiles.colors[1] else CapiSiteTiles.colors[tileIndex]
    Box(
        modifier = Modifier.size(size).background(tile, RoundedCornerShape(radius)),
        contentAlignment = Alignment.Center,
    ) {
        if (favicon != null) {
            Image(favicon, contentDescription = null, Modifier.size(size * 0.6f))
        } else {
            Text(
                monogram.toString(),
                color = CapiSiteTiles.text,
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight(700),
                fontSize = letterSize,
            )
        }
    }
}
