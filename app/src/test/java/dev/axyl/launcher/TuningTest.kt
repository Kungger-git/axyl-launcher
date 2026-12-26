package dev.axyl.launcher

import androidx.compose.ui.graphics.Color
import dev.axyl.launcher.ui.contentColorOn
import org.junit.Assert.assertEquals
import org.junit.Test

class TuningTest {
    @Test
    fun `ember palette matches the default design tokens`() {
        assertEquals(0xFF0A0A0A.toInt(), EmberPalette.BgArgb)
        assertEquals(0xFF141414.toInt(), EmberPalette.BgPanelArgb)
        assertEquals(0xFF1E1E1E.toInt(), EmberPalette.BgElemArgb)
        assertEquals(0xFF4E4E4E.toInt(), EmberPalette.OverlayArgb)
        assertEquals(0xFF2A2A2A.toInt(), EmberPalette.BorderArgb)
        assertEquals(0xFF5A5A5A.toInt(), EmberPalette.ScrollbarArgb)
        assertEquals(0xFFEEEEEE.toInt(), EmberPalette.FgArgb)
        assertEquals(0xFF808080.toInt(), EmberPalette.FgMutedArgb)
        assertEquals(0xFFFAB283.toInt(), EmberPalette.AccentArgb)
        assertEquals(0xFF5C9CF5.toInt(), EmberPalette.SecondaryArgb)
        assertEquals(0xFF9D7CD8.toInt(), EmberPalette.AccentAltArgb)
        assertEquals(0xFFE06C75.toInt(), EmberPalette.RedArgb)
        assertEquals(0xFF7FD88F.toInt(), EmberPalette.GreenArgb)
        assertEquals(0xFFF8C17B.toInt(), EmberPalette.YellowArgb)
        assertEquals(0xFFF5A742.toInt(), EmberPalette.OrangeArgb)
        assertEquals(0xFF56B6C2.toInt(), EmberPalette.CyanArgb)
        assertEquals(0xFFE9989E.toInt(), EmberPalette.BrightRedArgb)
        assertEquals(0xFFA5E4B1.toInt(), EmberPalette.BrightGreenArgb)
        assertEquals(0xFFFAD4A3.toInt(), EmberPalette.BrightYellowArgb)
        assertEquals(0xFF8DBAF8.toInt(), EmberPalette.BrightBlueArgb)
        assertEquals(0xFFBAA3E4.toInt(), EmberPalette.BrightPurpleArgb)
        assertEquals(0xFF89CCD4.toInt(), EmberPalette.BrightCyanArgb)
        assertEquals(0xFFFFFFFF.toInt(), EmberPalette.BrightWhiteArgb)
        assertEquals(0xFF4E4E4E.toInt(), EmberPalette.BrightBlackArgb)
    }

    @Test
    fun `ember is the default accent and semantic colors derive from it`() {
        assertEquals(EmberPalette.AccentArgb, Tuning.DefaultAccentArgb)
        assertEquals(9, Tuning.AccentPresets.size)
        assertEquals("Ember", Tuning.AccentPresets.first().name)
        assertEquals(EmberPalette.AccentArgb, Tuning.AccentPresets.first().argb)
        assertEquals(EmberPalette.Bg, Tuning.SheetBackground)
        assertEquals(EmberPalette.BgPanel, Tuning.SheetCard)
        assertEquals(EmberPalette.Fg, Tuning.SheetText)
        assertEquals(EmberPalette.FgMuted, Tuning.SheetTextSecondary)
        assertEquals(Tuning.DefaultAccentColor, Tuning.SheetSwitchTrackOn)
        assertEquals(EmberPalette.BgElem, Tuning.SheetChipIdle)
        assertEquals(EmberPalette.Overlay, Tuning.SheetSwitchTrackOff)
        assertEquals(EmberPalette.Red, Tuning.ContextMenuDestructive)
    }

    @Test
    fun `accent foregrounds use near black or off white by contrast`() {
        assertEquals(Tuning.SheetBackground, contentColorOn(EmberPalette.Accent))
        // Every bundled accent is light enough that near-black gives the stronger contrast.
        Tuning.AccentPresets.forEach { preset ->
            assertEquals(preset.name, Tuning.SheetBackground, contentColorOn(Color(preset.argb)))
        }
        assertEquals(Tuning.TextPrimary, contentColorOn(Color(0xFF101010)))
    }

    @Test
    fun `reference viewport scales to one`() {
        assertEquals(1f, Tuning.layoutScale(384f, 832f), 0.0001f)
    }

    @Test
    fun `smaller phone scales by its tighter axis`() {
        assertEquals(360f / 384f, Tuning.layoutScale(360f, 800f), 0.0001f)
    }

    @Test
    fun `scale is clamped on very large and degenerate viewports`() {
        assertEquals(Tuning.MaxLayoutScale, Tuning.layoutScale(2000f, 4000f), 0.0001f)
        assertEquals(1f, Tuning.layoutScale(0f, 0f), 0.0001f)
    }

    @Test
    fun `reference measurements match the brief`() {
        assertEquals(40.6f, Tuning.ClockLeftDp, 0f)
        assertEquals(47.5f, Tuning.ClockFontSizeSp, 0f)
        assertEquals(48.3f, Tuning.DateLeftDp, 0f)
        assertEquals(16f, Tuning.FavoriteLabelFontSizeSp, 0f)
        assertEquals(56.3f, Tuning.FavoriteRowHeightDp, 0f)
        assertEquals(38f, Tuning.FavoriteIconSizeDp, 0f)
        assertEquals(
            110f,
            Tuning.FavoritesLeftDp + Tuning.FavoriteIconSizeDp + Tuning.FavoriteLabelGapDp,
            0f,
        )
        // Row 0's icon top is the measured 294.5 dp (56.3 dp rows round to 294.45 dp).
        assertEquals(
            294.5f,
            Tuning.FavoritesTopDp + (Tuning.FavoriteRowHeightDp - Tuning.FavoriteIconSizeDp) / 2f,
            0.06f,
        )
    }
}
