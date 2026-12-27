package dev.axyl.launcher

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.graphics.Color
import kotlin.math.min

/**
 * Axyl "ember" default palette: source of truth is the `ember` design in
 * `~/.config/theme/designs.json` (rendered by `~/.config/theme/render.py`).
 * Semantic UI colors below derive from these tokens so the default scheme stays in sync.
 */
object EmberPalette {
    val BgArgb = 0xFF0A0A0A.toInt()
    val BgPanelArgb = 0xFF141414.toInt()
    val BgElemArgb = 0xFF1E1E1E.toInt()
    val OverlayArgb = 0xFF4E4E4E.toInt()
    val BorderArgb = 0xFF2A2A2A.toInt()
    val ScrollbarArgb = 0xFF5A5A5A.toInt()
    val FgArgb = 0xFFEEEEEE.toInt()
    val FgMutedArgb = 0xFF808080.toInt()
    val AccentArgb = 0xFFFAB283.toInt()
    val SecondaryArgb = 0xFF5C9CF5.toInt()
    val AccentAltArgb = 0xFF9D7CD8.toInt()
    val RedArgb = 0xFFE06C75.toInt()
    val GreenArgb = 0xFF7FD88F.toInt()
    val YellowArgb = 0xFFF8C17B.toInt()
    val OrangeArgb = 0xFFF5A742.toInt()
    val CyanArgb = 0xFF56B6C2.toInt()
    val BrightRedArgb = 0xFFE9989E.toInt()
    val BrightGreenArgb = 0xFFA5E4B1.toInt()
    val BrightYellowArgb = 0xFFFAD4A3.toInt()
    val BrightBlueArgb = 0xFF8DBAF8.toInt()
    val BrightPurpleArgb = 0xFFBAA3E4.toInt()
    val BrightCyanArgb = 0xFF89CCD4.toInt()
    val BrightWhiteArgb = 0xFFFFFFFF.toInt()
    val BrightBlackArgb = 0xFF4E4E4E.toInt()

    val Bg = Color(BgArgb)
    val BgPanel = Color(BgPanelArgb)
    val BgElem = Color(BgElemArgb)
    val Overlay = Color(OverlayArgb)
    val Border = Color(BorderArgb)
    val Scrollbar = Color(ScrollbarArgb)
    val Fg = Color(FgArgb)
    val FgMuted = Color(FgMutedArgb)
    val Accent = Color(AccentArgb)
    val Secondary = Color(SecondaryArgb)
    val AccentAlt = Color(AccentAltArgb)
    val Red = Color(RedArgb)
    val Green = Color(GreenArgb)
    val Yellow = Color(YellowArgb)
    val Orange = Color(OrangeArgb)
    val Cyan = Color(CyanArgb)
    val BrightRed = Color(BrightRedArgb)
    val BrightGreen = Color(BrightGreenArgb)
    val BrightYellow = Color(BrightYellowArgb)
    val BrightBlue = Color(BrightBlueArgb)
    val BrightPurple = Color(BrightPurpleArgb)
    val BrightCyan = Color(BrightCyanArgb)
    val BrightWhite = Color(BrightWhiteArgb)
    val BrightBlack = Color(BrightBlackArgb)
}

/**
 * Every measured dimension, curve parameter, motion duration and palette entry lives here.
 *
 * Layout numbers were measured from the supplied reference sheet (each panel is 360 x 780 px
 * on a 384 x 832 dp screen, i.e. 0.9375 px per dp) and are expressed in design dp/sp at a
 * scale of 1.0 on a 384 x 832 dp viewport.
 */
object Tuning {
    // ---------------------------------------------------------------- reference viewport
    const val DesignWidthDp = 384f
    const val DesignHeightDp = 832f
    const val LandscapeDesignWidthDp = 832f
    const val LandscapeDesignHeightDp = 384f
    const val MinLayoutScale = 0.5f
    const val MaxLayoutScale = 1.35f

    fun isLandscape(widthDp: Float, heightDp: Float): Boolean = widthDp > heightDp

    /**
     * Scale from the relevant reference viewport. Portrait keeps the original 384 x 832 dp
     * scale (including its 0.5..1.35 clamp); landscape uses the 384 dp-tall physical design
     * so controls stay at normal phone dp/sp sizes instead of shrinking to half.
     */
    fun layoutScale(widthDp: Float, heightDp: Float): Float {
        if (widthDp <= 0f || heightDp <= 0f) return 1f
        if (isLandscape(widthDp, heightDp)) return landscapeScale(widthDp, heightDp)
        return min(widthDp / DesignWidthDp, heightDp / DesignHeightDp)
            .coerceIn(MinLayoutScale, MaxLayoutScale)
    }

    /** Landscape is designed directly in physical dp at 384 dp tall; it never shrinks to 0.5. */
    fun landscapeScale(widthDp: Float, heightDp: Float): Float {
        if (widthDp <= 0f || heightDp <= 0f) return 1f
        return 1f
    }

    // ---------------------------------------------------------------- accessible touch sizing
    const val MinTouchDp = 48f
    const val MinTouchGapDp = 2f

