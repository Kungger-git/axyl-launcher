package dev.axyl.launcher.ui

import dev.axyl.launcher.Tuning
import kotlin.math.abs
import kotlin.math.min

/** Pure gesture rules shared by Home's empty background and scrollable favorites. */
object HomeGestureMath {
    private const val VerticalDominance = 1.2f

    /** An upward swipe clears [thresholdPx] and dominates any horizontal travel. */
    fun isUpwardSwipe(totalDx: Float, totalDy: Float, thresholdPx: Float): Boolean =
        thresholdPx > 0f &&
            totalDy <= -thresholdPx &&
            -totalDy > abs(totalDx) * VerticalDominance

    /**
     * Favorites open search on an upward swipe only while the list is still at the top. An
     * overflowing list scrolls forward first, so scroll wins once its position leaves zero.
     */
    fun shouldOpenSearchFromFavorites(
        totalDx: Float,
        totalDy: Float,
        thresholdPx: Float,
        scrollAtTop: Boolean,
    ): Boolean = scrollAtTop && isUpwardSwipe(totalDx, totalDy, thresholdPx)
}

/**
 * Horizontal Home/widget-page geometry and gesture rules. Page 0 is Home and page 1 is the
 * widget page; it sits to the left of Home, or to its right in left-handed/mirrored mode.
 */
object HomePagerMath {
    const val HOME = 0
    const val WIDGETS = 1

    fun widgetPageOnLeft(mirrored: Boolean): Boolean = !mirrored

    /** Finger travel (px) per unit of page progress: rightwards normally, leftwards mirrored. */
    fun revealSign(mirrored: Boolean): Float = if (mirrored) -1f else 1f

    fun pageOffsetPx(
        page: Int,
        progress: Float,
        pageWidthPx: Float,
        mirrored: Boolean,
    ): Float {
        if (pageWidthPx <= 0f) return 0f
        val widgetOffset = if (widgetPageOnLeft(mirrored)) -pageWidthPx else pageWidthPx
        val homeOffset = -progress * widgetOffset
        return if (page == HOME) homeOffset else homeOffset + widgetOffset
    }

    fun progressFromDrag(
        startProgress: Float,
        totalDxPx: Float,
        pageWidthPx: Float,
        mirrored: Boolean,
    ): Float {
        if (pageWidthPx <= 0f) return startProgress.coerceIn(0f, 1f)
        return (startProgress + (totalDxPx / pageWidthPx) * revealSign(mirrored))
            .coerceIn(0f, 1f)
    }

    /** A horizontal drag claims the pager only when it dominates vertical scroll and opens a page. */
    fun canStartDrag(
        fromPage: Int,
        totalDxPx: Float,
        totalDyPx: Float,
        slopPx: Float,
        mirrored: Boolean,
        dominance: Float = Tuning.WidgetPageDragDominance,
    ): Boolean {
        val horizontal = abs(totalDxPx)
        if (horizontal <= slopPx || horizontal <= abs(totalDyPx) * dominance) return false
        val towardWidgets = totalDxPx * revealSign(mirrored)
        return if (fromPage == HOME) towardWidgets > 0f else towardWidgets < 0f
    }

    fun settleTarget(
        progress: Float,
        velocityXPxPerSec: Float,
        pageWidthPx: Float,
        mirrored: Boolean,
        threshold: Float = Tuning.WidgetPageSettleThreshold,
        flingPagesPerSec: Float = Tuning.WidgetPageFlingPagesPerSec,
    ): Int {
        if (pageWidthPx > 0f) {
            val progressVelocity = velocityXPxPerSec / pageWidthPx * revealSign(mirrored)
            if (progressVelocity >= flingPagesPerSec) return WIDGETS
            if (progressVelocity <= -flingPagesPerSec) return HOME
        }
        return if (progress >= threshold) WIDGETS else HOME
    }

    /** Dot index 0..1 for the visual order: [widgets, home] normally, [home, widgets] mirrored. */
    fun activeDotIndex(mirrored: Boolean, activePage: Int): Int =
        if (mirrored) activePage else 1 - activePage

