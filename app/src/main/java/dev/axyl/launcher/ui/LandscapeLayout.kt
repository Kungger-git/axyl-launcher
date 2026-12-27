package dev.axyl.launcher.ui

import androidx.compose.runtime.Immutable
import dev.axyl.launcher.Tuning
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Window insets in design/physical dp; zero keeps portrait builds unchanged. */
@Immutable
data class EdgeInsetsDp(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f,
) {
    companion object {
        val Zero = EdgeInsetsDp()
    }
}

/** An axis-aligned rectangle in dp, measured from the physical top-left of the window. */
@Immutable
data class BoundsDp(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f
}

/**
 * Two-pane landscape Home geometry: the trailing-side rail strip respects system insets and
 * cutouts, the clock/favorites pane and glance/media pane split the remaining width, and all
 * helpers are pure so both landscape rotations and left-handed mirroring are unit-testable.
 */
@Immutable
data class LandscapeGeometry(
    val screenWidthDp: Float,
    val screenHeightDp: Float,
    val insets: EdgeInsetsDp,
    val mirrored: Boolean,
    val safeBounds: BoundsDp,
    val railStrip: BoundsDp,
    val railCenterXDp: Float,
    val railTopDp: Float,
    val railBottomDp: Float,
    val waveDirection: Float,
    val paneRegion: BoundsDp,
    val primaryPane: BoundsDp,
    val secondaryPane: BoundsDp,
    val sectionTopDp: Float,
    val sectionBottomDp: Float,
) {
    val sectionHeightDp: Float get() = (sectionBottomDp - sectionTopDp).coerceAtLeast(0f)
    val railWidthDp: Float get() = railStrip.width
}

/** Favorites grid inside the primary landscape pane; 8 defaults become two columns of four. */
@Immutable
data class FavoritesGrid(
    val columns: Int,
    val rowsPerColumn: Int,
    val columnWidthDp: Float,
    val rowPitchDp: Float,
    val labelMaxWidthDp: Float,
    val topDp: Float,
) {
    fun columnFor(index: Int): Int = if (rowsPerColumn <= 0) 0 else index / rowsPerColumn
    fun rowFor(index: Int): Int = if (rowsPerColumn <= 0) 0 else index % rowsPerColumn
}

/** Pure landscape geometry shared by Home, sections and overlays. */
object LandscapeLayout {
    fun geometry(
        widthDp: Float,
        heightDp: Float,
        insets: EdgeInsetsDp = EdgeInsetsDp.Zero,
        mirrored: Boolean = false,
    ): LandscapeGeometry {
        val safe = safeBounds(widthDp, heightDp, insets)
        val railWidth = min(Tuning.LandscapeRailReserveDp, safe.width)
        val railStrip: BoundsDp
        val paneRegion: BoundsDp
        val railCenterX: Float
        if (!mirrored) {
            // Right-handed: rail on the trailing (right) edge, inside the safe/cutout bound.
            val stripLeft = max(safe.left, safe.right - railWidth)
            railStrip = BoundsDp(stripLeft, safe.top, safe.right, safe.bottom)
            railCenterX = railStrip.right - Tuning.RailCenterFromEndDp
            paneRegion = BoundsDp(safe.left, safe.top, railStrip.left, safe.bottom)
        } else {
            // Left-handed entirely mirrored: rail strip on the leading (left) edge.
            val stripRight = min(safe.right, safe.left + railWidth)
            railStrip = BoundsDp(safe.left, safe.top, stripRight, safe.bottom)
            railCenterX = railStrip.left + Tuning.RailCenterFromEndDp
            paneRegion = BoundsDp(railStrip.right, safe.top, safe.right, safe.bottom)
        }

        val innerLeft = paneRegion.left + Tuning.LandscapePanePaddingDp
        val innerRight = paneRegion.right - Tuning.LandscapePanePaddingDp
        val availableWidth = (innerRight - innerLeft).coerceAtLeast(0f)
        val usable = (availableWidth - Tuning.LandscapePaneGapDp).coerceAtLeast(0f)
        val primaryWidth = usable * Tuning.LandscapePrimaryPaneFraction
        val secondaryWidth = usable - primaryWidth
        val primaryPane: BoundsDp
        val secondaryPane: BoundsDp
        if (!mirrored) {
            primaryPane = BoundsDp(innerLeft, safe.top, innerLeft + primaryWidth, safe.bottom)
            secondaryPane = BoundsDp(
                left = innerLeft + primaryWidth + Tuning.LandscapePaneGapDp,
                top = safe.top,
                right = innerLeft + primaryWidth + Tuning.LandscapePaneGapDp + secondaryWidth,
                bottom = safe.bottom,
            )
        } else {
            // Mirror the complete composition: primary clock/favorites on the right.
            primaryPane = BoundsDp(innerRight - primaryWidth, safe.top, innerRight, safe.bottom)
            secondaryPane = BoundsDp(
                left = innerRight - primaryWidth - Tuning.LandscapePaneGapDp - secondaryWidth,
                top = safe.top,
                right = innerRight - primaryWidth - Tuning.LandscapePaneGapDp,
                bottom = safe.bottom,
            )
        }

        return LandscapeGeometry(
            screenWidthDp = widthDp,
            screenHeightDp = heightDp,
            insets = insets,
            mirrored = mirrored,
            safeBounds = safe,
            railStrip = railStrip,
            railCenterXDp = railCenterX,
            railTopDp = safe.top + Tuning.LandscapeRailVerticalInsetDp,
            railBottomDp = safe.bottom - Tuning.LandscapeRailVerticalInsetDp,
            waveDirection = if (mirrored) 1f else -1f,
            paneRegion = paneRegion,
            primaryPane = primaryPane,
            secondaryPane = secondaryPane,
            sectionTopDp = safe.top + Tuning.LandscapeSectionTopPaddingDp,
            sectionBottomDp = safe.bottom - Tuning.LandscapeSectionBottomPaddingDp,
        )
    }