    // ---------------------------------------------------------------- responsive landscape
    // Two-pane Home: clock + favorites in the primary pane, glance + media in the secondary,
    // separated from the trailing-side rail strip by safe insets. All values are physical dp.
    const val LandscapeMinTouchDp = MinTouchDp
    const val LandscapeRailReserveDp = 48f
    const val LandscapeRailVerticalInsetDp = 8f
    const val LandscapeRailGlyphPitchFactor = 0.9f
    const val LandscapeRailMinFontSizeSp = 11f
    const val LandscapeRailMaxFontSizeSp = 16.5f
    const val LandscapePaneGapDp = 16f
    const val LandscapePrimaryPaneFraction = 0.52f
    const val LandscapePanePaddingDp = 20f
    const val LandscapeClockTopDp = 2f
    const val LandscapeDateTopDp = 64f
    const val LandscapeClockPressTopDp = 2f
    const val LandscapeClockPressHeightDp = 60f
    const val LandscapeDatePressTopDp = 62f
    const val LandscapeDatePressHeightDp = 26f
    const val LandscapeSearchButtonTopDp = 8f
    const val LandscapeSearchButtonMarginDp = 20f
    // 2 dp below the landscape date press target (top 62 + 48 dp minimum = 110 dp).
    const val LandscapeFavoritesTopDp = 112f
    const val LandscapeFavoritesColumnGapDp = 12f
    const val LandscapeIconLabelGapDp = 12f
    const val LandscapeListRowLeftDp = 20f
    const val LandscapeSectionTopPaddingDp = 10f
    const val LandscapeSectionBottomPaddingDp = 10f
    const val LandscapeSectionHeaderBlockDp = 32f
    const val LandscapeSectionSidePaddingDp = 20f
    const val LandscapeLauncherRowMaxWidthDp = 460f
    const val LandscapeGlanceTopDp = 10f
    const val LandscapeMediaCardBottomPaddingDp = 12f
    const val LandscapeWidgetsTabSizeDp = 48f

    // Centered, capped-width overlays in landscape.
    const val LandscapeOverlaySideMarginDp = 24f
    const val LandscapeSheetMaxWidthDp = 640f
    const val LandscapeSearchMaxWidthDp = 560f
    const val LandscapeTodayMaxWidthDp = 620f
    const val LandscapeWidgetsPanelMaxWidthDp = 600f
    const val LandscapeContextMenuMaxWidthDp = 368f
    const val LandscapeSearchTopPaddingDp = 4f
    const val LandscapeSearchBottomGapDp = 4f
    const val LandscapeTodayTopPaddingDp = 8f
    const val LandscapeTodayBottomPaddingDp = 8f
    const val LandscapeWidgetsPanelTopPaddingDp = 12f
    const val LandscapeWidgetsPanelBottomPaddingDp = 12f
    const val LandscapeSettingsTwoColumnMinWidthDp = 520f
    const val LandscapeSheetHeaderHeightDp = 64f
    const val LandscapeSheetTitleTopDp = 17f
    const val LandscapeSheetBackTouchTopDp = 8f
    const val LandscapeSheetContentTopDp = 64f
    const val LandscapeSheetBottomPaddingDp = 24f
    const val LandscapeSheetRowStartPaddingDp = 12f
    const val LandscapeSheetRowEndPaddingDp = 8f
    const val LandscapeSheetIconTextGapDp = 6f
    const val LandscapeSheetSideMarginDp = 20f
    const val LandscapeSheetRowTitleFontSizeSp = 15f

    // ---------------------------------------------------------------- clock + date
    // X positions are text-box origins; Nunito's "1" has a ~6.3 dp left bearing while "S" has
    // ~0.8 dp, so the date origin sits right of the clock origin even though both inks line up
    // near 46-49 dp on the sheet.
    const val ClockLeftDp = 40.6f
    // Line-box tops. Nunito's ascent puts the digit ink ~14 dp below the 47.5 sp line top.
    const val ClockTopDp = 193.6f
    const val ClockFontSizeSp = 47.5f
    const val DateLeftDp = 48.3f
    const val DateTopDp = 254.75f
    const val DateFontSizeSp = 16f

    const val ClockLongPressLeftDp = 32f
    const val ClockLongPressTopDp = 181.5f
    const val ClockLongPressWidthDp = 230f
    const val ClockLongPressHeightDp = 97f

    // Fixed clock slot and themeable clock system.
    const val ClockSizeMinScale = 0.8f
    const val ClockSizeMaxScale = 1.25f
    const val ClockSizeStep = 0.05f
    const val ClockSlotSideInsetDp = 16f
    const val ClockSlotTopClearanceDp = 6f
    const val ClockSlotMinTopDp = 44f
    const val ClockSlotBottomGapDp = 4f
    // Non-Terminal styles fit inside this centered optical column so they never reach the
    // search button in the top corner, even with enlarged system fonts.
    const val ClockContentMaxWidthDp = 220f
    const val ClockStyleCrossfadeMs = 180
    const val ClockPickerPreviewMaxWidthDp = 286f
    const val ClockPickerPreviewMaxHeightDp = 292f
    // Telemetry accents: two restrained hues beside the user accent pivot.
    val TelemetryTeal = Color(0xFF4FA39D)
    val TelemetryAmber = Color(0xFFE2A03F)
    val TelemetrySage = Color(0xFFA9B8A8)
    val TelemetryObsidian = Color(0xFF0A0A0A)
    const val ClockPickerPageGapDp = 14f
    const val ClockPickerCornerDp = 26f
    const val ClockPickerControlCornerDp = 28f
    const val ClockPickerHorizontalPaddingDp = 20f
    const val ClockPickerTopPaddingDp = 12f
    const val ClockPickerBottomPaddingDp = 22f
    const val ClockPickerControlMaxWidthDp = 520f
    const val ClockPickerLandscapeControlsWidthDp = 340f
    const val ClockPickerPreviewLabelGapDp = 10f

    // ---------------------------------------------------------------- favorites
    // Rows are 56.3 dp apart with a 38 dp icon centred: row 0 icon top = ~294.5 dp, matching
    // the sheet's measured row pitch.
    const val FavoritesTopDp = 285.3f
    const val FavoritesLeftDp = 49f
    const val FavoriteRowHeightDp = 56.3f
    const val FavoriteIconSizeDp = 38f
    const val FavoriteLabelGapDp = 23f // 49 + 38 + 23 = 110 dp label origin
    const val FavoriteLabelFontSizeSp = 16f
    const val FavoriteLabelOffsetYDp = 0.75f
    const val FavoriteLabelMaxWidthDp = 214f
    const val FavoriteIconCornerFraction = 0.24f
    const val DefaultFavoriteCount = 8
    const val IconRenderSizePx = 160

