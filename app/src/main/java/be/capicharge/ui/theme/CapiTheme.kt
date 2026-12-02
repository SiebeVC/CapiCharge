package be.capicharge.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

val LocalCapiColors = staticCompositionLocalOf { CapiDark }

/** The capicharge colours of the current theme. */
object Capi {
    val colors: CapiColors
        @Composable get() = LocalCapiColors.current
}

/**
 * Applies the design: [CapiDark] by default, [CapiLight] in light mode (on the car screen this
 * follows `CarContext.isDarkMode`, P7.1). Material 3 components get matching colours.
 */
@Composable
fun CapiTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) CapiDark else CapiLight
    val material = if (dark) {
        darkColorScheme(
            primary = colors.accent, onPrimary = colors.onAccent,
            background = colors.bg, onBackground = colors.text,
            surface = colors.surface, onSurface = colors.text,
            surfaceVariant = colors.surfaceRaised, onSurfaceVariant = colors.textSecondary,
            outline = colors.borderStrong, outlineVariant = colors.border,
        )
    } else {
        lightColorScheme(
            primary = colors.accent, onPrimary = colors.onAccent,
            background = colors.bg, onBackground = colors.text,
            surface = colors.surface, onSurface = colors.text,
            surfaceVariant = colors.surfaceRaised, onSurfaceVariant = colors.textSecondary,
            outline = colors.borderStrong, outlineVariant = colors.border,
        )
    }
    CompositionLocalProvider(LocalCapiColors provides colors) {
        MaterialTheme(colorScheme = material, content = content)
    }
}
