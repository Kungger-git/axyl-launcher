package dev.axyl.launcher.ui

import kotlin.math.abs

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