    // ---------------------------------------------------------------- Home folders
    // A folder row occupies the same slot as an app row, so only its tray internals and modal
    // sheet use these values. Fractions are relative to the Home icon size.
    const val FolderTileCornerFraction = 0.28f
    const val FolderTileFillAlpha = 0.14f
    const val FolderTileBorderAlpha = 0.30f
    const val FolderTileBorderWidthDp = 1f
    const val FolderPreviewMaxIcons = 4
    const val FolderPreviewOverflowAfter = 3
    const val FolderSingleLeft = 0.25f
    const val FolderSingleTop = 0.25f
    const val FolderSingleSize = 0.50f
    const val FolderPairLeft = 0.08f
    const val FolderPairSecondLeft = 0.52f
    const val FolderPairTop = 0.29f
    const val FolderPairSize = 0.40f
    const val FolderTrioTopLeft = 0.33f
    const val FolderTrioTop = 0.08f
    const val FolderTrioTopSize = 0.34f
    const val FolderTrioBottomLeft = 0.10f
    const val FolderTrioBottomSecondLeft = 0.56f
    const val FolderTrioBottom = 0.56f
    const val FolderTrioBottomSize = 0.34f
    const val FolderQuadLeft = 0.10f
    const val FolderQuadSecondLeft = 0.56f
    const val FolderQuadTop = 0.10f
    const val FolderQuadSecondTop = 0.56f
    const val FolderQuadSize = 0.34f
    const val FolderOverflowFontSizeSp = 10.5f
    const val FolderGridBadgeOffsetDp = 4f
    const val FolderPanelMaxWidthDp = 344f
    const val FolderPanelLandscapeMaxWidthDp = 420f
    const val FolderPanelSideMarginDp = 24f
    const val FolderPanelTopMarginDp = 20f
    const val FolderPanelCornerDp = 32f
    const val FolderPanelHeaderHeightDp = 68f
    const val FolderPanelHeaderPaddingDp = 20f
    const val FolderPanelHeaderTitleFontSizeSp = 21f
    const val FolderPanelHeaderCountFontSizeSp = 13f
    const val FolderPanelHeaderGapDp = 2f
    const val FolderPanelActionSizeDp = 48f
    const val FolderPanelActionGlyphDp = 20f
    const val FolderPanelGridSidePaddingDp = 18f
    const val FolderPanelGridTopPaddingDp = 2f
    const val FolderPanelGridBottomPaddingDp = 24f
    const val FolderPanelColumnGapDp = 12f
    const val FolderPanelRowGapDp = 20f
    const val FolderPanelMaxHeightFraction = 0.72f
    const val FolderPanelLargeFontScale = 1.35f
    const val FolderPanelWideFontScale = 1.25f
    const val FolderPanelWideFontScaleForFour = 1.20f
    const val FolderPanelNarrowFontScale = 1.55f
    const val FolderPanelWideColumns = 4
    const val FolderPanelColumns = 3
    const val FolderPanelNarrowColumns = 2
    const val FolderGridIconMaxDp = 58f
    const val FolderGridLabelFontSizeSp = 12.5f
    const val FolderGridLabelMinFontSizeSp = 11f
    const val FolderGridLabelGapDp = 9f
    const val FolderGridLabelLineHeightSp = 16f
    const val FolderPickerMaxWidthDp = 336f
    const val FolderPickerMaxHeightFraction = 0.62f
    const val FolderPickerCornerDp = 28f
    const val FolderPickerPaddingDp = 18f
    const val FolderPickerTitleFontSizeSp = 18f
    const val FolderPickerSubtitleFontSizeSp = 13f
    const val FolderPickerRowHeightDp = 56f
    const val FolderPickerRowGapDp = 6f
    const val FolderPickerRowPaddingDp = 12f
    const val FolderPickerIconSizeDp = 34f
    const val FolderDialogMaxWidthDp = 320f
    const val FolderDialogCornerDp = 28f
    const val FolderDialogPaddingDp = 22f
    const val FolderDialogTitleFontSizeSp = 20f
    const val FolderDialogBodyFontSizeSp = 14f
    const val FolderDialogFieldHeightDp = 48f
    const val FolderDialogFieldFontSizeSp = 16f
    const val FolderDialogFieldPaddingDp = 14f
    const val FolderDialogButtonHeightDp = 48f
    const val FolderDialogButtonGapDp = 10f
    const val FolderDialogButtonFontSizeSp = 14.5f
    const val FolderDialogGapDp = 14f
    const val FolderEditorHeaderGapDp = 32f
    const val FolderScrimOpenMs = 200
    const val FolderScrimCloseMs = 160
    const val FolderReducedMotionMs = 90
    const val FolderOpenStartScale = 0.94f

    // ---------------------------------------------------------------- text treatment
    const val TextShadowBlurDp = 6f
    const val TextShadowOffsetYDp = 1.5f
    val TextPrimary = EmberPalette.Fg
    val TextShadow = EmberPalette.Bg.copy(alpha = 0.55f)
    val IconPlaceholder = EmberPalette.Fg.copy(alpha = 0.12f)

