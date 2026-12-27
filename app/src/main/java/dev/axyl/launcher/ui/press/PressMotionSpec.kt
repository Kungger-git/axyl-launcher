package dev.axyl.launcher.ui.press

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.animation.ValueAnimator
import android.database.ContentObserver
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import dev.axyl.launcher.EmberPalette
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.ui.contentColorOn

/**
 * Every measurable value for the tap / press-and-hold interaction lives here: geometry, colors,
 * timing thresholds, spring parameters and stagger steps. Nothing in the press package hard-codes
 * a duration, spring or color outside this object.
 */
object PressMotionSpec {
    // ------------------------------------------------------------------ launch
    /** ActivityOptions reveal style used when opening an app from a row. */
    val LaunchAnimation: PressLaunchAnimation = PressLaunchAnimation.ClipReveal
    /** After a tap resolves, guard against a second launch for this long (in addition to 100 ms). */
    const val LaunchGuardCooldownMs = 450L

    // ------------------------------------------------------------------ row highlight pill
    const val PillHeightDp = 50f
    const val PillWidthDp = 254f
    const val PillLeadingDp = 44f
    const val PillCornerDp = 14f
    const val PillBloomStartFraction = 0.60f
    const val RowNudgeDp = 6f
    const val RowPressedScale = 0.97f
    const val HeldIconScale = 0.90f

    val PillColor = Tuning.DefaultAccentColor
    const val PillRestAlpha = 0.78f
    const val PillHeldAlpha = 0.94f

    // ------------------------------------------------------------------ gesture timing
    const val TapLaunchDelayMs = 100L
    const val MinPillVisibleMs = 100L
    const val HoldProgressStartMs = 120L
    // Fallback motion budget when no platform ViewConfiguration is available; rows read the
    // system ViewConfiguration.getLongPressTimeout() at gesture time.
    const val LongPressThresholdMs = 400L

    // ------------------------------------------------------------------ sheet geometry
    const val SheetHeightFraction = 0.59f
    const val SheetTopCornerDp = 28f
    const val SheetSidePaddingDp = 16f
    const val SheetTopPaddingDp = 14f
    const val SheetBottomPaddingDp = 20f
    const val SheetGroupGapDp = 16f

    const val HeaderChipHeightDp = 52f
    const val HeaderChipCornerDp = 18f
    const val HeaderChipIconDp = 36f
    const val HeaderChipIconCornerDp = 10f
    const val HeaderChipGapDp = 10f
    const val HeaderChipEndPaddingDp = 4f
    const val HeaderNamePencilGapDp = 4f
    const val HeaderPencilDp = 17f
    const val HeaderPencilTouchDp = 36f
    const val HeaderNameFontSizeSp = 16f
    const val HeaderInitialFontSizeSp = 15f
    const val HeaderToChipGapDp = 8f
    const val InfoButtonTouchDp = 48f
    const val InfoButtonVisualDp = 44f
    const val InfoGlyphDp = 20f

    const val ActionRowHeightDp = 58f
    const val ActionRowGapDp = 2f
    const val ActionGroupCornerDp = 20f
    const val ActionRowInnerCornerDp = 4f
    const val ActionRowPaddingDp = 16f
    const val ActionIconCircleDp = 38f
    const val ActionGlyphDp = 19f
    const val ActionIconTextGapDp = 14f
    const val ActionLabelFontSizeSp = 16f
    const val ActionTrailingDp = 20f
    const val ActionChevronDp = 16f
    const val ActionRevealRiseDp = 14f
    const val ActionStaggerStepMs = 25L
    const val ChevronExpandedDegrees = 180f

    // ------------------------------------------------------------------ depth / scrim
    const val ScrimMaxAlpha = 0.68f
    const val DepthBlurMaxDp = 20f
    const val DepthBackdropScale = 0.96f
    const val WallpaperZoomOutMax = 0.35f
    const val DismissProgressThreshold = 0.55f
    const val DismissVelocityDpPerSec = 900f
    const val WallpaperZoomEpsilon = 0.004f

