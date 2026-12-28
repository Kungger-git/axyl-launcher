package dev.axyl.launcher

import dev.axyl.launcher.ui.EdgeInsetsDp
import dev.axyl.launcher.ui.HomeCompanionLayout
import dev.axyl.launcher.ui.HomeMetrics
import dev.axyl.launcher.ui.LandscapeLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LandscapeLayoutTest {
    private val w = 832f
    private val h = 384f

    private fun geo(
        insets: EdgeInsetsDp = EdgeInsetsDp.Zero,
        mirrored: Boolean = false,
    ) = LandscapeLayout.geometry(w, h, insets, mirrored)

    @Test
    fun `landscape design size scales to one and is detected`() {
        assertTrue(Tuning.isLandscape(w, h))
        assertFalse(Tuning.isLandscape(384f, 832f))
        assertEquals(1f, Tuning.layoutScale(w, h), 0.0001f)
        assertEquals(Tuning.landscapeScale(w, h), Tuning.layoutScale(w, h), 0.0001f)
    }

    @Test
    fun `portrait metrics remain on the portrait path`() {
        val m = HomeMetrics(scale = Tuning.layoutScale(384f, 832f), widthDp = 384f, heightDp = 832f)
        assertFalse(m.landscape)
        assertEquals(56.3f, m.effectiveRowSpacingDp, 0.001f)
        assertEquals(48f, m.touchSizeDp(30f), 0.001f)
        assertEquals(48f, m.touchSizeDp(30f) * m.scale, 0.001f)
        assertEquals(65f, m.touchSizeDp(65f), 0.001f)
    }

    @Test
    fun `portrait narrow phone clamps every touch target to 48 physical dp`() {
        val scale = Tuning.layoutScale(320f, 640f)
        assertEquals(640f / 832f, scale, 0.0001f)
        val m = HomeMetrics(scale = scale, widthDp = 320f, heightDp = 640f)
        assertFalse(m.landscape)
        val minDesign = Tuning.MinTouchDp / scale
        assertEquals(minDesign, m.touchSizeDp(30f), 0.001f)
        assertEquals(Tuning.MinTouchDp, m.touchSizeDp(30f) * scale, 0.001f)
        assertEquals(minDesign, m.effectiveRowSpacingDp, 0.001f)
        assertEquals(Tuning.MinTouchDp, m.effectiveRowSpacingDp * scale, 0.001f)

        val clock = m.portraitClockPressHeightDp(showDate = true)
        val date = m.portraitDatePressHeightDp()
        val dateTop = Tuning.ClockLongPressTopDp + clock
        val favoritesTop = m.portraitFavoritesTopDp(showDate = true)
        assertTrue(clock >= 48f / scale - 0.001f)
        assertTrue(date >= 48f / scale - 0.001f)
        assertTrue(dateTop + date <= favoritesTop - Tuning.MinTouchGapDp + 0.001f)
        assertEquals(48f / scale, date, 0.001f)
        assertEquals(Tuning.DateTopDp - Tuning.ClockLongPressTopDp - 4f, clock, 0.001f)
    }

    @Test
    fun `portrait clock date and favorites targets never overlap and eight favorites fit`() {
        listOf(384f to 832f, 320f to 640f).forEach { (width, height) ->
            val m = HomeMetrics(
                scale = Tuning.layoutScale(width, height),
                widthDp = width,
                heightDp = height,
            )
            val clock = m.portraitClockPressHeightDp(showDate = true)
            val date = m.portraitDatePressHeightDp()
            val dateTop = Tuning.ClockLongPressTopDp + clock
            val favoritesTop = m.portraitFavoritesTopDp(showDate = true)
            assertTrue(clock * m.scale >= Tuning.MinTouchDp - 0.001f)
            assertTrue(date * m.scale >= Tuning.MinTouchDp - 0.001f)
            assertTrue(
                "clock/date/favorites overlap at ${width}x$height",
                dateTop + date + Tuning.MinTouchGapDp <= favoritesTop + 0.001f,
            )
            val bottom = favoritesTop + Tuning.DefaultFavoriteCount * m.effectiveRowSpacingDp
            assertTrue("favorites overflow $bottom > $height", bottom * m.scale <= height + 0.001f)
        }
    }

    @Test
    fun `portrait without date keeps the original favorites top and sheet controls stay tappable`() {
        listOf(384f to 832f, 320f to 640f).forEach { (width, height) ->
            val scale = Tuning.layoutScale(width, height)
            val m = HomeMetrics(scale = scale, widthDp = width, heightDp = height)
            assertEquals(Tuning.FavoritesTopDp, m.portraitFavoritesTopDp(showDate = false), 0.001f)
            assertTrue(m.touchSizeDp(Tuning.FavoriteEditorAddRowHeightDp) * scale >= Tuning.MinTouchDp - 0.001f)
            assertTrue(m.touchSizeDp(Tuning.FavoriteEditorRowHeightDp) * scale >= Tuning.MinTouchDp - 0.001f)
            assertTrue(m.touchSizeDp(Tuning.SheetStyleRowHeightDp) * scale >= Tuning.MinTouchDp - 0.001f)
            assertTrue(m.touchSizeDp(Tuning.WidgetsTabWidthDp) * scale >= Tuning.MinTouchDp - 0.001f)
            assertTrue(m.touchSizeDp(Tuning.WidgetsTabHeightDp) * scale >= Tuning.MinTouchDp - 0.001f)
        }
    }

    @Test
    fun `portrait glance column shares the row without touching the clock`() {
        val clockWidth = Tuning.ClockColumnCapWithGlanceDp
        val glance = HomeCompanionLayout.glanceColumnWidthDp(384f, clockWidth)
        assertEquals(140.4f, glance, 0.01f)
        assertTrue(Tuning.ClockLeftDp + clockWidth + Tuning.CompanionColumnGapDp + glance <= 384f - Tuning.GlanceEndMarginDp + 0.01f)
        assertTrue(clockWidth >= 150f)
        assertFalse(HomeCompanionLayout.stackBatteryUnderWeather(glance))

        // Narrower panes keep the capsule edge and stack battery under the compact pill.
        val narrowClock = 123.4f
        val narrowGlance = HomeCompanionLayout.glanceColumnWidthDp(320f, narrowClock)
        assertEquals(103f, narrowGlance, 0.01f)
        assertTrue(narrowGlance >= Tuning.GlanceMinColumnWidthDp)
        assertTrue(HomeCompanionLayout.stackBatteryUnderWeather(narrowGlance))
        assertTrue(HomeCompanionLayout.stackBatteryUnderWeather(glance, 1.3f))
        assertFalse(HomeCompanionLayout.stackBatteryUnderWeather(glance, 1f))
        assertTrue(HomeCompanionLayout.glanceColumnWidthDp(384f, 0f) <= Tuning.GlanceColumnWidthDp)
    }

    @Test
    fun `landscape metrics bump touch sizes and row pitch to 48dp`() {
        val m = HomeMetrics(scale = 1f, widthDp = w, heightDp = h, landscape = true)
        assertEquals(56.3f, m.effectiveRowSpacingDp, 0.001f)
        assertEquals(48f, m.copy(rowSpacingDp = 30f).effectiveRowSpacingDp, 0.001f)
        assertEquals(48f, m.touchSizeDp(30f), 0.001f)
        assertEquals(65f, m.touchSizeDp(65f), 0.001f)
    }

    @Test
    fun `two panes and rail fill safe bounds without overlap`() {
        val g = geo()
        assertEquals(0f, g.safeBounds.left, 0.001f)
        assertEquals(w, g.safeBounds.right, 0.001f)
        assertEquals(h, g.safeBounds.bottom, 0.001f)
        assertEquals(48f, g.railStrip.width, 0.001f)
        assertEquals(w, g.railStrip.right, 0.001f)
        assertEquals(g.railStrip.left, g.paneRegion.right, 0.001f)
        assertTrue(g.primaryPane.right <= g.secondaryPane.left)
        assertEquals(16f, g.secondaryPane.left - g.primaryPane.right, 0.001f)
        assertTrue(g.primaryPane.width > g.secondaryPane.width)
        assertEquals(g.safeBounds.top, g.primaryPane.top, 0.001f)
        assertEquals(g.safeBounds.bottom, g.secondaryPane.bottom, 0.001f)
        assertTrue(g.secondaryPane.right <= g.railStrip.left)
    }

    @Test
    fun `rail centre sits inside the trailing strip`() {
        val g = geo()
        assertTrue(g.railCenterXDp >= g.railStrip.left)
        assertTrue(g.railCenterXDp <= g.railStrip.right)
        assertEquals(g.railStrip.right - Tuning.RailCenterFromEndDp, g.railCenterXDp, 0.001f)
        assertEquals(48f, g.railWidthDp, 0.001f)
    }

    @Test
    fun `landscape rail glyphs span and centre within safe band with capped pitch`() {
        val g = geo()
        val ys = LandscapeLayout.railYs(28, g)
        assertEquals(28, ys.size)
        assertTrue(ys.first() >= g.railTopDp - 0.001f)
        assertTrue(ys.last() <= g.railBottomDp + 0.001f)
        val centre = (ys.first() + ys.last()) / 2f
        assertEquals((g.railTopDp + g.railBottomDp) / 2f, centre, 0.01f)
        val pitch = LandscapeLayout.railPitchDp(ys)
        assertTrue(pitch > 0f)
        assertTrue("pitch $pitch exceeds 19dp", pitch <= Tuning.RailPitchDp + 0.001f)
        val font = LandscapeLayout.railGlyphFontSizeSp(ys)
        assertTrue(font >= Tuning.LandscapeRailMinFontSizeSp - 0.001f)
        assertTrue(font <= Tuning.LandscapeRailMaxFontSizeSp + 0.001f)
        assertEquals(
            (pitch * Tuning.LandscapeRailGlyphPitchFactor)
                .coerceIn(Tuning.LandscapeRailMinFontSizeSp, Tuning.LandscapeRailMaxFontSizeSp),
            font,
            0.001f,
        )
    }

    @Test
    fun `landscape date press target ends before the favorites grid starts`() {
        val insets = EdgeInsetsDp(left = 32f, top = 24f, right = 8f, bottom = 24f)
        listOf(
            geo(),
            geo(mirrored = true),
            geo(insets),
            geo(insets, mirrored = true),
        ).forEach { g ->
            val date = LandscapeLayout.datePressBounds(g)
            val grid = LandscapeLayout.favoritesGrid(
                count = Tuning.DefaultFavoriteCount,
                geometry = g,
                rowSpacingDp = Tuning.FavoriteRowHeightDp,
            )
            val firstTop = minOf(
                LandscapeLayout.favoritesCellTopDp(0, grid),
                LandscapeLayout.favoritesCellTopDp(grid.rowsPerColumn - 1, grid) -
                    (grid.rowsPerColumn - 1) * grid.rowPitchDp,
            )
            assertTrue(
                "date bottom ${date.bottom} overlaps favorites top $firstTop",
                date.bottom + 2f <= firstTop,
            )
            assertTrue(firstTop >= g.primaryPane.top + Tuning.LandscapeFavoritesTopDp)
            assertTrue(grid.columns * grid.rowsPerColumn >= Tuning.DefaultFavoriteCount)
            assertTrue(grid.columns >= 2)
            assertEquals(grid.rowsPerColumn * grid.rowPitchDp, grid.contentHeightDp, 0.001f)
            assertTrue(grid.viewportHeightDp >= grid.rowPitchDp)
        }
        val defaultGrid = LandscapeLayout.favoritesGrid(
            count = Tuning.DefaultFavoriteCount,
            geometry = geo(),
            rowSpacingDp = Tuning.FavoriteRowHeightDp,
        )
        assertEquals(2, defaultGrid.columns)
        assertEquals(4, defaultGrid.rowsPerColumn)
    }

    @Test
    fun `landscape rail pitch and glyph size cap for few entries`() {
        val g = geo()
        val ys = LandscapeLayout.railYs(5, g)
        assertEquals(Tuning.RailPitchDp, LandscapeLayout.railPitchDp(ys), 0.001f)
        assertEquals(Tuning.LandscapeRailMaxFontSizeSp, LandscapeLayout.railGlyphFontSizeSp(ys), 0.001f)
        val tiny = LandscapeLayout.railGlyphFontSizeSp(floatArrayOf(0f, 5f))
        assertEquals(Tuning.LandscapeRailMinFontSizeSp, tiny, 0.001f)
    }

    @Test
    fun `sections use full safe landscape height with one fixed header top`() {
        val insets = EdgeInsetsDp(left = 32f, top = 24f, right = 0f, bottom = 16f)
        val g = geo(insets)
        assertEquals(34f, g.sectionTopDp, 0.001f)
        assertEquals(h - 16f - 10f, g.sectionBottomDp, 0.001f)
        assertEquals(g.sectionBottomDp - g.sectionTopDp, g.sectionHeightDp, 0.001f)
        assertEquals(g.sectionHeightDp, LandscapeLayout.sectionHeightDp(g), 0.001f)
        // Same top for X/Y/Z/Launcher; not the portrait 258.4 dp or 800 dp bottom clamp.
        assertTrue(g.sectionTopDp < 100f)
        assertTrue(g.sectionBottomDp > 300f)
    }

    @Test
    fun `launcher rows cap at 460dp and never truncate Home Screen Settings`() {
        val g = geo()
        val sectionWidth = g.paneRegion.width
        val rowWidth = LandscapeLayout.launcherRowWidthDp(sectionWidth)
        assertEquals(460f, rowWidth, 0.001f)
        assertEquals(460f, LandscapeLayout.launcherRowWidthDp(1200f), 0.001f)
        assertEquals(280f, LandscapeLayout.launcherRowWidthDp(300f), 0.001f)
        val labelWidth = LandscapeLayout.launcherLabelMaxWidthDp(sectionWidth, 38f)
        assertTrue("label width $labelWidth too small", labelWidth >= 280f)
        assertTrue(LandscapeLayout.launcherRowWidthDp(360f) <= 360f)
    }

    @Test
    fun `favorites grid uses two columns of four on the landscape device`() {
        val g = geo()
        val grid = LandscapeLayout.favoritesGrid(
            count = 8,
            geometry = g,
            rowSpacingDp = 56.3f,
        )
        assertEquals(2, grid.columns)
        assertEquals(4, grid.rowsPerColumn)
        assertEquals(g.primaryPane.left, LandscapeLayout.favoritesCellLeftDp(0, grid, g), 0.001f)
        val secondCol = LandscapeLayout.favoritesCellLeftDp(1, grid, g)
        assertTrue(secondCol + grid.columnWidthDp <= g.primaryPane.right + 0.001f)
        assertTrue(LandscapeLayout.favoritesCellTopDp(3, grid) + grid.rowPitchDp <= h + 0.001f)
        assertEquals(g.primaryPane.left + grid.columnWidthDp + Tuning.LandscapeFavoritesColumnGapDp, secondCol, 0.001f)
        assertTrue(grid.rowPitchDp >= 48f)
        assertTrue(grid.labelMaxWidthDp >= 24f)
    }

    @Test
    fun `favorites grid keeps fixed two columns and scrolls taller content`() {
        val g = geo()
        val four = LandscapeLayout.favoritesGrid(count = 4, geometry = g, rowSpacingDp = 56.3f)
        assertEquals(2, four.columns)
        assertEquals(2, four.rowsPerColumn)
        assertEquals(four.rowsPerColumn * four.rowPitchDp, four.contentHeightDp, 0.001f)
        assertTrue(four.viewportHeightDp > 0f)
        assertTrue(four.contentHeightDp <= four.viewportHeightDp)

        val twenty = LandscapeLayout.favoritesGrid(count = 20, geometry = g, rowSpacingDp = 56.3f)
        assertEquals(2, twenty.columns)
        assertEquals(10, twenty.rowsPerColumn)
        assertEquals(10 * twenty.rowPitchDp, twenty.contentHeightDp, 0.001f)
        assertTrue(twenty.contentHeightDp > twenty.viewportHeightDp)
        assertEquals(
            g.primaryPane.bottom - (g.primaryPane.top + Tuning.LandscapeFavoritesTopDp),
            twenty.viewportHeightDp,
            0.001f,
        )

        val single = LandscapeLayout.favoritesGrid(count = 1, geometry = g, rowSpacingDp = 56.3f)
        assertEquals(1, single.columns)
        assertEquals(1, single.rowsPerColumn)
    }

    @Test
    fun `overlay bounds are centered width capped and settled inside safe insets`() {
        val insets = EdgeInsetsDp(left = 32f, top = 24f, right = 8f, bottom = 24f)
        val g = geo(insets)
        val safe = g.safeBounds
        val sheet = LandscapeLayout.sheetBounds(g)
        assertEquals(640f, sheet.width, 0.001f)
        assertEquals(safe.left + (safe.width - 640f) / 2f, sheet.left, 0.001f)
        assertEquals(sheet.left - safe.left, safe.right - sheet.right, 0.01f)
        assertEquals(safe.top, sheet.top, 0.001f)
        assertEquals(safe.bottom, sheet.bottom, 0.001f)

        val search = LandscapeLayout.searchBounds(g)
        assertEquals(560f, search.width, 0.001f)
        assertEquals(safe.top + Tuning.LandscapeSearchTopPaddingDp, search.top, 0.001f)
        assertEquals(safe.bottom - Tuning.LandscapeSearchBottomGapDp, search.bottom, 0.001f)

        val today = LandscapeLayout.todayBounds(g)
        assertEquals(620f, today.width, 0.001f)
        assertEquals(safe.left + (safe.width - 620f) / 2f, today.left, 0.001f)
        assertEquals(safe.top + Tuning.LandscapeTodayTopPaddingDp, today.top, 0.001f)
        assertEquals(safe.bottom - Tuning.LandscapeTodayBottomPaddingDp, today.bottom, 0.001f)

        val panel = LandscapeLayout.widgetsPanelBounds(g)
        assertEquals(600f, panel.width, 0.001f)
        assertEquals(safe.top + Tuning.LandscapeWidgetsPanelTopPaddingDp, panel.top, 0.001f)
        assertEquals(safe.bottom - Tuning.LandscapeWidgetsPanelBottomPaddingDp, panel.bottom, 0.001f)

        val menu = LandscapeLayout.contextMenuBounds(g)
        assertEquals(368f, menu.width, 0.001f)
        assertTrue(menu.left >= safe.left && menu.right <= safe.right)
        assertTrue(menu.top >= safe.top && menu.bottom <= safe.bottom)
    }

    @Test
    fun `overlay bounds shrink on narrow viewports and two column threshold is explicit`() {
        val narrow = LandscapeLayout.geometry(480f, 320f, EdgeInsetsDp(left = 20f, right = 20f, top = 10f, bottom = 10f))
        val sheet = LandscapeLayout.sheetBounds(narrow)
        assertEquals(480f - 40f - 48f, sheet.width, 0.001f)
        assertTrue(sheet.left >= narrow.safeBounds.left && sheet.right <= narrow.safeBounds.right)
        assertTrue(LandscapeLayout.twoColumnEnabled(600f))
        assertEquals(Tuning.LandscapeSettingsTwoColumnMinWidthDp, 520f, 0.001f)
        assertFalse(LandscapeLayout.twoColumnEnabled(519f))
    }

    @Test
    fun `home surfaces sit in the secondary pane with 48dp targets`() {
        val g = geo()
        val glance = LandscapeLayout.glanceBounds(g)
        assertTrue(glance.left >= g.secondaryPane.left)
        assertTrue(glance.right <= g.secondaryPane.right)
        assertEquals(g.secondaryPane.right, glance.right, 0.001f)
        assertEquals(
            minOf(Tuning.GlanceColumnWidthDp, g.secondaryPane.width),
            glance.width,
            0.001f,
        )

        val media = LandscapeLayout.mediaCardBounds(g)
        assertEquals(g.secondaryPane.left, media.left, 0.001f)
        assertEquals(g.secondaryPane.right, media.right, 0.001f)
        assertEquals(g.secondaryPane.bottom - Tuning.LandscapeMediaCardBottomPaddingDp, media.bottom, 0.001f)
        assertTrue(media.top >= g.secondaryPane.top)

        val tab = LandscapeLayout.widgetsTabBounds(g)
        assertEquals(48f, tab.width, 0.001f)
        assertEquals(48f, tab.height, 0.001f)
        assertTrue(tab.left >= g.secondaryPane.left && tab.right <= g.secondaryPane.right)
        assertTrue(tab.top >= g.secondaryPane.top)
        assertTrue(tab.bottom <= media.top + 0.001f)
    }

    @Test
    fun `clock and date press targets stay at least 48dp in the primary pane`() {
        val g = geo()
        val clock = LandscapeLayout.clockBounds(g, showDate = true)
        assertTrue(clock.width >= 48f)
        assertTrue(clock.height >= 48f)
        assertEquals(g.primaryPane.left, clock.left, 0.001f)
        val date = LandscapeLayout.datePressBounds(g)
        assertTrue(date.height >= 48f)
        assertTrue(date.top >= clock.top)
        assertEquals(clock.height >= 48f, true)
        val noDate = LandscapeLayout.clockBounds(g, showDate = false)
        assertTrue(noDate.height >= 48f)
    }

    @Test
    fun `narrow landscape glance fits the available pane`() {
        val narrow = LandscapeLayout.geometry(480f, 320f)
        val glance = LandscapeLayout.glanceBounds(narrow)
        assertTrue(glance.left >= narrow.secondaryPane.left)
        assertTrue(glance.right <= narrow.secondaryPane.right + 0.001f)
        assertEquals(
            minOf(Tuning.GlanceColumnWidthDp, narrow.secondaryPane.width),
            glance.width,
            0.001f,
        )
        assertTrue(glance.width >= 80f)
    }

    @Test
    fun `left handed landscape mirrors rail panes favorites and gestures`() {
        val g = geo(mirrored = true)
        val r = geo(mirrored = false)
        assertEquals(48f, g.railStrip.width, 0.001f)
        assertEquals(g.safeBounds.left, g.railStrip.left, 0.001f)
        assertEquals(g.railStrip.right, g.paneRegion.left, 0.001f)
        assertTrue(g.primaryPane.left > g.secondaryPane.left)
        assertEquals(g.safeBounds.right - Tuning.LandscapePanePaddingDp, g.primaryPane.right, 0.001f)
        assertEquals(-r.waveDirection, g.waveDirection, 0.001f)
        assertEquals(1f, g.waveDirection, 0.001f)
        assertEquals(g.railStrip.left + Tuning.RailCenterFromEndDp, g.railCenterXDp, 0.001f)

        val grid = LandscapeLayout.favoritesGrid(8, g, 56.3f)
        assertEquals(2, grid.columns)
        assertEquals(g.primaryPane.right, LandscapeLayout.favoritesCellLeftDp(0, grid, g) + grid.columnWidthDp, 0.001f)
        val second = LandscapeLayout.favoritesCellLeftDp(1, grid, g)
        assertTrue(second < LandscapeLayout.favoritesCellLeftDp(0, grid, g))
        assertTrue(second >= g.primaryPane.left - 0.01f)

        val glance = LandscapeLayout.glanceBounds(g)
        assertEquals(g.secondaryPane.left, glance.left, 0.001f)
        val clock = LandscapeLayout.clockBounds(g, showDate = true)
        assertEquals(g.primaryPane.right, clock.right, 0.001f)
    }

    @Test
    fun `landscape geometry respects cutout insets in both landscape rotations`() {
        // Rotation 90: cutout on one side; rotation 270: mirrored cutout on the other.
        val rot90 = geo(EdgeInsetsDp(left = 36f, top = 20f, right = 0f, bottom = 18f))
        val rot270 = geo(EdgeInsetsDp(left = 0f, top = 20f, right = 36f, bottom = 18f))
        assertEquals(36f, rot90.safeBounds.left, 0.001f)
        assertEquals(0f, rot90.safeBounds.right - w, 0.001f)
        assertEquals(0f, rot270.safeBounds.left, 0.001f)
        assertEquals(w - 36f, rot270.safeBounds.right, 0.001f)
        assertEquals(w - 36f, rot270.railStrip.right, 0.001f)
        assertEquals(w - 36f, rot270.railStrip.right, 0.001f)
        assertTrue(rot270.railStrip.left >= rot270.safeBounds.left)
        assertTrue(rot90.paneRegion.left >= 36f)
        assertTrue(rot270.safeBounds.top == 20f && rot270.safeBounds.bottom == h - 18f)
        assertEquals(20f + 8f, rot90.railTopDp, 0.001f)
        assertEquals(h - 18f - 8f, rot90.railBottomDp, 0.001f)
        val ys = LandscapeLayout.railYs(28, rot90)
        assertTrue(ys.first() >= rot90.railTopDp - 0.001f)
        assertTrue(ys.last() <= rot90.railBottomDp + 0.001f)
    }
}
