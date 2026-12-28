package dev.axyl.launcher

import dev.axyl.launcher.ui.EdgeInsetsDp
import dev.axyl.launcher.ui.FavoritesScrollMath
import dev.axyl.launcher.ui.HomeGestureMath
import dev.axyl.launcher.ui.HomePagerMath
import dev.axyl.launcher.ui.WidgetPageLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGesturesTest {
    @Test
    fun `system rtl and left-handed mirroring combine exclusively`() {
        assertEquals(false, dev.axyl.launcher.ui.HomeMirroring.mirrored(leftHanded = false, rtl = false))
        assertEquals(true, dev.axyl.launcher.ui.HomeMirroring.mirrored(leftHanded = true, rtl = false))
        assertEquals(true, dev.axyl.launcher.ui.HomeMirroring.mirrored(leftHanded = false, rtl = true))
        assertEquals(false, dev.axyl.launcher.ui.HomeMirroring.mirrored(leftHanded = true, rtl = true))
    }

    @Test
    fun `upward swipe requires vertical dominance and threshold`() {
        assertTrue(HomeGestureMath.isUpwardSwipe(totalDx = 0f, totalDy = -80f, thresholdPx = 56f))
        assertTrue(HomeGestureMath.isUpwardSwipe(totalDx = 30f, totalDy = -80f, thresholdPx = 56f))
        assertFalse(HomeGestureMath.isUpwardSwipe(totalDx = 0f, totalDy = -40f, thresholdPx = 56f))
        assertFalse(HomeGestureMath.isUpwardSwipe(totalDx = 0f, totalDy = 80f, thresholdPx = 56f))
        assertFalse(HomeGestureMath.isUpwardSwipe(totalDx = 100f, totalDy = -60f, thresholdPx = 56f))
        assertFalse(HomeGestureMath.isUpwardSwipe(totalDx = 0f, totalDy = -80f, thresholdPx = 0f))
    }

    @Test
    fun `horizontal drag does not trigger swipe down or up`() {
        assertFalse(HomeGestureMath.isUpwardSwipe(totalDx = -72f, totalDy = -20f, thresholdPx = 56f))
        assertFalse(HomeGestureMath.isUpwardSwipe(totalDx = 72f, totalDy = 20f, thresholdPx = 56f))
    }

    @Test
    fun `favorites trigger search only while at the top`() {
        assertTrue(
            HomeGestureMath.shouldOpenSearchFromFavorites(
                totalDx = 0f,
                totalDy = -70f,
                thresholdPx = 56f,
                scrollAtTop = true,
            ),
        )
        assertFalse(
            HomeGestureMath.shouldOpenSearchFromFavorites(
                totalDx = 0f,
                totalDy = -70f,
                thresholdPx = 56f,
                scrollAtTop = false,
            ),
        )
        assertFalse(
            HomeGestureMath.shouldOpenSearchFromFavorites(
                totalDx = 0f,
                totalDy = 70f,
                thresholdPx = 56f,
                scrollAtTop = true,
            ),
        )
    }

    @Test
    fun `favorites fade starts only once scrolled`() {
        assertEquals(0f, FavoritesScrollMath.fadeFraction(scrollPx = 0f, fadePx = 24f), 0.001f)
        assertEquals(0.5f, FavoritesScrollMath.fadeFraction(scrollPx = 12f, fadePx = 24f), 0.001f)
        assertEquals(1f, FavoritesScrollMath.fadeFraction(scrollPx = 60f, fadePx = 24f), 0.001f)
        assertEquals(0f, FavoritesScrollMath.fadeFraction(scrollPx = 60f, fadePx = 0f), 0.001f)
    }

    @Test
    fun `scrollbar thumb maps scroll range proportionally`() {
        assertNull(FavoritesScrollMath.thumb(viewportPx = 500f, contentPx = 464f, scrollPx = 0f, minThumbPx = 32f))
        val top = FavoritesScrollMath.thumb(viewportPx = 500f, contentPx = 1000f, scrollPx = 0f, minThumbPx = 32f)
        assertNotNull(top)
        assertEquals(0f, top!!.topPx, 0.001f)
        assertEquals(250f, top.heightPx, 0.001f)
        val bottom = FavoritesScrollMath.thumb(viewportPx = 500f, contentPx = 1000f, scrollPx = 500f, minThumbPx = 32f)
        assertEquals(250f, bottom!!.topPx, 0.001f)
        val tiny = FavoritesScrollMath.thumb(viewportPx = 500f, contentPx = 100000f, scrollPx = 0f, minThumbPx = 32f)
        assertEquals(32f, tiny!!.heightPx, 0.001f)
        assertEquals(0f, FavoritesScrollMath.maxScrollPx(contentPx = 400f, viewportPx = 500f), 0.001f)
        assertEquals(500f, FavoritesScrollMath.maxScrollPx(contentPx = 1000f, viewportPx = 500f), 0.001f)
    }

    @Test
    fun `end gap is added only when favorites already overflow`() {
        assertEquals(240f, FavoritesScrollMath.contentHeightPx(rowsPx = 240f, viewportPx = 250f, endGapPx = 12f), 0.001f)
        assertEquals(252f, FavoritesScrollMath.contentHeightPx(rowsPx = 240f, viewportPx = 239f, endGapPx = 12f), 0.001f)
    }

    @Test
    fun `widget page sits left of home and right when mirrored`() {
        assertTrue(HomePagerMath.widgetPageOnLeft(mirrored = false))
        assertFalse(HomePagerMath.widgetPageOnLeft(mirrored = true))
        assertEquals(1f, HomePagerMath.revealSign(mirrored = false), 0.001f)
        assertEquals(-1f, HomePagerMath.revealSign(mirrored = true), 0.001f)

        // Normal: widget page starts one page left and slides into place.
        assertEquals(0f, HomePagerMath.pageOffsetPx(HomePagerMath.HOME, 0f, 1000f, false), 0.001f)
        assertEquals(-1000f, HomePagerMath.pageOffsetPx(HomePagerMath.WIDGETS, 0f, 1000f, false), 0.001f)
        assertEquals(500f, HomePagerMath.pageOffsetPx(HomePagerMath.HOME, 0.5f, 1000f, false), 0.001f)
        assertEquals(-500f, HomePagerMath.pageOffsetPx(HomePagerMath.WIDGETS, 0.5f, 1000f, false), 0.001f)
        assertEquals(1000f, HomePagerMath.pageOffsetPx(HomePagerMath.HOME, 1f, 1000f, false), 0.001f)
        assertEquals(0f, HomePagerMath.pageOffsetPx(HomePagerMath.WIDGETS, 1f, 1000f, false), 0.001f)

        // Mirrored: the widget page starts on the right and slides left into place.
        assertEquals(0f, HomePagerMath.pageOffsetPx(HomePagerMath.HOME, 0f, 1000f, true), 0.001f)
        assertEquals(1000f, HomePagerMath.pageOffsetPx(HomePagerMath.WIDGETS, 0f, 1000f, true), 0.001f)
        assertEquals(-500f, HomePagerMath.pageOffsetPx(HomePagerMath.HOME, 0.5f, 1000f, true), 0.001f)
        assertEquals(500f, HomePagerMath.pageOffsetPx(HomePagerMath.WIDGETS, 0.5f, 1000f, true), 0.001f)
        assertEquals(-1000f, HomePagerMath.pageOffsetPx(HomePagerMath.HOME, 1f, 1000f, true), 0.001f)
        assertEquals(0f, HomePagerMath.pageOffsetPx(HomePagerMath.WIDGETS, 1f, 1000f, true), 0.001f)
    }

    @Test
    fun `drag progress and settle honor mirroring and clamps`() {
        assertEquals(0.4f, HomePagerMath.progressFromDrag(0f, 400f, 1000f, false), 0.001f)
        assertEquals(0.4f, HomePagerMath.progressFromDrag(0f, -400f, 1000f, true), 0.001f)
        assertEquals(0.7f, HomePagerMath.progressFromDrag(1f, -300f, 1000f, false), 0.001f)
        assertEquals(0.7f, HomePagerMath.progressFromDrag(1f, 300f, 1000f, true), 0.001f)
        assertEquals(0f, HomePagerMath.progressFromDrag(0f, -400f, 1000f, false), 0.001f)
        assertEquals(1f, HomePagerMath.progressFromDrag(1f, 400f, 1000f, false), 0.001f)

        assertEquals(HomePagerMath.HOME, HomePagerMath.settleTarget(0.3f, 0f, 1000f, false))
        assertEquals(HomePagerMath.WIDGETS, HomePagerMath.settleTarget(0.4f, 0f, 1000f, false))
        assertEquals(HomePagerMath.WIDGETS, HomePagerMath.settleTarget(0.1f, 2000f, 1000f, false))
        assertEquals(HomePagerMath.HOME, HomePagerMath.settleTarget(0.9f, -2000f, 1000f, false))
        assertEquals(HomePagerMath.WIDGETS, HomePagerMath.settleTarget(0.1f, -2000f, 1000f, true))
        assertEquals(HomePagerMath.HOME, HomePagerMath.settleTarget(0.9f, 2000f, 1000f, true))
        // Moderate velocities below the fling threshold fall back to page position.
        assertEquals(HomePagerMath.HOME, HomePagerMath.settleTarget(0.2f, 900f, 1000f, false))
        assertEquals(HomePagerMath.WIDGETS, HomePagerMath.settleTarget(0.8f, -900f, 1000f, false))
    }

    @Test
    fun `widget page drags claim only horizontal travel toward the other page`() {
        assertTrue(HomePagerMath.canStartDrag(HomePagerMath.HOME, 80f, 20f, 20f, false))
        assertFalse(HomePagerMath.canStartDrag(HomePagerMath.HOME, -80f, 20f, 20f, false))
        assertFalse(HomePagerMath.canStartDrag(HomePagerMath.HOME, 80f, 80f, 20f, false))
        assertFalse(HomePagerMath.canStartDrag(HomePagerMath.HOME, 15f, 0f, 20f, false))
        assertTrue(HomePagerMath.canStartDrag(HomePagerMath.WIDGETS, -80f, 20f, 20f, false))
        assertFalse(HomePagerMath.canStartDrag(HomePagerMath.WIDGETS, 80f, 20f, 20f, false))

        assertTrue(HomePagerMath.canStartDrag(HomePagerMath.HOME, -80f, 20f, 20f, true))
        assertFalse(HomePagerMath.canStartDrag(HomePagerMath.HOME, 80f, 20f, 20f, true))
        assertTrue(HomePagerMath.canStartDrag(HomePagerMath.WIDGETS, 80f, 20f, 20f, true))
        assertFalse(HomePagerMath.canStartDrag(HomePagerMath.WIDGETS, -80f, 20f, 20f, true))
    }

    @Test
    fun `indicator visibility and dot order follow active page and mirroring`() {
        assertTrue(HomePagerMath.indicatorVisible(dragging = true, page = 0, progress = 0f))
        assertTrue(HomePagerMath.indicatorVisible(dragging = false, page = 1, progress = 1f))
        assertTrue(HomePagerMath.indicatorVisible(dragging = false, page = 0, progress = 0.2f))
        assertFalse(HomePagerMath.indicatorVisible(dragging = false, page = 0, progress = 0f))

        assertEquals(1, HomePagerMath.activeDotIndex(mirrored = false, activePage = HomePagerMath.HOME))
        assertEquals(0, HomePagerMath.activeDotIndex(mirrored = false, activePage = HomePagerMath.WIDGETS))
        assertEquals(0, HomePagerMath.activeDotIndex(mirrored = true, activePage = HomePagerMath.HOME))
        assertEquals(1, HomePagerMath.activeDotIndex(mirrored = true, activePage = HomePagerMath.WIDGETS))
    }

    @Test
    fun `widget page padding honors portrait landscape safe insets and slot widths`() {
        val zero = EdgeInsetsDp(0f, 0f, 0f, 0f)
        val portrait = WidgetPageLayout.contentPadding(384f, 832f, zero, scale = 1f)
        assertEquals(22f, portrait.leftDp, 0.001f)
        assertEquals(46f, portrait.topDp, 0.001f)
        assertEquals(22f, portrait.rightDp, 0.001f)
        assertEquals(38f, portrait.bottomDp, 0.001f)

        val landscape = WidgetPageLayout.contentPadding(832f, 384f, zero, scale = 1f)
        assertEquals(22f, landscape.leftDp, 0.001f)
        assertEquals(23f, landscape.topDp, 0.001f)
        assertEquals(22f, landscape.rightDp, 0.001f)
        assertEquals(28.5f, landscape.bottomDp, 0.001f)

        val insets = EdgeInsetsDp(left = 10f, top = 12f, right = 6f, bottom = 14f)
        val insetPortrait = WidgetPageLayout.contentPadding(384f, 832f, insets, scale = 1f)
        assertEquals(32f, insetPortrait.leftDp, 0.001f)
        assertEquals(58f, insetPortrait.topDp, 0.001f)
        assertEquals(28f, insetPortrait.rightDp, 0.001f)
        assertEquals(52f, insetPortrait.bottomDp, 0.001f)
        assertEquals(14f + 10f, WidgetPageLayout.indicatorBottomDp(insets, scale = 1f), 0.001f)

        val contentWidth = WidgetPageLayout.contentWidthDp(384f, insets, scale = 1f)
        assertEquals(324f, contentWidth, 0.001f)
        assertEquals(160f, WidgetPageLayout.slotWidthDp(true, contentWidth, 1f), 0.001f)
        assertEquals(324f, WidgetPageLayout.slotWidthDp(false, contentWidth, 1f), 0.001f)
        // Narrow scaled viewports cap the compact slot to the content width.
        assertEquals(120f, WidgetPageLayout.slotWidthDp(true, 120f, 1f), 0.001f)
    }
}
