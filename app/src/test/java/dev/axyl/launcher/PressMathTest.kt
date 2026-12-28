package dev.axyl.launcher.ui

import androidx.compose.ui.geometry.Offset
import dev.axyl.launcher.ui.press.PressMath
import dev.axyl.launcher.ui.press.PressMotionSpec
import dev.axyl.launcher.ui.press.PressSheetRelease
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PressMathTest {
    @Test
    fun `pill starts at 60 percent anchored on the touch x and reaches exact final bounds`() {
        val finalLeft = 44f
        val finalRight = 298f
        val touch = 180f
        val (startLeft0, startRight0) = PressMath.pillSpan(touch, finalLeft, finalRight, bloom = 0f)
        val (startLeft, startRight) = PressMath.pillSpan(touch, finalLeft, finalRight, bloom = 0f)
        assertEquals((finalRight - finalLeft) * 0.60f, startRight - startLeft, 0.001f)
        // The bloom start point relative to the anchor keeps the 60/40 ratio around touch x.
        val startAnchor = (touch - startLeft) / (startRight - startLeft)
        val finalAnchor = (touch - finalLeft) / (finalRight - finalLeft)
        assertEquals(finalAnchor, startAnchor, 0.0001f)

        val (endLeft, endRight) = PressMath.pillSpan(touch, finalLeft, finalRight, bloom = 1f)
        assertEquals(finalLeft, endLeft, 0.001f)
        assertEquals(finalRight, endRight, 0.001f)

        val (midLeft, midRight) = PressMath.pillSpan(touch, finalLeft, finalRight, bloom = 0.5f)
        assertEquals((finalRight - finalLeft) * 0.80f, midRight - midLeft, 0.001f)
        assertEquals((startLeft0 + endLeft) * 0.5f, midLeft, 0.001f)
        assertEquals((startRight0 + endRight) * 0.5f, midRight, 0.001f)

        val (clampedLeft, clampedRight) = PressMath.pillSpan(-200f, finalLeft, finalRight, bloom = 0f)
        assertEquals(finalLeft, clampedLeft, 0.001f)
        assertEquals(finalLeft + (finalRight - finalLeft) * 0.60f, clampedRight, 0.001f)
    }

    @Test
    fun `bloom clamps out of range fractions to closed and full`() {
        val (l0, r0) = PressMath.pillSpan(100f, 44f, 298f, -1f)
        val (l1, r1) = PressMath.pillSpan(100f, 44f, 298f, 2f)
        val (closedLeft, closedRight) = PressMath.pillSpan(100f, 44f, 298f, 0f)
        assertEquals(closedLeft, l0, 0.001f)
        assertEquals(closedRight, r0, 0.001f)
        assertEquals(44f, l1, 0.001f)
        assertEquals(298f, r1, 0.001f)
    }

    @Test
    fun `hold progress is silent for 120 ms then reaches 1 at the 400 ms threshold`() {
        assertEquals(0f, PressMath.holdProgress(0L), 0.0001f)
        assertEquals(0f, PressMath.holdProgress(119L), 0.0001f)
        assertEquals(0f, PressMath.holdProgress(120L), 0.0001f)
        assertEquals(0.5f, PressMath.holdProgress(260L), 0.0001f)
        assertEquals(1f, PressMath.holdProgress(400L), 0.0001f)
        assertEquals(1f, PressMath.holdProgress(900L), 0.0001f)
    }

    @Test
    fun `quick tap launches at 100 ms from down and never earlier than release`() {
        assertEquals(60L, PressMath.tapLaunchDelayMs(1000L, 1040L))
        assertEquals(0L, PressMath.tapLaunchDelayMs(1000L, 1100L))
        assertEquals(0L, PressMath.tapLaunchDelayMs(1000L, 1300L))
        assertEquals(100L, PressMath.pillVisibleRemainingMs(1000L, 1000L))
        assertEquals(0L, PressMath.pillVisibleRemainingMs(1000L, 1120L))
        assertEquals(PressMotionSpec.TapLaunchDelayMs, PressMotionSpec.MinPillVisibleMs)
    }

    @Test
    fun `movement beyond touch slop cancels the press`() {
        val start = Offset(100f, 100f)
        assertFalse(PressMath.exceedsSlop(start, Offset(101f, 101f), 8f))
        assertTrue(PressMath.exceedsSlop(start, Offset(100f, 109f), 8f))
        assertTrue(PressMath.exceedsSlop(start, Offset(170f, 100f), 8f))
        assertFalse(PressMath.exceedsSlop(start, Offset(105.6f, 105.6f), 8f))
    }

    @Test
    fun `rounded rect hit test excludes corner cutouts on resting bounds`() {
        val w = 254f
        val h = 50f
        val r = 14f
        assertTrue(PressMath.isInsideRoundedRect(Offset(w * 0.5f, h * 0.5f), w, h, r))
        assertTrue(PressMath.isInsideRoundedRect(Offset(r, h * 0.5f), w, h, r))
        assertTrue(PressMath.isInsideRoundedRect(Offset(w - r, h * 0.5f), w, h, r))
        // Exactly on the corner arc is inside; the bounding-box corner is not.
        assertTrue(PressMath.isInsideRoundedRect(Offset(r - r * 0.707f, r - r * 0.707f), w, h, r))
        assertFalse(PressMath.isInsideRoundedRect(Offset(1f, 1f), w, h, r))
        assertFalse(PressMath.isInsideRoundedRect(Offset(w - 1f, h - 1f), w, h, r))
        assertFalse(PressMath.isInsideRoundedRect(Offset(-1f, h * 0.5f), w, h, r))
        assertFalse(PressMath.isInsideRoundedRect(Offset(w + 1f, h * 0.5f), w, h, r))
        assertFalse(PressMath.isInsideRoundedRect(Offset(w * 0.5f, h + 1f), w, h, r))
    }

    @Test
    fun `pill alpha deepens with hold progress and stays at rest in reduced motion`() {
        assertEquals(PressMotionSpec.PillRestAlpha, PressMath.pillAlpha(1f, 0f, false), 0.0001f)
        assertEquals(PressMotionSpec.PillHeldAlpha, PressMath.pillAlpha(1f, 1f, false), 0.0001f)
        assertEquals(
            (PressMotionSpec.PillRestAlpha + PressMotionSpec.PillHeldAlpha) * 0.5f,
            PressMath.pillAlpha(1f, 0.5f, false),
            0.0001f,
        )
        assertEquals(0.5f, PressMath.pillAlpha(0.5f, 1f, true), 0.0001f)
    }

    @Test
    fun `icon shrinks slightly only during hold progress and not in reduced motion`() {
        assertEquals(1f, PressMath.iconScale(0f, false), 0.0001f)
        assertEquals(PressMotionSpec.HeldIconScale, PressMath.iconScale(1f, false), 0.0001f)
        assertEquals(
            (1f + PressMotionSpec.HeldIconScale) * 0.5f,
            PressMath.iconScale(0.5f, false),
            0.0001f,
        )
        assertEquals(1f, PressMath.iconScale(1f, true), 0.0001f)
    }

    @Test
    fun `sheet translation scrim and depth are linear in sheet progress`() {
        val h = 2000f
        assertEquals(h, PressMath.sheetTranslationPx(0f, h), 0.001f)
        assertEquals(h * 0.5f, PressMath.sheetTranslationPx(0.5f, h), 0.001f)
        assertEquals(0f, PressMath.sheetTranslationPx(1f, h), 0.001f)

        assertEquals(0f, PressMath.scrimAlpha(0f), 0.0001f)
        assertEquals(PressMotionSpec.ScrimMaxAlpha, PressMath.scrimAlpha(1f), 0.0001f)
        assertEquals(PressMotionSpec.ScrimMaxAlpha * 0.68f, PressMath.scrimAlpha(0.68f), 0.0001f)

        assertEquals(0f, PressMath.depthBlurDp(0f), 0.0001f)
        assertEquals(PressMotionSpec.DepthBlurMaxDp, PressMath.depthBlurDp(1f), 0.0001f)
        assertEquals(1f, PressMath.depthScale(0f), 0.0001f)
        assertEquals(PressMotionSpec.DepthBackdropScale, PressMath.depthScale(1f), 0.0001f)
    }

    @Test
    fun `drag maps downward pixels to progress and clamps to bounds`() {
        val h = 1000f
        assertEquals(1f, PressMath.sheetProgressForDrag(1f, 0f, h), 0.0001f)
        assertEquals(0.7f, PressMath.sheetProgressForDrag(1f, 300f, h), 0.0001f)
        assertEquals(0f, PressMath.sheetProgressForDrag(1f, 1500f, h), 0.0001f)
        assertEquals(1f, PressMath.sheetProgressForDrag(1f, -200f, h), 0.0001f)
        assertEquals(0.5f, PressMath.sheetProgressForDrag(0.5f, 0f, 0f), 0.0001f)
    }

    @Test
    fun `sheet release dismisses on a downward flick or past the 55 percent threshold`() {
        assertEquals(
            PressSheetRelease.Dismiss,
            PressMath.sheetRelease(0f, 0f),
        )
        assertEquals(
            PressSheetRelease.Dismiss,
            PressMath.sheetRelease(0.8f, PressMotionSpec.DismissVelocityDpPerSec + 1f),
        )
        assertEquals(
            PressSheetRelease.Dismiss,
            PressMath.sheetRelease(PressMotionSpec.DismissProgressThreshold - 0.01f, 0f),
        )
        assertEquals(
            PressSheetRelease.Restore,
            PressMath.sheetRelease(PressMotionSpec.DismissProgressThreshold, 0f),
        )
        assertEquals(
            PressSheetRelease.Restore,
            PressMath.sheetRelease(1f, PressMotionSpec.DismissVelocityDpPerSec),
        )
        assertEquals(
            PressSheetRelease.Restore,
            PressMath.sheetRelease(0.9f, -1500f),
        )
    }

    @Test
    fun `sheet uses the ember palette instead of the legacy blue sheet`() {
        assertEquals(dev.axyl.launcher.EmberPalette.Bg, PressMotionSpec.ScrimColor)
        assertEquals(dev.axyl.launcher.Tuning.SheetBackground, PressMotionSpec.SheetColor)
        assertEquals(dev.axyl.launcher.Tuning.SheetCard, PressMotionSpec.ActionRowColor)
        assertEquals(dev.axyl.launcher.Tuning.SheetText, PressMotionSpec.SheetTitleColor)
        assertEquals(dev.axyl.launcher.Tuning.SheetTextSecondary, PressMotionSpec.SheetTrailingColor)
        assertEquals(dev.axyl.launcher.Tuning.DefaultAccentColor, PressMotionSpec.ActionIconBackground)
        assertEquals(dev.axyl.launcher.Tuning.DefaultAccentColor, PressMotionSpec.PillColor)
        assertEquals(
            dev.axyl.launcher.EmberPalette.Bg,
            PressMotionSpec.ActionIconGlyph,
        )
    }

    @Test
    fun `accented sheet colors derive from the selected accent`() {
        val custom = androidx.compose.ui.graphics.Color(0xFF5C9CF5)
        assertEquals(
            PressMotionSpec.actionRowHighlightColor(custom),
            androidx.compose.ui.graphics.lerp(
                PressMotionSpec.ActionRowColor,
                custom,
                PressMotionSpec.ActionRowHighlightAccentFraction,
            ),
        )
        assertEquals(
            dev.axyl.launcher.ui.contentColorOn(custom),
            PressMotionSpec.actionIconGlyphColor(custom),
        )
    }

    @Test
    fun `action rows stagger 25 ms apart starting at zero`() {
        assertEquals(0L, PressMath.actionRevealDelayMs(0))
        assertEquals(25L, PressMath.actionRevealDelayMs(1))
        assertEquals(150L, PressMath.actionRevealDelayMs(6))
        assertEquals(0L, PressMath.actionRevealDelayMs(-3))
        assertEquals(25L, PressMotionSpec.ActionStaggerStepMs)
    }
}