    fun safeBounds(widthDp: Float, heightDp: Float, insets: EdgeInsetsDp): BoundsDp {
        val left = insets.left.coerceIn(0f, max(0f, widthDp))
        val top = insets.top.coerceIn(0f, max(0f, heightDp))
        val right = max(left, widthDp - insets.right.coerceAtLeast(0f))
        val bottom = max(top, heightDp - insets.bottom.coerceAtLeast(0f))
        return BoundsDp(left, top, right, bottom)
    }

    /** Glyph centres spanning the safe landscape rail band with a capped 19 dp pitch. */
    fun railYs(count: Int, geometry: LandscapeGeometry): FloatArray =
        RailMath.railYs(
            count = count,
            topDp = geometry.railTopDp,
            bottomDp = geometry.railBottomDp,
            maxPitchDp = Tuning.RailPitchDp,
        )

    fun railPitchDp(ys: FloatArray): Float =
        if (ys.size < 2) 0f else ys[1] - ys[0]

    /** Glyph size follows the actual pitch (0.9x) within 11..16.5 sp. */
    fun railGlyphFontSizeSp(ys: FloatArray): Float {
        val pitch = railPitchDp(ys)
        if (pitch <= 0f) return Tuning.LandscapeRailMaxFontSizeSp
        return (pitch * Tuning.LandscapeRailGlyphPitchFactor)
            .coerceIn(Tuning.LandscapeRailMinFontSizeSp, Tuning.LandscapeRailMaxFontSizeSp)
    }

    /** Single-column held sections use the full safe height, not the portrait 800 dp bound. */
    fun sectionHeightDp(geometry: LandscapeGeometry): Float = geometry.sectionHeightDp

    /** Launcher rows are capped at 460 dp and constrained to the section width. */
    fun launcherRowWidthDp(sectionWidthDp: Float): Float =
        min(
            Tuning.LandscapeLauncherRowMaxWidthDp,
            (sectionWidthDp - Tuning.LandscapeSectionSidePaddingDp).coerceAtLeast(0f),
        )

    /** Room available for a launcher row title after icon, padding and chevron. */
    fun launcherLabelMaxWidthDp(sectionWidthDp: Float, iconSizeDp: Float = Tuning.GroupIconSizeDp): Float {
        val rowWidth = launcherRowWidthDp(sectionWidthDp)
        val reserved = Tuning.LandscapeSectionSidePaddingDp +
            iconSizeDp +
            Tuning.LandscapeIconLabelGapDp +
            Tuning.LauncherRowTrailingGapDp +
            Tuning.LauncherRowChevronDp
        return (rowWidth - reserved).coerceAtLeast(0f)
    }

    /** App-row label width in a single landscape section column. */
    fun sectionLabelMaxWidthDp(sectionWidthDp: Float, iconSizeDp: Float): Float =
        (sectionWidthDp -
            Tuning.LandscapeSectionSidePaddingDp -
            iconSizeDp -
            Tuning.LandscapeIconLabelGapDp -
            80f).coerceAtLeast(80f)