    // ---------------------------------------------------------------- A-Z rail
    // Measured on the sheet: 23 entries (star, 21 present letters, launcher ring) centred at
    // x = 354 dp, first glyph centre at y = 330, last at y = 746 (18.9 dp pitch). Smaller sets
    // keep the measured 19 dp pitch and stay centred in that same band.
    const val RailCenterFromEndDp = 30f
    const val RailTopDp = 330f
    const val RailBottomDp = 746f
    const val RailPitchDp = 19f
    const val RailGlyphFontSizeSp = 16.5f
    const val RailGlyphRestAlpha = 1f
    const val RailGlyphActiveAlpha = 1f
    // The visible column sits ~30 dp from the edge; the touch target and the system gesture
    // exclusion strip cover the full 48 dp edge strip so drags never start on the Back gesture.
    const val RailTouchWidthDp = 48f
    const val RailExclusionWidthDp = 48f
    const val RailStarRadiusDp = 6.2f
    const val RailStarStrokeDp = 1.4f
    const val RailStarInnerFraction = 0.45f
    const val RailRingRadiusDp = 2.9f
    const val RailRingStrokeDp = 1.1f
    // Optical nudge so the measured ink centres land on the rail positions (calibrated on device).
    const val RailGlyphOffsetYDp = 0.5f

    // ---------------------------------------------------------------- accent scrubber bubble
    // 44 dp accent circle (ember #FAB283 by default), ~35 dp left of the selected (displaced)
    // glyph; its letter is ~28 sp and the star/gear icons are ~15-16 dp across. It follows the
    // finger's Y continuously.
    const val ScrubberDiameterDp = 44f
    const val ScrubberOffsetLeftDp = 35f
    const val ScrubberTextSizeSp = 28f
    const val ScrubberStarRadiusDp = 10.4f
    const val ScrubberStarStrokeDp = 2.0f
    const val ScrubberGearOuterRadiusDp = 10f
    const val ScrubberGearInnerRadiusDp = 7.1f
    const val ScrubberGearHoleRadiusDp = 3.5f
    const val ScrubberInStartScale = 0.55f
    const val ScrubberGlyphOffsetYDp = 0.5f
    val DefaultAccentArgb = EmberPalette.AccentArgb
    val DefaultAccentColor = EmberPalette.Accent
    val AccentPresets = listOf(
        AccentPreset("Ember", EmberPalette.AccentArgb),
        AccentPreset("Blue", 0xFF4F6FCF.toInt()),
        AccentPreset("Teal", 0xFF2FA8A0.toInt()),
        AccentPreset("Violet", 0xFF8B6FE8.toInt()),
        AccentPreset("Rose", 0xFFE05D8A.toInt()),
        AccentPreset("Amber", 0xFFE2A03F.toInt()),
        AccentPreset("Green", 0xFF4CAF7A.toInt()),
        AccentPreset("Coral", 0xFFE06C5A.toInt()),
        AccentPreset("Ice", 0xFF7FB2FF.toInt()),
    )

    // ---------------------------------------------------------------- wave curve
    // dx(y) = -A * exp(-(y - fingerY)^2 / (2 * sigma^2)).
    // The sheet's displaced glyphs fit A up to ~112-115 dp and sigma ~94-95 dp; A follows the
    // finger's horizontal position: 24 dp at the rail, 112 dp once 96 dp to the left of it.
    const val WaveSigmaDp = 94f
    const val WaveAmplitudeMinDp = 24f
    const val WaveAmplitudeMaxDp = 112f
    const val WaveAmplitudeFingerSpanDp = 96f

    // ---------------------------------------------------------------- letter / launcher sections
    // Header ink top is measured at y = 264 dp (20 sp); first row icon top stays at 294.5 dp,
    // identical to the favourites column. Rows use the same 56.3 dp pitch and 38 dp icons.
    const val GroupHeaderLeftDp = 48.2f // text-box origin; capital ink starts ~49.5 dp
    const val GroupHeaderTopDp = 258.4f // text-box top; 20 sp Nunito ink starts ~264 dp
    const val GroupHeaderFontSizeSp = 20f
    const val GroupHeaderBlockDp = 26.9f // first row top - header text-box top (285.3 - 258.4)
    const val GroupRowPitchDp = 56.3f
    const val GroupIconSizeDp = 38f
    const val GroupIconLeftDp = 49f
    const val GroupLabelLeftDp = 110f
    const val GroupLabelGapDp = 23f // 49 + 38 + 23 = 110 dp
    const val GroupLabelFontSizeSp = 15f
    const val GroupLabelOffsetYDp = 0.75f
    const val GroupLabelMaxWidthDp = 242f
    const val GroupListBottomDp = 800f // content bottom bound of the held section list
    const val SectionBottomMarginDp = 18f
    const val LauncherSectionTitle = "Launcher"
    const val LauncherRowWidthDp = 272f // x 49 .. 321, clear of the 48 dp rail strip
    const val LauncherRowIconGlyphDp = 22f
    const val LauncherRowChevronDp = 20f
    const val LauncherRowChevronAlpha = 0.72f
    const val LauncherRowTrailingGapDp = 8f
    const val LauncherBaseRowCount = 2
    const val RecentInstalledCount = 5
    const val LauncherHintAlpha = 0.72f
    const val LauncherEmptyHintOffsetFraction = 0.28f

    // ---------------------------------------------------------------- motion
    // Grow: 0 -> A in 180 ms ease-out. Release: hold 100 ms, then flatten in 120 ms.
    // Return to home: list fades out while clock + favourites fade in and rise 30 dp in 220 ms.
    const val DurationCircleInMs = 100
    const val DurationWaveGrowMs = 180
    const val DurationWaveHoldMs = 100
    const val DurationWaveFlattenMs = 120
    const val DurationReturnMs = 220
    const val DurationReturnRiseDp = 30f
    const val DurationSheetOpenMs = 380
    const val DurationSheetCloseMs = 220
    const val DurationSheetSettleMs = 220
    const val DurationSheetSwitchMs = 160
    const val SheetPeekFraction = 0.65f
    // Drag-to-dismiss: 30% of the visible peeked sheet, or a fast downward flick.
    const val SheetDismissFraction = 0.30f
    const val SheetDismissVelocityDpPerSec = 900f
    const val SheetSettleMidpointFraction = 0.5f

