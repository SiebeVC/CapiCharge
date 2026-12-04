package be.capicharge.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/**
 * Brand colours from `tokens.json` (`color.wordmark`) that the design's `Theme.kt` doesn't carry:
 * the gradient of "charge" in the wordmark, mint on dark and teal on light backgrounds.
 */
object CapiWordmark {
    val dark = listOf(Color(0xFFB4FFF6), Color(0xFF6EE7D8), Color(0xFF22B3A2))
    val light = listOf(Color(0xFF22C7B3), Color(0xFF12A594), Color(0xFF0B7A6E))

    /** Top-to-bottom gradient for "charge" in the current theme. */
    val brush: Brush
        @Composable get() = Brush.verticalGradient(if (Capi.colors == CapiDark) dark else light)
}

/**
 * The design's only shadow (`tokens.json` `shadow.searchBar`): under the Home search bar.
 * Everything else uses borders.
 */
object CapiShadow {
    val searchBarDark = Shadow(radius = 50.dp, color = Color(0f, 0f, 0f, 0.35f), offset = DpOffset(0.dp, 20.dp))
    val searchBarLight = Shadow(radius = 40.dp, color = Color(20, 30, 45).copy(alpha = 0.10f), offset = DpOffset(0.dp, 16.dp))

    val searchBar: Shadow
        @Composable get() = if (Capi.colors == CapiDark) searchBarDark else searchBarLight
}