    /**
     * Favorites grid: one column when the rows fit the safe pane height, otherwise enough
     * columns (two for the default eight favorites on the 832x384 device) to stay on screen.
     */
    fun favoritesGrid(
        count: Int,
        geometry: LandscapeGeometry,
        rowSpacingDp: Float,
        iconSizeDp: Float = Tuning.FavoriteIconSizeDp,
        topOffsetDp: Float = Tuning.LandscapeFavoritesTopDp,
        columnGapDp: Float = Tuning.LandscapeFavoritesColumnGapDp,
    ): FavoritesGrid {
        val pane = geometry.primaryPane
        val pitch = max(Tuning.LandscapeMinTouchDp, rowSpacingDp)
        val top = pane.top + topOffsetDp
        val usableHeight = (pane.bottom - top).coerceAtLeast(pitch)
        val maxRows = floor(usableHeight / pitch).toInt().coerceAtLeast(1)
        val safeCount = count.coerceAtLeast(0)
        val columns = if (safeCount <= maxRows) 1 else ceil(safeCount.toFloat() / maxRows).toInt().coerceAtLeast(1)
        val rowsPerColumn = if (safeCount == 0) 0 else ceil(safeCount.toFloat() / columns).toInt()
        val width = (pane.width - columnGapDp * (columns - 1)).coerceAtLeast(0f) / columns
        val labelWidth = (
            width -
                Tuning.LandscapeListRowLeftDp -
                iconSizeDp -
                Tuning.LandscapeIconLabelGapDp
            ).coerceAtLeast(24f)
        return FavoritesGrid(
            columns = columns,
            rowsPerColumn = rowsPerColumn,
            columnWidthDp = width,
            rowPitchDp = pitch,
            labelMaxWidthDp = labelWidth,
            topDp = top,
        )
    }

    /** X origin for a favorites cell; mirrored mode orders columns from the right edge. */
    fun favoritesCellLeftDp(
        column: Int,
        grid: FavoritesGrid,
        geometry: LandscapeGeometry,
    ): Float {
        val gap = Tuning.LandscapeFavoritesColumnGapDp
        return if (geometry.mirrored) {
            geometry.primaryPane.right - grid.columnWidthDp - column * (grid.columnWidthDp + gap)
        } else {
            geometry.primaryPane.left + column * (grid.columnWidthDp + gap)
        }
    }

    fun favoritesCellTopDp(row: Int, grid: FavoritesGrid): Float =
        grid.topDp + row * grid.rowPitchDp

    /** Centered, safe-inset, width-capped overlay/card bounds. */
    fun overlayBounds(
        safeBounds: BoundsDp,
        maxWidthDp: Float,
        sideMarginDp: Float = Tuning.LandscapeOverlaySideMarginDp,
        topMarginDp: Float = 0f,
        bottomMarginDp: Float = 0f,
    ): BoundsDp {
        val available = (safeBounds.width - sideMarginDp * 2f).coerceAtLeast(0f)
        val width = min(maxWidthDp, available)
        val left = safeBounds.left + (safeBounds.width - width) / 2f
        return BoundsDp(
            left = left,
            top = safeBounds.top + topMarginDp,
            right = left + width,
            bottom = safeBounds.bottom - bottomMarginDp,
        )
    }

    fun sheetBounds(geometry: LandscapeGeometry): BoundsDp =
        overlayBounds(geometry.safeBounds, Tuning.LandscapeSheetMaxWidthDp)

    fun searchBounds(geometry: LandscapeGeometry): BoundsDp =
        overlayBounds(
            geometry.safeBounds,
            Tuning.LandscapeSearchMaxWidthDp,
            topMarginDp = Tuning.LandscapeSearchTopPaddingDp,
            bottomMarginDp = Tuning.LandscapeSearchBottomGapDp,
        )

    fun todayBounds(geometry: LandscapeGeometry): BoundsDp =
        overlayBounds(
            geometry.safeBounds,
            Tuning.LandscapeTodayMaxWidthDp,
            topMarginDp = Tuning.LandscapeTodayTopPaddingDp,
            bottomMarginDp = Tuning.LandscapeTodayBottomPaddingDp,
        )

    fun widgetsPanelBounds(geometry: LandscapeGeometry): BoundsDp =
        overlayBounds(
            geometry.safeBounds,
            Tuning.LandscapeWidgetsPanelMaxWidthDp,
            topMarginDp = Tuning.LandscapeWidgetsPanelTopPaddingDp,
            bottomMarginDp = Tuning.LandscapeWidgetsPanelBottomPaddingDp,
        )

    fun contextMenuBounds(geometry: LandscapeGeometry): BoundsDp =
        overlayBounds(
            geometry.safeBounds,
            Tuning.LandscapeContextMenuMaxWidthDp,
            topMarginDp = 12f,
            bottomMarginDp = 12f,
        )

