package dev.axyl.launcher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.Offset
import dev.axyl.launcher.Tuning
import kotlin.math.min
import dev.axyl.launcher.data.LauncherFont

/**
 * Proportional scale from the 384 x 832 dp reference viewport to the current window plus the live
 * customization choices (font, icon size, row spacing, label size, left-handed mirror).
 */
@Immutable
data class HomeMetrics(
    val scale: Float,
    val widthDp: Float = Tuning.DesignWidthDp,
    val fontFamily: FontFamily = Nunito,
    val iconSizeDp: Float = Tuning.FavoriteIconSizeDp,
    val rowSpacingDp: Float = Tuning.FavoriteRowHeightDp,
    val labelSizeSp: Float = Tuning.FavoriteLabelFontSizeSp,
    val mirrored: Boolean = false,
    val heightDp: Float = Tuning.DesignHeightDp,
    val landscape: Boolean = false,
    val insets: EdgeInsetsDp = EdgeInsetsDp.Zero,
) {
    fun dp(value: Float): Dp = (value * scale).dp
    fun sp(value: Float): TextUnit = (value * scale).sp

    /** Safe-inset-aware two-pane geometry used only by landscape layouts. */
    val landscapeGeometry: LandscapeGeometry
        get() = LandscapeLayout.geometry(
            widthDp = widthDp,
            heightDp = heightDp,
            insets = insets,
            mirrored = mirrored,
        )

    /** Landscape row pitch never drops below 48 dp; portrait keeps at least 48 physical dp too. */
    val effectiveRowSpacingDp: Float
        get() = rowSpacingDp.coerceAtLeast(Tuning.MinTouchDp / scale)

    /**
     * Expresses a 48 dp physical touch minimum in design dp, so callers can keep passing the
     * result through [dp] after proportional scaling without shrinking hit targets.
     */
    fun touchSizeDp(value: Float): Float =
        value.coerceAtLeast(Tuning.MinTouchDp / scale)

    /** Clock press covers the clock text and is at least 48 physical dp tall. */
    fun portraitClockPressHeightDp(showDate: Boolean): Float = touchSizeDp(
        if (showDate) {
            (Tuning.DateTopDp - Tuning.ClockLongPressTopDp - 4f).coerceAtLeast(24f)
        } else {
            Tuning.ClockLongPressHeightDp
        },
    )

    /** Date press grows downward from its visual region to reach 48 physical dp. */
    fun portraitDatePressHeightDp(): Float = touchSizeDp(
        (Tuning.ClockLongPressHeightDp -
            (Tuning.DateTopDp - Tuning.ClockLongPressTopDp - 4f)).coerceAtLeast(24f),
    )

    /** Portrait favorites start below the clock/date targets; only move down when they need room. */
    fun portraitFavoritesTopDp(showDate: Boolean): Float {
        val stackBottom = Tuning.ClockLongPressTopDp +
            portraitClockPressHeightDp(showDate) +
            if (showDate) portraitDatePressHeightDp() else 0f
        return Tuning.FavoritesTopDp.coerceAtLeast(stackBottom + Tuning.MinTouchGapDp)
    }

    /** Group/letter labels sit 1 sp under the favorite label at default settings. */
    val groupLabelSizeSp: Float
        get() = (labelSizeSp + Tuning.GroupLabelSizeOffsetSp).coerceAtLeast(11f)

    /** Labels stay anchored at x = 110 design dp while the icon grows or shrinks inside its slot. */
    val iconLabelGapDp: Float
        get() = if (landscape) {
            Tuning.LandscapeIconLabelGapDp
        } else {
            (Tuning.GroupLabelLeftDp - Tuning.FavoritesLeftDp - iconSizeDp)
                .coerceAtLeast(Tuning.MinIconLabelGapDp)
        }
}

/** Layout mirroring rules: left-handed mode and system RTL both mirror the Home layout. */
object HomeMirroring {
    fun mirrored(leftHanded: Boolean, rtl: Boolean): Boolean = leftHanded xor rtl
}

/** True when the launcher UI should mirror directional glyphs for a right-to-left locale. */
val LocalAxylRtl = staticCompositionLocalOf { false }

/** Pure portrait companion geometry shared by the clock column and glance cluster. */
object HomeCompanionLayout {
    /** Width available to the glance cluster when it sits beside the clock on portrait Home. */
    fun glanceColumnWidthDp(windowWidthDp: Float, clockColumnWidthDp: Float): Float {
        val available = windowWidthDp -
            Tuning.ClockLeftDp -
            clockColumnWidthDp -
            Tuning.CompanionColumnGapDp -
            Tuning.GlanceEndMarginDp
        return min(Tuning.GlanceColumnWidthDp, available.coerceAtLeast(Tuning.GlanceMinColumnWidthDp))
    }

    /**
     * Narrow portrait panes and enlarged system font scales stack battery under the weather pill
     * so both stay inside the fixed glance column instead of clipping the temperature/dew point.
     */
    fun stackBatteryUnderWeather(columnWidthDp: Float, fontScale: Float = 1f): Boolean =
        columnWidthDp < Tuning.GlancePillSameRowMinWidthDp || fontScale > Tuning.GlanceStackFontScaleThreshold
}

fun LauncherFont.toFontFamily(): FontFamily = when (this) {
    LauncherFont.Nunito -> Nunito
    LauncherFont.Sans -> FontFamily.SansSerif
    LauncherFont.Serif -> FontFamily.Serif
    LauncherFont.Mono -> FontFamily.Monospace
}

/** Soft dark drop shadow used by every Home label, in real pixels for the current density. */
@Composable
fun rememberAxylShadow(): Shadow {
    val density = LocalDensity.current
    return remember(density) {
        Shadow(
            color = Tuning.TextShadow,
            offset = Offset(0f, with(density) { Tuning.TextShadowOffsetYDp.dp.toPx() }),
            blurRadius = with(density) { Tuning.TextShadowBlurDp.dp.toPx() },
        )
    }
}

fun axylTextStyle(
    metrics: HomeMetrics,
    fontSizeSp: Float,
    weight: FontWeight,
    shadow: Shadow,
): TextStyle = TextStyle(
    color = Tuning.TextPrimary,
    fontFamily = metrics.fontFamily,
    fontSize = metrics.sp(fontSizeSp),
    fontWeight = weight,
    shadow = shadow,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)
