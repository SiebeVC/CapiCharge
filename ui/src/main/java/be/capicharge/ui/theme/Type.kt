package be.capicharge.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import be.capicharge.ui.R

// Type tokens from docs/design/design/tokens.json ("font" and "type"). Sizes are the design's
// px values at 1920 x 720, used as sp; scaling to real car screens is checked in P7.4.

private fun variableFont(res: Int, vararg weights: Int): List<Font> = weights.map { w ->
    Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
}

val SpaceGrotesk = FontFamily(variableFont(R.font.space_grotesk, 500, 600, 700))
val Inter = FontFamily(variableFont(R.font.inter, 400, 500, 600))
val Newsreader = FontFamily(variableFont(R.font.newsreader, 400, 500))

object CapiType {
    val display = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight(600), fontSize = 58.sp, letterSpacing = (-0.035).em)
    val screenTitle = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight(600), fontSize = 40.sp, letterSpacing = (-0.03).em)
    val cardTitle = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight(600), fontSize = 24.sp)
    val wordmark = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight(700), fontSize = 26.sp, letterSpacing = (-0.02).em)
    val body = TextStyle(fontFamily = Inter, fontWeight = FontWeight(500), fontSize = 19.sp)
    val button = TextStyle(fontFamily = Inter, fontWeight = FontWeight(600), fontSize = 19.sp)
    val searchInput = TextStyle(fontFamily = Inter, fontWeight = FontWeight(400), fontSize = 26.sp)
    val caption = TextStyle(fontFamily = Inter, fontWeight = FontWeight(400), fontSize = 15.sp)

    /** Uppercase this label's text yourself; TextStyle can't. */
    val sectionLabel = TextStyle(fontFamily = Inter, fontWeight = FontWeight(600), fontSize = 15.sp, letterSpacing = 0.14.em)
    val readerTitle = TextStyle(fontFamily = Newsreader, fontWeight = FontWeight(500), fontSize = 54.sp)
    val readerBody = TextStyle(fontFamily = Newsreader, fontWeight = FontWeight(400), fontSize = 27.sp, lineHeight = 1.55.em)
}