    val WaveGrowEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val BubbleInEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val WaveFlattenEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
    val ReturnEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    // Strong deceleration with no overshoot; close and settle decelerate into place.
    val SheetOpenEasing = CubicBezierEasing(0.12f, 1f, 0.24f, 1f)
    val SheetCloseEasing = CubicBezierEasing(0.25f, 0.85f, 0.25f, 1f)
    val SheetSettleEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    // ---------------------------------------------------------------- settings sheet (steps 3-4)
    // Ember: bg #0A0A0A, bg_panel #141414, bg_elem #1E1E1E, border #2A2A2A, fg #EEEEEE,
    // fg_muted #808080, overlay #4E4E4E, accent #FAB283.
    val SheetBackground = EmberPalette.Bg
    val SheetCard = EmberPalette.BgPanel
    val SheetText = EmberPalette.Fg
    val SheetTextSecondary = EmberPalette.FgMuted
    val SheetScrim = EmberPalette.Bg.copy(alpha = 0.70f)
    val SheetSwitchTrackOff = EmberPalette.Overlay
    val SheetSwitchTrackOn = EmberPalette.Accent
    val SheetSwitchThumbOff = EmberPalette.Bg
    val SheetSwitchThumbOn = EmberPalette.BrightWhite
    const val SheetTopCornerDp = 32f
    const val SheetCardCornerDp = 14f
    const val SheetSideMarginDp = 31f
    const val SheetCardGapDp = 2f
    const val SheetGroupGapDp = 24f
    const val SheetRowMinHeightDp = 65f
    const val SheetIconSizeDp = 24f
    const val SheetIconTextGapDp = 20f
    const val SheetChevronSizeDp = 20f
    // Header: sheet top -> title ink top ~39 dp, first card top 90.5 dp (measured from reference).
    const val SheetTitleFontSizeSp = 25f
    const val SheetTitleLineHeightSp = 31.5f
    const val SheetTitleLeftDp = 31f
    const val SheetTitleTopDp = 31.5f
    const val SheetContentTopDp = 90.5f
    const val SheetBackTouchLeftDp = 12f
    const val SheetBackTouchTopDp = 23.8f
    const val SheetBackTouchSizeDp = 48f
    const val SheetBackIconSizeDp = 20f
    const val SheetBackTitleLeftDp = 62f
    // Rows: 23 dp card inset, 24 dp icon, 20 dp gap, 188 dp title column (170 dp subtitle wrap).
    const val SheetRowStartPaddingDp = 23f
    const val SheetRowEndPaddingDp = 16f
    const val SheetRowVerticalPaddingDp = 9f
    const val SheetTextColumnWidthDp = 188f
    const val SheetSubtitleWidthDp = 170f
    const val SheetRowTitleFontSizeSp = 16f
    const val SheetRowTitleLineHeightSp = 21.5f
    const val SheetRowSubtitleFontSizeSp = 14.5f
    const val SheetRowSubtitleGapDp = 2f
    const val SheetRowSubtitleLineHeightSp = 19f
    const val SheetSwitchWidthDp = 44f
    const val SheetSwitchHeightDp = 22f
    const val SheetSwitchThumbSizeDp = 18f
    const val SheetSwitchThumbInsetDp = 2f
    // Extra tail so the full-height sheet always has a little scroll travel with the title pinned.
    const val SheetBottomPaddingDp = 128f
    const val SheetInfoCardPaddingDp = 24f
    const val SheetInfoTitleFontSizeSp = 17f
    const val SheetInfoTitleLineHeightSp = 23f
    const val SheetInfoBodyFontSizeSp = 14f
    const val SheetInfoBodyLineHeightSp = 21f
    const val SheetInfoTitleGapDp = 8f
    const val SheetCalendarNoteGapDp = 12f
    const val SheetNoteFontSizeSp = 13f
    const val SheetNoteLineHeightSp = 19f
    // Outline icons use a 24-unit grid; stroke is in grid units.
    const val SheetIconGridStroke = 1.9f
    const val SheetChevronGridStroke = 2.2f
    const val SheetCalendarNumberFontSizeSp = 8f
    const val SheetCalendarNumberOffsetFraction = 0.13f