    fun twoColumnEnabled(contentWidthDp: Float): Boolean =
        contentWidthDp >= Tuning.LandscapeSettingsTwoColumnMinWidthDp

    fun searchButtonSizeDp(): Float = max(Tuning.SearchButtonSizeDp, Tuning.LandscapeMinTouchDp)

    /** Search + system capsule widens on normal panes and shrinks before it can crowd the glance. */
    fun homeSearchWidthDp(geometry: LandscapeGeometry): Float {
        val pane = geometry.secondaryPane
        val keepGlanceAndGap = pane.width - Tuning.LandscapeSearchButtonMarginDp - 88f
        return min(Tuning.SearchCapsuleWidthDp, keepGlanceAndGap.coerceAtLeast(Tuning.LandscapeMinTouchDp))
    }

    fun homeSearchBounds(geometry: LandscapeGeometry): BoundsDp {
        val pane = geometry.secondaryPane
        val width = homeSearchWidthDp(geometry)
        val height = searchButtonSizeDp()
        val left = if (geometry.mirrored) {
            pane.right - Tuning.LandscapeSearchButtonMarginDp - width
        } else {
            pane.left + Tuning.LandscapeSearchButtonMarginDp
        }
        return BoundsDp(
            left = left,
            top = pane.top + Tuning.LandscapeSearchButtonTopDp,
            right = left + width,
            bottom = pane.top + Tuning.LandscapeSearchButtonTopDp + height,
        )
    }

    fun glanceBounds(geometry: LandscapeGeometry): BoundsDp {
        val pane = geometry.secondaryPane
        val search = homeSearchBounds(geometry)
        val maxWidth = (if (geometry.mirrored) {
            search.left - pane.left
        } else {
            pane.right - search.right
        } - 8f).coerceAtLeast(80f)
        val width = min(Tuning.GlanceColumnWidthDp, maxWidth)
        val left = if (geometry.mirrored) pane.left else pane.right - width
        return BoundsDp(
            left = left,
            top = pane.top + Tuning.LandscapeGlanceTopDp,
            right = left + width,
            bottom = pane.bottom,
        )
    }

    fun mediaCardBounds(geometry: LandscapeGeometry): BoundsDp {
        val pane = geometry.secondaryPane
        val bottom = pane.bottom - Tuning.LandscapeMediaCardBottomPaddingDp
        return BoundsDp(
            left = pane.left,
            top = bottom - Tuning.MediaCardHeightDp,
            right = pane.right,
            bottom = bottom,
        )
    }

    fun widgetsTabBounds(geometry: LandscapeGeometry): BoundsDp {
        val pane = geometry.secondaryPane
        val range = searchButtonSizeDp()
        val left = if (geometry.mirrored) {
            pane.right - Tuning.LandscapeSearchButtonMarginDp - range
        } else {
            pane.left + Tuning.LandscapeSearchButtonMarginDp
        }
        val top = min(pane.top + 120f, pane.bottom - range - 12f).coerceAtLeast(pane.top)
        return BoundsDp(left, top, left + range, top + range)
    }

    fun clockBounds(geometry: LandscapeGeometry, showDate: Boolean): BoundsDp {
        val pane = geometry.primaryPane
        val width = min(Tuning.ClockLongPressWidthDp, pane.width)
        val left = if (geometry.mirrored) pane.right - width else pane.left
        val height = if (showDate) {
            Tuning.LandscapeClockPressHeightDp
        } else {
            max(Tuning.LandscapeClockPressHeightDp, Tuning.LandscapeMinTouchDp)
        }
        val top = pane.top + Tuning.LandscapeClockPressTopDp
        return BoundsDp(left, top, left + width, top + height)
    }

    fun datePressBounds(geometry: LandscapeGeometry): BoundsDp {
        val pane = geometry.primaryPane
        val width = min(Tuning.ClockLongPressWidthDp, pane.width)
        val left = if (geometry.mirrored) pane.right - width else pane.left
        val top = pane.top + Tuning.LandscapeDatePressTopDp
        val height = max(Tuning.LandscapeDatePressHeightDp, Tuning.LandscapeMinTouchDp)
        return BoundsDp(left, top, left + width, top + height)
    }

    /** Clock/date origins inside the primary landscape pane; mirrored aligns to pane right. */
    fun clockTextLeftDp(geometry: LandscapeGeometry, paneWidthDp: Float): Float =
        if (geometry.mirrored) geometry.primaryPane.right - paneWidthDp else geometry.primaryPane.left

    fun clockTextWidthDp(geometry: LandscapeGeometry): Float = geometry.primaryPane.width
}
