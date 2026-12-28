package dev.axyl.launcher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import dev.axyl.launcher.EmberPalette
import dev.axyl.launcher.Tuning

private fun axylColorScheme(primaryText: Color, secondaryText: Color) = darkColorScheme(
    primary = EmberPalette.Accent,
    onPrimary = EmberPalette.Bg,
    primaryContainer = EmberPalette.BgElem,
    onPrimaryContainer = primaryText,
    secondary = EmberPalette.Secondary,
    onSecondary = EmberPalette.BrightWhite,
    tertiary = EmberPalette.AccentAlt,
    onTertiary = EmberPalette.BrightWhite,
    background = EmberPalette.Bg,
    onBackground = primaryText,
    surface = EmberPalette.BgPanel,
    onSurface = primaryText,
    surfaceVariant = EmberPalette.BgElem,
    onSurfaceVariant = secondaryText,
    error = EmberPalette.Red,
    onError = EmberPalette.BrightWhite,
)

/** Live text/icon colors. High contrast keeps the Ember look while lifting secondary copy. */
@Immutable
data class AxylTextColors(
    val primary: Color = Tuning.SheetText,
    val secondary: Color = Tuning.SheetTextSecondary,
)

val LocalAxylText = staticCompositionLocalOf { AxylTextColors() }

/** Primary text/icon color honoring the optional Text contrast setting. */
val axylPrimaryText: Color
    @Composable @ReadOnlyComposable get() = LocalAxylText.current.primary

/** Secondary text color honoring the optional Text contrast setting. */
val axylSecondaryText: Color
    @Composable @ReadOnlyComposable get() = LocalAxylText.current.secondary

@Composable
fun AxylTheme(textContrast: Boolean = false, content: @Composable () -> Unit) {
    val colors = remember(textContrast) {
        if (textContrast) {
            AxylTextColors(
                primary = Tuning.TextHighContrastPrimary,
                secondary = Tuning.TextHighContrastSecondary,
            )
        } else {
            AxylTextColors()
        }
    }
    val scheme = remember(colors) { axylColorScheme(colors.primary, colors.secondary) }
    CompositionLocalProvider(LocalAxylText provides colors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
