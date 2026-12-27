package dev.axyl.launcher.ui.clock

import dev.axyl.launcher.Tuning
import dev.axyl.launcher.ui.HomeMetrics
import kotlin.math.max

/** Reserved clock area in design dp plus the viewport styles render into. */
data class ClockSlot(
    val leftDp: Float,
    val topDp: Float,
    val widthDp: Float,
    val heightDp: Float,
    val windowWidthDp: Float,
    val windowHeightDp: Float,
    val landscape: Boolean,
    val mirrored: Boolean,
) {
    val viewport: ClockViewport
        get() = ClockViewport(
            widthDp = widthDp,
            heightDp = heightDp,
            slotLeftDp = leftDp,
            slotTopDp = topDp,
            windowWidthDp = windowWidthDp,
            windowHeightDp = windowHeightDp,
            landscape = landscape,
            mirrored = mirrored,
        )
}

/**
 * Fixed clock slot: safe-area top down to just above Favorites, never under the rail, search
 * button or status bar. Favorites therefore never move when a style or font scale changes.
 * All values are design dp (physical dp divided by [HomeMetrics.scale]).
 */
fun clockSlot(metrics: HomeMetrics): ClockSlot {
    val scale = metrics.scale.coerceAtLeast(0.01f)
    val windowW = metrics.widthDp / scale
    val windowH = metrics.heightDp / scale
    if (metrics.landscape) {
        val geometry = metrics.landscapeGeometry
        val pane = geometry.primaryPane
        val left = pane.left / scale
        val top = pane.top / scale
        val width = pane.width / scale
        val bottom = max(top, pane.top / scale + Tuning.LandscapeFavoritesTopDp - Tuning.ClockSlotBottomGapDp)
        return ClockSlot(
            leftDp = left,
            topDp = top,
            widthDp = width.coerceAtLeast(1f),
            heightDp = (bottom - top).coerceAtLeast(1f),
            windowWidthDp = windowW,
            windowHeightDp = windowH,
            landscape = true,
            mirrored = metrics.mirrored,
        )
    }

    val safeTop = metrics.insets.top / scale
    val safeLeft = metrics.insets.left / scale
    val safeRight = windowW - metrics.insets.right / scale
    val top = max(Tuning.ClockSlotMinTopDp, safeTop + Tuning.ClockSlotTopClearanceDp)
    val bottom = max(top + 1f, Tuning.FavoritesTopDp - Tuning.ClockSlotBottomGapDp)
    val side = Tuning.ClockSlotSideInsetDp
    val trailingBase = (windowW - safeRight + side).coerceAtLeast(side)
    val leadingBase = (safeLeft + side).coerceAtLeast(side)
    val left = leadingBase
    val right = windowW - trailingBase
    if (right <= left + 1f) {
        // Extremely narrow window fallback: keep a usable slot inside safe bounds.
        val fallbackLeft = max(0f, safeLeft)
        val fallbackRight = max(fallbackLeft + 1f, safeRight)
        return ClockSlot(
            leftDp = fallbackLeft,
            topDp = top,
            widthDp = fallbackRight - fallbackLeft,
            heightDp = bottom - top,
            windowWidthDp = windowW,
            windowHeightDp = windowH,
            landscape = false,
            mirrored = metrics.mirrored,
        )
    }
    return ClockSlot(
        leftDp = left,
        topDp = top,
        widthDp = right - left,
        heightDp = bottom - top,
        windowWidthDp = windowW,
        windowHeightDp = windowH,
        landscape = false,
        mirrored = metrics.mirrored,
    )
}