    // Sheet palette follows the Ember semantic tokens; the accent-tinted highlights and icon
    // circles derive from the selected launcher accent (Ember by default).
    val ScrimColor = EmberPalette.Bg
    val SheetColor = Tuning.SheetBackground
    val ActionRowColor = Tuning.SheetCard
    val ActionRowHighlightColor = Tuning.SheetChipIdle
    val ActionIconBackground = Tuning.DefaultAccentColor
    val ActionIconGlyph = contentColorOn(Tuning.DefaultAccentColor)
    val SheetTitleColor = Tuning.SheetText
    val SheetLabelColor = Tuning.SheetText
    val SheetTrailingColor = Tuning.SheetTextSecondary
    val HeaderChipColor = Tuning.SheetCard
    val HeaderIconBackground = Tuning.SheetChipIdle
    val InfoButtonColor = Tuning.SheetChipIdle
    const val ActionRowHighlightAccentFraction = 0.22f

    fun actionRowHighlightColor(accent: Color): Color =
        lerp(ActionRowColor, accent, ActionRowHighlightAccentFraction)

    fun actionIconGlyphColor(accent: Color): Color = contentColorOn(accent)

    // ------------------------------------------------------------------ reduced motion
    const val ReducedMotionFadeMs = 90

    // ------------------------------------------------------------------ spring visibility
    const val VisibilityPosition = 0.01f
    const val VisibilityAlpha = 0.002f

    // Pill bloom ~350 ms with a soft ease-out feel; exit is a quick fade/shrink.
    const val PillBloomDamping = 0.90f
    const val PillBloomStiffness = 450f
    const val PillExitDamping = 1.0f
    const val PillExitStiffness = 520f

    // Row press is stiff (instant), release is still snappy but softer.
    const val RowPressDamping = 0.80f
    const val RowPressStiffness = 2000f
    const val RowReleaseDamping = 0.90f
    const val RowReleaseStiffness = 1200f

    // Hold progress builds from 120 ms to the system long-press timeout.
    const val HoldProgressDamping = 1.0f
    const val HoldProgressStiffness = 320f
    const val HoldSettleDamping = 0.90f
    const val HoldSettleStiffness = 900f
    const val HoldReleaseDamping = 0.90f
    const val HoldReleaseStiffness = 700f

    // Sheet entry ~450-500 ms strong deceleration; close ~300 ms; scrim in ~260 ms.
    const val SheetOpenDamping = 0.95f
    const val SheetOpenStiffness = 190f
    const val SheetCloseDamping = 1.0f
    const val SheetCloseStiffness = 420f
    const val ScrimOpenDamping = 1.0f
    const val ScrimOpenStiffness = 650f
    const val DragReturnDamping = 1.0f
    const val DragReturnStiffness = 360f

    // Action rows settle inside the 400 ms entry budget even with the 25 ms stagger.
    const val ActionRevealDamping = 0.92f
    const val ActionRevealStiffness = 900f
    const val ActionHighlightDamping = 0.90f
    const val ActionHighlightStiffness = 900f
    const val ChevronDamping = 0.90f
    const val ChevronStiffness = 900f

    val SlideEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

    fun pillBloomSpring(): SpringSpec<Float> = spring(
        dampingRatio = PillBloomDamping,
        stiffness = PillBloomStiffness,
        visibilityThreshold = VisibilityAlpha,
    )

    fun pillExitSpring(): SpringSpec<Float> = spring(
        dampingRatio = PillExitDamping,
        stiffness = PillExitStiffness,
        visibilityThreshold = VisibilityAlpha,
    )

    fun rowPressSpring(): SpringSpec<Float> = spring(
        dampingRatio = RowPressDamping,
        stiffness = RowPressStiffness,
        visibilityThreshold = VisibilityAlpha,
    )