    fun indicatorVisible(dragging: Boolean, page: Int, progress: Float): Boolean =
        dragging || page == WIDGETS || progress > 0.001f
}

data class WidgetPagePadding(
    val leftDp: Float,
    val topDp: Float,
    val rightDp: Float,
    val bottomDp: Float,
)

/** Pure widget-page geometry; dimensions are physical dp after applying layout scale. */
object WidgetPageLayout {
    fun contentPadding(
        widthDp: Float,
        heightDp: Float,
        insets: EdgeInsetsDp,
        scale: Float,
    ): WidgetPagePadding {
        val landscape = Tuning.isLandscape(widthDp, heightDp)
        val horizontal = Tuning.WidgetPageHorizontalDp * scale
        val verticalPadding = if (landscape) {
            // Landscape has less vertical room; keep the stack clear of bars/cutouts and compact.
            Tuning.WidgetPageTopDp * 0.5f * scale
        } else {
            Tuning.WidgetPageTopDp * scale
        }
        val bottomPadding = if (landscape) {
            Tuning.WidgetPageBottomDp * 0.75f * scale
        } else {
            Tuning.WidgetPageBottomDp * scale
        }
        return WidgetPagePadding(
            leftDp = insets.left.coerceAtLeast(0f) + horizontal,
            topDp = insets.top.coerceAtLeast(0f) + verticalPadding,
            rightDp = insets.right.coerceAtLeast(0f) + horizontal,
            bottomDp = insets.bottom.coerceAtLeast(0f) + bottomPadding,
        )
    }

    fun contentWidthDp(widthDp: Float, insets: EdgeInsetsDp, scale: Float): Float =
        (
            widthDp - insets.left.coerceAtLeast(0f) - insets.right.coerceAtLeast(0f) -
                2f * Tuning.WidgetPageHorizontalDp * scale
            ).coerceAtLeast(0f)

    fun slotWidthDp(compact: Boolean, contentWidthDp: Float, scale: Float): Float =
        if (compact) min(Tuning.WidgetCompactSlotDp * scale, contentWidthDp) else contentWidthDp

    fun indicatorBottomDp(insets: EdgeInsetsDp, scale: Float): Float =
        insets.bottom.coerceAtLeast(0f) + Tuning.WidgetIndicatorBottomDp * scale
}

/** Vertical scrollbar thumb geometry for the favorites viewport. */
data class ScrollbarThumb(val topPx: Float, val heightPx: Float)

object FavoritesScrollMath {
    /** 0 at the top, 1 once the top row has scrolled a full fade distance. */
    fun fadeFraction(scrollPx: Float, fadePx: Float): Float =
        if (fadePx <= 0f) 0f else (scrollPx / fadePx).coerceIn(0f, 1f)

    fun maxScrollPx(contentPx: Float, viewportPx: Float): Float =
        (contentPx - viewportPx).coerceAtLeast(0f)

    /**
     * End breathing room is added only when the rows already overflow the viewport; otherwise a
     * tiny decorative gap would make a fitting grid scrollable and swallow its swipe-up search.
     */
    fun contentHeightPx(rowsPx: Float, viewportPx: Float, endGapPx: Float): Float =
        rowsPx + if (rowsPx > viewportPx + 0.5f) endGapPx else 0f

    /** Null when the content fits; otherwise a thumb proportional to the visible fraction. */
    fun thumb(
        viewportPx: Float,
        contentPx: Float,
        scrollPx: Float,
        minThumbPx: Float,
    ): ScrollbarThumb? {
        if (viewportPx <= 0f || contentPx <= viewportPx + 0.5f) return null
        val natural = viewportPx * (viewportPx / contentPx).coerceIn(0f, 1f)
        val height = natural.coerceAtLeast(minThumbPx.coerceAtMost(viewportPx))
        val maxScroll = contentPx - viewportPx
        val progress = (scrollPx / maxScroll).coerceIn(0f, 1f)
        val travel = (viewportPx - height).coerceAtLeast(0f)
        return ScrollbarThumb(topPx = travel * progress, heightPx = height)
    }
}
