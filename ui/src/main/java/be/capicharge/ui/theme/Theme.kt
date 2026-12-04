// capicharge design tokens for Jetpack Compose.
// Copied from docs/design/design/Theme.kt. Source of truth: docs/design/design/tokens.json.
package be.capicharge.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class CapiColors(
    val bg: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val field: Color,
    val control: Color,
    val border: Color,
    val borderStrong: Color,
    val track: Color,
    val text: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textDisabled: Color,
    val accent: Color,
    val onAccent: Color,
    val warning: Color,
)

val CapiDark = CapiColors(
    bg = Color(0xFF0A0C10),
    surface = Color(0xFF12161D),
    surfaceRaised = Color(0xFF1A1F28),
    field = Color(0xFF151A22),
    control = Color(0xFF1F2530),
    border = Color(0xFF222833),
    borderStrong = Color(0xFF2E3542),
    track = Color(0xFF2A313D),
    text = Color(0xFFF2F4F8),
    textSecondary = Color(0xFFAEB6C4),
    textMuted = Color(0xFF9AA3B2),
    textDisabled = Color(0xFF5B6473),
    accent = Color(0xFF6EE7D8),
    onAccent = Color(0xFF06201C),
    warning = Color(0xFFFFC56B),
)

val CapiLight = CapiColors(
    bg = Color(0xFFF3F5F8),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFEEF1F5),
    field = Color(0xFFFFFFFF),
    control = Color(0xFFE9EDF2),
    border = Color(0xFFE1E5EB),
    borderStrong = Color(0xFFD5DBE3),
    track = Color(0xFFDCE1E8),
    text = Color(0xFF12151B),
    textSecondary = Color(0xFF4A5260),
    textMuted = Color(0xFF5B6472),
    textDisabled = Color(0xFFA9B0BB),
    accent = Color(0xFF12A594),
    onAccent = Color(0xFF06201C),
    warning = Color(0xFF8A5A00),
)

object CapiSiteTiles {
    val colors = listOf(
        Color(0xFFFF8A7A), Color(0xFFE8ECF2), Color(0xFF6EE7D8), Color(0xFF7DB8FF),
        Color(0xFFFFB38A), Color(0xFFA99BFF), Color(0xFFC9D1DC), Color(0xFFFFC56B),
    )
    val text = Color(0xFF0A0C10)
}

object CapiReader {
    val paper = Color(0xFFF4F1EA)
    val ink = Color(0xFF1B1C1F)
    val body = Color(0xFF2A2B2F)
    val label = Color(0xFF5C5A54)
}

object CapiShape {
    val button = 20.dp
    val buttonLarge = 24.dp
    val card = 26.dp
    val cardLarge = 30.dp
    val panel = 32.dp
    val logoTile = 18.dp
}

object CapiSize {
    val minTouch = 64.dp
    val control = 72.dp
    val controlLarge = 96.dp
    val primaryPlay = 132.dp
    val searchBar = 96.dp
    val navRail = 104.dp
}
