package dev.axyl.launcher

import dev.axyl.launcher.ui.FavoritesScrollMath
import dev.axyl.launcher.ui.HomeGestureMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGesturesTest {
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
}
