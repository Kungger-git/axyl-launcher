package dev.axyl.launcher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import dev.axyl.launcher.EmberPalette

private val AxylColorScheme = darkColorScheme(
    primary = EmberPalette.Accent,
    onPrimary = EmberPalette.Bg,
    primaryContainer = EmberPalette.BgElem,
    onPrimaryContainer = EmberPalette.Fg,
    secondary = EmberPalette.Secondary,
    onSecondary = EmberPalette.BrightWhite,
    tertiary = EmberPalette.AccentAlt,
    onTertiary = EmberPalette.BrightWhite,
    background = EmberPalette.Bg,
    onBackground = EmberPalette.Fg,
    surface = EmberPalette.BgPanel,
    onSurface = EmberPalette.Fg,
    surfaceVariant = EmberPalette.BgElem,
    onSurfaceVariant = EmberPalette.FgMuted,
    error = EmberPalette.Red,
    onError = EmberPalette.BrightWhite,
)

@Composable
fun AxylTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AxylColorScheme, content = content)
}
