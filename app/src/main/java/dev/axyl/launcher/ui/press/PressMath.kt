package dev.axyl.launcher.ui.press

import androidx.compose.ui.geometry.Offset
import kotlin.math.max

/** Release decision for a dragged sheet. */
enum class PressSheetRelease { Dismiss, Restore }

/**
 * Pure gesture, pill, sheet and depth geometry for the press interaction. Kept free of Compose
 * UI so the JVM unit tests can pin every threshold and curve.
 *
 * Gesture state machine (implemented by `Modifier.pressAndHold`):
 *
 *   Idle --down--> Pressing
 *   Pressing --up (movement <= touch slop)--> Tap:
 *        pill stays >= 100 ms from down, app launch begins at max(release, down + 100 ms)
 *   Pressing --move > touch slop--> Cancelled:
 *        pill/scale spring back, no haptic, no launch (list scrolling wins)
 *   Pressing --t >= system long-press timeout--> Holding (threshold haptic, sheet opens)
 *   Holding --move/lift--> Consume the originating pointer events until all pointers are up;
 *        never highlight, activate or dismiss anything in the sheet
 *   SheetOpen --new down on a sheet item--> Normal tap runs the action; sheet drag/back dismiss
 *   Any state --pointer cancel--> Cancelled (no haptic, no launch)
 */
object PressMath {
    fun lerp(start: Float, stop: Float, fraction: Float): Float =
        start + (stop - start) * fraction

    /**
     * Horizontal pill span while blooming. The width starts at 60% of the final 254 dp pill and
     * grows about the touch x (clamped inside the final span), reaching the exact final pill
     * bounds at [bloom] = 1.
     */
    fun pillSpan(
        touchX: Float,
        finalLeft: Float,
        finalRight: Float,
        bloom: Float,
    ): Pair<Float, Float> {
        val t = bloom.coerceIn(0f, 1f)
        val scale = lerp(PressMotionSpec.PillBloomStartFraction, 1f, t)
        val anchor = touchX.coerceIn(finalLeft, finalRight)
        val left = anchor + (finalLeft - anchor) * scale
        val right = anchor + (finalRight - anchor) * scale
        return left to right
    }

    /** 0 at 120 ms, linear to 1 at [thresholdMs] (defaults to the 400 ms motion budget). */
    fun holdProgress(
        elapsedMs: Long,
        thresholdMs: Long = PressMotionSpec.LongPressThresholdMs,
    ): Float {
        val span = (thresholdMs - PressMotionSpec.HoldProgressStartMs)
            .coerceAtLeast(1L).toFloat()
        return ((elapsedMs - PressMotionSpec.HoldProgressStartMs) / span).coerceIn(0f, 1f)
    }

    /** Delay from a tap's release until launch: aligns quick taps to 100 ms after pointer down. */
    fun tapLaunchDelayMs(downTimeMs: Long, releaseTimeMs: Long): Long =
        max(0L, downTimeMs + PressMotionSpec.TapLaunchDelayMs - releaseTimeMs)

    /** A quick tap keeps the pill visible for at least 100 ms from pointer down. */
    fun pillVisibleRemainingMs(downTimeMs: Long, releaseTimeMs: Long): Long =
        max(0L, downTimeMs + PressMotionSpec.MinPillVisibleMs - releaseTimeMs)

    fun exceedsSlop(start: Offset, current: Offset, touchSlopPx: Float): Boolean =
        (current - start).getDistance() > touchSlopPx

    /**
     * True when [point] lies inside the rounded rectangle [width] x [height] with
     * [cornerRadius]. Pointer hit testing in Compose uses layout bounds, so clipped rows use
     * this check on the resting box size to reject touches in the transparent corner cutouts.
     */
    fun isInsideRoundedRect(
        point: Offset,
        width: Float,
        height: Float,
        cornerRadius: Float,
    ): Boolean {
        if (point.x < 0f || point.y < 0f || point.x > width || point.y > height) return false
        val r = cornerRadius.coerceIn(0f, width.coerceAtMost(height) * 0.5f)
        if (r <= 0f) return true
        val nearestX = point.x.coerceIn(r, (width - r).coerceAtLeast(r))
        val nearestY = point.y.coerceIn(r, (height - r).coerceAtLeast(r))
        val dx = point.x - nearestX
        val dy = point.y - nearestY
        return dx * dx + dy * dy <= r * r
    }

    fun pillAlpha(bloomAlpha: Float, holdProgress: Float, reducedMotion: Boolean): Float {
        val alpha = bloomAlpha.coerceIn(0f, 1f)
        if (reducedMotion) return alpha
        return alpha * lerp(
            PressMotionSpec.PillRestAlpha,
            PressMotionSpec.PillHeldAlpha,
            holdProgress.coerceIn(0f, 1f),
        )
    }

    fun iconScale(holdProgress: Float, reducedMotion: Boolean): Float {
        if (reducedMotion) return 1f
        return lerp(
            1f,
            PressMotionSpec.HeldIconScale,
            holdProgress.coerceIn(0f, 1f),
        )
    }

    /** Sheet translation below its open position for a progress in 0..1. */
    fun sheetTranslationPx(progress: Float, sheetHeightPx: Float): Float =
        (1f - progress.coerceIn(0f, 1f)) * sheetHeightPx

    fun scrimAlpha(progress: Float): Float =
        progress.coerceIn(0f, 1f) * PressMotionSpec.ScrimMaxAlpha

    fun depthBlurDp(progress: Float): Float =
        PressMotionSpec.DepthBlurMaxDp * progress.coerceIn(0f, 1f)

    fun depthScale(progress: Float): Float =
        lerp(1f, PressMotionSpec.DepthBackdropScale, progress.coerceIn(0f, 1f))

    fun sheetProgressForDrag(
        startProgress: Float,
        dragDeltaPx: Float,
        sheetHeightPx: Float,
    ): Float = (startProgress - dragDeltaPx / sheetHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)

    /**
     * Release decision for a drag: flicking down past 900 dp/s dismisses even from a small drag;
     * otherwise the sheet closes when less than 55% of its height is still in place.
     */
    fun sheetRelease(
        progress: Float,
        velocityDpPerSec: Float,
    ): PressSheetRelease {
        if (progress <= 0.01f) return PressSheetRelease.Dismiss
        if (velocityDpPerSec > PressMotionSpec.DismissVelocityDpPerSec) return PressSheetRelease.Dismiss
        return if (progress < PressMotionSpec.DismissProgressThreshold) {
            PressSheetRelease.Dismiss
        } else {
            PressSheetRelease.Restore
        }
    }

    fun actionRevealDelayMs(index: Int): Long =
        index.coerceAtLeast(0) * PressMotionSpec.ActionStaggerStepMs
}