    fun rowReleaseSpring(): SpringSpec<Float> = spring(
        dampingRatio = RowReleaseDamping,
        stiffness = RowReleaseStiffness,
        visibilityThreshold = VisibilityAlpha,
    )

    fun holdProgressSpring(): SpringSpec<Float> = spring(
        dampingRatio = HoldProgressDamping,
        stiffness = HoldProgressStiffness,
        visibilityThreshold = VisibilityAlpha,
    )

    fun holdSettleSpring(): SpringSpec<Float> = spring(
        dampingRatio = HoldSettleDamping,
        stiffness = HoldSettleStiffness,
        visibilityThreshold = VisibilityAlpha,
    )

    fun holdReleaseSpring(): SpringSpec<Float> = spring(
        dampingRatio = HoldReleaseDamping,
        stiffness = HoldReleaseStiffness,
        visibilityThreshold = VisibilityAlpha,
    )

    fun sheetOpenSpring(): SpringSpec<Float> = spring(
        dampingRatio = SheetOpenDamping,
        stiffness = SheetOpenStiffness,
        visibilityThreshold = VisibilityPosition,
    )

    fun sheetCloseSpring(): SpringSpec<Float> = spring(
        dampingRatio = SheetCloseDamping,
        stiffness = SheetCloseStiffness,
        visibilityThreshold = VisibilityPosition,
    )

    fun scrimOpenSpring(): SpringSpec<Float> = spring(
        dampingRatio = ScrimOpenDamping,
        stiffness = ScrimOpenStiffness,
        visibilityThreshold = VisibilityAlpha,
    )

    fun dragReturnSpring(): SpringSpec<Float> = spring(
        dampingRatio = DragReturnDamping,
        stiffness = DragReturnStiffness,
        visibilityThreshold = VisibilityPosition,
    )

    fun actionRevealSpring(): SpringSpec<Float> = spring(
        dampingRatio = ActionRevealDamping,
        stiffness = ActionRevealStiffness,
        visibilityThreshold = VisibilityAlpha,
    )

    fun actionHighlightSpring(): SpringSpec<Float> = spring(
        dampingRatio = ActionHighlightDamping,
        stiffness = ActionHighlightStiffness,
        visibilityThreshold = VisibilityAlpha,
    )

    fun chevronSpring(): SpringSpec<Float> = spring(
        dampingRatio = ChevronDamping,
        stiffness = ChevronStiffness,
        visibilityThreshold = 0.1f,
    )

    /** Reduced motion uses only short fades, never geometry springs. */
    fun reducedFadeSpec(): FiniteAnimationSpec<Float> = tween(
        durationMillis = ReducedMotionFadeMs,
        easing = FastOutSlowInEasing,
    )
}

/**
 * True when the system "Remove animations" / animator duration scale 0 setting is active.
 * Uses [ValueAnimator.areAnimatorsEnabled] plus the animator duration scale for reliability.
 */
fun isReducedMotion(context: Context? = null): Boolean {
    val animators = runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
    if (!animators) return true
    val resolvers = context?.contentResolver
    if (resolvers != null) {
        val scale = runCatching {
            Settings.Global.getFloat(resolvers, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
        if (scale == 0f) return true
    }
    return false
}

/** Composition local carrying the reduced-motion flag to every press row and sheet. */
val LocalReducedMotion = compositionLocalOf { false }

/**
 * Reads the system reduced-motion state and keeps it updated while the composition is alive.
 * Provide the result via [LocalReducedMotion] once at the root of a screen.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    var reduced by remember(context) { mutableStateOf(isReducedMotion(context)) }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced = isReducedMotion(context)
            }
        }
        try {
            resolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false,
                observer,
            )
        } catch (_: Throwable) {
            // Settings provider unavailable: keep the snapshot read above.
        }
        onDispose {
            try {
                resolver.unregisterContentObserver(observer)
            } catch (_: Throwable) {
                // Observer already gone.
            }
        }
    }
    return reduced
}