    // ---------------------------------------------------------------- customization (step 4)
    // Ranges are in design dp/sp so sliders scale with the rest of the viewport.
    const val IconSizeMinDp = 30f
    const val IconSizeMaxDp = 46f
    const val MinIconLabelGapDp = 8f
    const val RowSpacingMinDp = 46f
    const val RowSpacingMaxDp = 68f
    const val LabelSizeMinSp = 13f
    const val LabelSizeMaxSp = 22f
    const val GroupLabelSizeOffsetSp = -1f
    const val WaveAmplitudeMinSettingDp = 56f
    const val WaveAmplitudeMaxSettingDp = 160f
    const val WaveWidthMinDp = 50f
    const val WaveWidthMaxDp = 150f
    const val SliderStepDp = 1f
    const val SliderRowSpacingStepDp = 0.1f
    const val SliderStepSp = 0.5f
    const val SliderLivePersistIntervalMs = 80L
    const val SliderCardVerticalPaddingDp = 12f
    const val SliderLabelGapDp = 5f
    const val SliderTrackUnselectedAlpha = 1f
    const val SliderHeightDp = 34f
    const val SliderTrackHeightDp = 4f
    const val SliderThumbRadiusDp = 8.5f
    const val SliderHorizontalInsetDp = 10f
    // Clock presets. Classic preserves the step 1-3 measurement exactly.
    const val ClockWideFontSizeSp = 41f
    const val ClockWideLetterSpacingSp = 2f
    const val ClockPreviewFontSizeSp = 42f
    const val ClockPreviewHeightDp = 84f
    const val ClockRowPreviewFontSizeSp = 26f
    const val ClockPreviewHorizontalPaddingDp = 20f
    // Sheet subpages.
    const val SheetControlCardPaddingDp = 18f
    const val SheetSectionLabelFontSizeSp = 13f
    const val SheetSectionLabelTopDp = 14f
    const val SheetSectionLabelBottomDp = 8f
    const val SheetSectionGapDp = 16f
    const val SheetCardHorizontalPaddingDp = 18f
    const val SheetCardCornerControlDp = 14f
    const val SheetSwitchCardVerticalPaddingDp = 12f
    const val SheetSubpageNoteGapDp = 10f
    const val SheetCardVerticalGapDp = 2f
    const val SheetActionGlyphGapDp = 14f
    const val SheetCheckCircleDp = 22f
    const val SheetCheckGlyphDp = 14f
    const val SheetStyleTextGapDp = 10f
    const val SheetChipHeightDp = 38f
    const val SheetChipCornerDp = 10f
    const val SheetChipGapDp = 8f
    const val SheetChipFontSizeSp = 14f
    const val SheetStyleRowHeightDp = 62f
    const val SheetAccentSwatchDp = 27f
    // Nine presets (Ember + eight legacy choices) fit the 286 dp settings card at 30 dp each.
    const val SheetAccentSwatchTouchDp = 30f
    const val SheetAccentSwatchBorderDp = 2f
    const val SheetSelectedBorderDp = 1.5f
    const val SheetSelectableCornerDp = 14f
    const val SheetNoteTopDp = 4f
    const val SheetButtonHeightDp = 46f
    const val SheetButtonCornerDp = 12f
    const val SheetButtonFontSizeSp = 15f
    // Favorites editor.
    const val FavoriteEditorRowHeightDp = 52f
    const val FavoriteEditorRowGapDp = 2f
    const val FavoriteEditorHandleWidthDp = 40f
    const val FavoriteEditorActionSizeDp = 38f
    const val FavoriteEditorIconSizeDp = 32f
    const val FavoriteEditorLabelFontSizeSp = 15f
    const val FavoriteEditorSearchHeightDp = 44f
    const val FavoriteEditorSearchFontSizeSp = 15f
    const val FavoriteEditorAddRowHeightDp = 52f
    const val FavoriteEditorIconGapDp = 12f
    const val FavoriteEditorSearchHorizontalPaddingDp = 16f
    const val FavoriteEditorCardPaddingDp = 14f
    const val FavoriteEditorGlyphSizeDp = 20f
    const val FavoriteEditorRemoveGlyphSizeDp = 16f
    const val FavoriteEditorAddGlyphSizeDp = 18f
    const val FavoriteEditorAddButtonSizeDp = 32f
    // App context menu.
    const val ContextMenuWidthDp = 316f
    const val ContextMenuCornerDp = 20f
    const val ContextMenuHeaderPaddingDp = 18f
    const val ContextMenuRowHeightDp = 50f
    const val ContextMenuRowFontSizeSp = 15.5f
    const val ContextMenuHeaderIconDp = 42f
    const val ContextMenuRowPaddingDp = 18f
    const val ContextMenuRenameFieldHeightDp = 46f
    const val ContextMenuRenameMaxLength = 32
    const val ContextMenuButtonHeightDp = 42f
    const val ContextMenuButtonCornerDp = 12f
    val ContextMenuDestructive = EmberPalette.Red
    val ContextMenuScrim = EmberPalette.Bg.copy(alpha = 0.60f)
    // Selected/control tints. Accent comes from settings; these stay part of the ember palette.
    val SheetChipIdle = EmberPalette.BgElem
    val SheetSliderTrack = EmberPalette.Border
    val SheetDivider = EmberPalette.Border
    val SheetUnselectedSwatchBorder = EmberPalette.Overlay

    // ---------------------------------------------------------------- glance: weather, calendar, battery (step 5)
    // Compact info cluster opposite the clock, clear of the favourites column below.
    const val GlanceEndMarginDp = 45f
    const val GlanceTopDp = 198.5f
    const val GlanceColumnWidthDp = 178f
    const val GlanceTempFontSizeSp = 25f
    const val GlanceTempLineHeightSp = 28.5f
    const val GlanceDescFontSizeSp = 12.5f
    const val GlanceDescLineHeightSp = 16f
    const val GlanceEventFontSizeSp = 12.5f
    const val GlanceEventLineHeightSp = 16.5f
    const val GlanceWeatherGlyphDp = 23f
    const val GlanceBatteryGlyphDp = 18f
    const val GlanceBatteryGlyphGapDp = 3f
    const val GlanceBatteryFontSizeSp = 14.5f
    const val GlanceItemGapDp = 6f
    const val GlanceDescGapDp = 1f
    const val GlanceEventsGapDp = 5f
    const val GlanceEventRowGapDp = 1f
    const val GlanceEventDotDp = 5f
    const val GlanceEventDotGapDp = 6f
    const val GlanceMaxEvents = 2
    const val GlanceGlyphStroke = 1.9f
    const val GlancePillHorizontalPaddingDp = 8f
    const val GlancePillVerticalPaddingDp = 4f
    const val GlancePillCornerDp = 18f
    const val GlancePillTintAlpha = 0.14f
    const val GlancePillStrokeDp = 1.1f
    const val GlancePillGlyphDp = 18f
    const val GlancePillTempFontSizeSp = 18f
    const val GlancePillTempLineHeightSp = 21f
    const val GlancePillDewFontSizeSp = 10.5f
    const val GlancePillDewLineHeightSp = 13f
    const val GlancePillItemGapDp = 5f
    const val GlancePillDewGapDp = 2f
    // Portrait companion: clock column leaves clear room for the glance cluster on the right.
    const val ClockColumnCapWithGlanceDp = 150f
    const val CompanionColumnGapDp = 8f
    const val GlanceMinColumnWidthDp = 96f
    const val GlancePillSameRowMinWidthDp = 136f
    const val GlanceStackFontScaleThreshold = 1.05f
    const val GlanceStackGapDp = 4f
    val GlancePillBackground = EmberPalette.Bg.copy(alpha = GlancePillTintAlpha)
    val GlancePillStroke = EmberPalette.Fg.copy(alpha = 0.22f)

