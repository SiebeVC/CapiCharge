package be.capicharge.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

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