    // Lightweight system telemetry used by the search capsule and CLI readout.
    const val SystemStatusRefreshMs = 30_000L
    const val SystemCapsuleDotDp = 6f
    const val SystemCapsuleDividerHeightDp = 18f
    const val SystemCapsuleTextFontSizeSp = 11.5f
    const val SystemCapsuleTextLineHeightSp = 14f
    const val SystemCapsuleDotGapDp = 6f
    const val SystemCapsuleGlyphGapDp = 8f
    const val SystemCapsuleDividerGapDp = 8f

    // Weather (Open-Meteo) and location/calendar refresh timing.
    const val WeatherRefreshIntervalMs = 15 * 60 * 1000L
    const val WeatherMinRefreshGapMs = 5 * 60 * 1000L
    const val WeatherConnectTimeoutMs = 8000
    const val WeatherReadTimeoutMs = 8000
    const val LocationMaxAgeMs = 30 * 60 * 1000L
    const val LocationTimeoutMs = 8000L
    const val CalendarLookaheadDays = 7
    const val CalendarEventLimit = 3
    const val GlanceEventLimit = 2
    const val CalendarPageEventLimit = 5
    const val CalendarRefreshIntervalMs = 60_000L

    // ---------------------------------------------------------------- media card (step 5)
    const val MediaCardHeightDp = 62f
    const val MediaCardBottomDp = 34f
    const val MediaCardMarginDp = 31f
    const val MediaCardRailMarginDp = 62f
    const val MediaCardCornerDp = 18f
    const val MediaCardPaddingHorizontalDp = 10f
    const val MediaCardArtSizeDp = 44f
    const val MediaCardArtCornerDp = 10f
    const val MediaCardArtGapDp = 10f
    const val MediaCardTitleFontSizeSp = 14f
    const val MediaCardTitleLineHeightSp = 18f
    const val MediaCardArtistFontSizeSp = 12f
    const val MediaCardArtistLineHeightSp = 15f
    const val MediaCardButtonSizeDp = 34f
    const val MediaCardPlayButtonDp = 36f
    const val MediaCardGlyphDp = 15f
    const val MediaCardPlayGlyphDp = 14f
    const val MediaCardControlGapDp = 2f
    val MediaCardBackground = EmberPalette.BgPanel.copy(alpha = 0.88f)
    val MediaCardControlBackground = EmberPalette.Fg.copy(alpha = 0.18f)
    val MediaCardButtonDisabled = EmberPalette.Fg.copy(alpha = 0.35f)

    // ---------------------------------------------------------------- custom widgets (step 5)
    const val WidgetHostId = 1026
    const val WidgetsPanelTopDp = 46f
    const val WidgetsPanelBottomDp = 38f
    const val WidgetsPanelHorizontalDp = 22f
    const val WidgetsPanelCornerDp = 26f
    const val WidgetsPanelPaddingDp = 16f
    const val WidgetsPanelItemGapDp = 12f
    const val WidgetsHeaderTitleFontSizeSp = 21f
    const val WidgetsHeaderTitleLineHeightSp = 27f
    const val WidgetsHeaderButtonHeightDp = 36f
    const val WidgetsHeaderButtonPaddingDp = 14f
    const val WidgetsHeaderButtonCornerDp = 10f
    const val WidgetsEmptyTitleFontSizeSp = 18f
    const val WidgetsEmptyTitleLineHeightSp = 24f
    const val WidgetsEmptyBodyFontSizeSp = 14f
    const val WidgetsEmptyBodyLineHeightSp = 20f
    const val WidgetsTabWidthDp = 34f
    const val WidgetsTabHeightDp = 46f
    const val WidgetsTabTopDp = 548f
    const val WidgetsTabCornerDp = 13f
    const val WidgetsTabGlyphDp = 19f
    const val WidgetMinHostHeightDp = 76
    const val WidgetMaxHostHeightDp = 280
    const val WidgetRowMinHeightDp = 58f
    const val WidgetRowCornerDp = 14f
    const val WidgetRowPaddingDp = 12f
    const val WidgetActionButtonSizeDp = 36f
    const val WidgetActionGlyphDp = 18f
    const val WidgetListIconDp = 22f
    const val WidgetProviderGapDp = 2f
    const val WidgetProviderNoteGapDp = 10f
    const val WidgetCellSizeDp = 70
    const val WidgetCellStepDp = 30
    const val WidgetSheetButtonHeightDp = 44f
    val WidgetPanelBackground = EmberPalette.Bg
    val WidgetsTabBackground = EmberPalette.BgPanel.copy(alpha = 0.86f)
    val WidgetActionBackground = EmberPalette.Fg.copy(alpha = 0.12f)

    // ---------------------------------------------------------------- universal search (tier A1)
    const val SearchButtonTopDp = 142f
    const val SearchButtonSizeDp = 44f
    const val SearchCapsuleSizeDp = 48f
    const val SearchCapsuleHorizontalPaddingDp = 12f
    const val SearchButtonGlyphDp = 20f
    const val SearchCapsuleGlyphDp = 17f
    const val SearchButtonAlpha = 0.72f
    const val SearchButtonMarginDp = 36f
    const val SearchCapsuleStrokeDp = 1.1f
    // Preserve the portrait clock column's clearance from the former 112dp search capsule.
    const val ClockSearchClearanceWidthDp = 112f
    const val SearchCapsuleTintAlpha = 0.14f
    val SearchButtonBackground = EmberPalette.Bg.copy(alpha = 0.20f)
    val SearchCapsuleBackground = EmberPalette.Bg.copy(alpha = SearchCapsuleTintAlpha)
    val SearchCapsuleStroke = EmberPalette.Fg.copy(alpha = 0.22f)
    const val SearchPanelTopDp = 58f
    const val SearchPanelSideMarginDp = 20f
    const val SearchPanelCornerDp = 26f
    const val SearchPanelPaddingDp = 14f
    const val SearchFieldHeightDp = 52f
    const val SearchFieldCornerDp = 14f
    const val SearchFieldFontSizeSp = 17f
    const val SearchFieldHorizontalPaddingDp = 16f
    const val SearchGlyphGapDp = 10f
    const val SearchResultRowHeightDp = 56f
    const val SearchResultIconDp = 34f
    const val SearchResultIconGapDp = 12f
    const val SearchResultTitleFontSizeSp = 15.5f
    const val SearchResultSubtitleFontSizeSp = 12.5f
    const val SearchSectionLabelFontSizeSp = 12f
    const val SearchSectionLabelTopDp = 12f
    const val SearchSectionLabelBottomDp = 4f
    const val SearchHintFontSizeSp = 14.5f
    const val SearchHintLineHeightSp = 20f
    const val SearchHintPaddingDp = 18f
    const val SearchMaxAppResults = 8
    const val SearchCloseGlyphDp = 18f
    const val SearchCloseSizeDp = 36f
    const val SearchPanelOpenMs = 220
    const val SearchPanelCloseMs = 180

    // ---------------------------------------------------------------- notification dots (tier A2)
    const val NotificationMaxDisplayCount = 99
    const val NotificationBadgeMinWidthDp = 22f
    const val NotificationBadgeHeightDp = 19f
    const val NotificationBadgeFontSizeSp = 11f
    const val NotificationBadgeHorizontalPaddingDp = 6f
    const val NotificationBadgeGapDp = 8f

    // ---------------------------------------------------------------- app shortcuts (tier A3)
    const val ContextMenuMaxHeightDp = 600f
    const val ContextMenuShortcutMax = 5
    const val ContextMenuShortcutRowHeightDp = 46f
    const val ContextMenuShortcutIconDp = 24f
    const val ContextMenuShortcutGapDp = 10f
    const val ContextMenuShortcutFontSizeSp = 14.5f
    const val ShortcutIconRenderPx = 72

    // ---------------------------------------------------------------- today sheet (tier A4 + B9)
    const val TodaySheetTopDp = 42f
    const val TodayHeaderHeightDp = 84f
    const val TodaySideMarginDp = 24f
    const val TodayCardCornerDp = 16f
    const val TodayRowMinHeightDp = 50f
    const val TodaySectionGapDp = 18f
    const val TodaySectionTitleFontSizeSp = 12.5f
    const val TodayBodyFontSizeSp = 14f
    const val TodayBodyLineHeightSp = 20f
    const val TodaySubtitleFontSizeSp = 12.5f
    const val TodaySubtitleLineHeightSp = 17f
    const val TodayCurrentTempFontSizeSp = 38f
    const val TodayCurrentGlyphDp = 36f
    const val TodayConditionFontSizeSp = 15f
    const val TodayHighLowFontSizeSp = 14f
    const val TodayHourlyCellWidthDp = 54f
    const val TodayHourlyGlyphDp = 22f
    const val TodayHourlyFontSizeSp = 12.5f
    const val TodayHourlyGapDp = 6f
    const val TodayDailyIconDp = 24f
    const val TodayDailyRowHeightDp = 36f
    const val TodayDayHeaderFontSizeSp = 13f
    const val TodayDayHeaderTopDp = 12f
    const val TodayDayHeaderBottomDp = 4f
    const val TodayEventDotDp = 8f
    const val TodayEventRowGapDp = 2f
    const val TodayAllowButtonHeightDp = 40f
    const val TodaySheetOpenMs = 320
    const val TodaySheetCloseMs = 220
    const val TodayHourlyCount = 6
    const val TodayEventLimit = 20
    const val TodayForecastDays = 7
    const val TodayDoneButtonHeightDp = 36f
    const val TodayDoneButtonPaddingDp = 16f
    const val TodayDoneCornerDp = 10f

    // ---------------------------------------------------------------- widgets polish (tier A5)
    const val WidgetSearchHeightDp = 44f
    const val WidgetSearchCornerDp = 14f
    const val WidgetSearchFontSizeSp = 15f
    const val WidgetSearchHorizontalPaddingDp = 16f
    const val WidgetCompactSlotDp = 160f
    const val WidgetCompactMinThresholdDp = 110
    const val WidgetSearchTopGapDp = 8f

    // ---------------------------------------------------------------- gestures & privacy (tier B6)
    const val SwipeDownSearchThresholdDp = 56f
    const val DoubleTapTimeoutMs = 300L
    const val DoubleTapSlopDp = 36f
    const val HiddenAppsConfirmTitle = "Unlock Axyl"
    const val HiddenAppsConfirmBody = "Authenticate to manage hidden apps"
    const val DeviceAdminExplanation = "Allow Axyl to turn off the screen when you double-tap the Home background."

    // ---------------------------------------------------------------- icon shapes & tint (tier B7)
    const val IconShapeRoundedCornerFraction = 0.18f
    const val IconShapeSquircleExponent = 4.0f
    const val IconShapeSquircleSegments = 72
    const val IconShapeMaskInsetFraction = 0.02f
    const val IconTintBackgroundAlpha = 0.20f
    const val IconTintGlyphScale = 0.58f
    const val IconTintCornerFraction = 0.24f

    // ---------------------------------------------------------------- profiles (tier B8)
    const val ProfileBadgeSizeDp = 15f
    const val ProfileBadgeFontSizeSp = 8.5f
    const val ProfileDefaultLabel = "Work"
}
data class AccentPreset(val name: String, val argb: Int)

