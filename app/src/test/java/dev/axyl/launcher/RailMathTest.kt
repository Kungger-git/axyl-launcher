package dev.axyl.launcher

import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.apps.AppIndex
import dev.axyl.launcher.ui.RailEntry
import dev.axyl.launcher.ui.RailMath
import dev.axyl.launcher.ui.RailSections
import dev.axyl.launcher.ui.railEntryLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RailMathTest {
    private fun app(label: String, initial: String, install: Long = 0L) = AppEntry(
        packageName = "pkg.$label",
        className = "pkg.$label.Main",
        label = label,
        initial = initial,
        sortKey = label.lowercase(),
        firstInstallTime = install,
    )

    private fun index(vararg entries: AppEntry): AppIndex {
        val sorted = entries.sortedBy { it.sortKey }
        return AppIndex.build(sorted)
    }

    @Test
    fun `rail is star, present letters, optional other, launcher`() {
        val index = index(
            app("Calendar", "C"),
            app("Alpha", "A"),
            app("Zebra", "Z"),
            app("123", "#"),
            app("Beta", "B"),
        )
        val entries = RailEntry.build(index)
        assertEquals(
            listOf(
                RailEntry.Star,
                RailEntry.Letter("A"),
                RailEntry.Letter("B"),
                RailEntry.Letter("C"),
                RailEntry.Letter("Z"),
                RailEntry.Other,
                RailEntry.Launcher,
            ),
            entries,
        )
    }

    @Test
    fun `rail entry labels are spoken names for every glyph`() {
        assertEquals("Favorites", railEntryLabel(RailEntry.Star))
        assertEquals("A", railEntryLabel(RailEntry.Letter("A")))
        assertEquals("#", railEntryLabel(RailEntry.Other))
        assertEquals(Tuning.LauncherSectionTitle, railEntryLabel(RailEntry.Launcher))
    }

    @Test
    fun `rail omits other when every app is latin`() {
        val index = index(app("Alpha", "A"), app("Zebra", "Z"))
        assertEquals(
            listOf(RailEntry.Star, RailEntry.Letter("A"), RailEntry.Letter("Z"), RailEntry.Launcher),
            RailEntry.build(index),
        )
    }

    @Test
    fun `reference count spans 330 to 746 with 19 dp pitch`() {
        val ys = RailMath.railYs(23)
        assertEquals(330f, ys.first(), 0.01f)
        assertEquals(746f, ys.last(), 0.01f)
        assertEquals((746f - 330f) / 22f, ys[1] - ys[0], 0.001f)
        assertTrue(ys[1] - ys[0] <= Tuning.RailPitchDp + 0.0001f)
    }

    @Test
    fun `small rail keeps pitch and stays centred in the band`() {
        val ys = RailMath.railYs(5)
        assertEquals(538f, ys[2], 0.001f)
        assertEquals(Tuning.RailPitchDp, ys[1] - ys[0], 0.001f)
        assertEquals(538f - 2 * Tuning.RailPitchDp, ys.first(), 0.001f)
        assertEquals(538f + 2 * Tuning.RailPitchDp, ys.last(), 0.001f)
    }

    @Test
    fun `nearest index clamps beyond both ends`() {
        val ys = floatArrayOf(330f, 349f, 368f)
        assertEquals(0, RailMath.nearestIndex(ys, -100f))
        assertEquals(0, RailMath.nearestIndex(ys, 339f))
        assertEquals(1, RailMath.nearestIndex(ys, 340f))
        assertEquals(2, RailMath.nearestIndex(ys, 900f))
        assertEquals(-1, RailMath.nearestIndex(FloatArray(0), 10f))
    }

    @Test
    fun `settle direction follows rail positions across skipped letters`() {
        assertEquals(1, RailMath.settleDirection(0, 1))
        assertEquals(1, RailMath.settleDirection(1, 5))
        assertEquals(1, RailMath.settleDirection(5, 6))
        assertEquals(-1, RailMath.settleDirection(6, 5))
        assertEquals(-1, RailMath.settleDirection(5, 1))
        assertEquals(-1, RailMath.settleDirection(1, 0))
        assertEquals(0, RailMath.settleDirection(3, 3))
    }

    @Test
    fun `scrub y clamps to first and last glyph centres`() {
        val ys = RailMath.railYs(23)
        assertEquals(ys.first(), RailMath.clampToRail(-100f, ys), 0.001f)
        assertEquals(ys.first(), RailMath.clampToRail(ys.first() - 0.1f, ys), 0.001f)
        assertEquals(ys[5], RailMath.clampToRail(ys[5], ys), 0.001f)
        assertEquals(ys.last(), RailMath.clampToRail(ys.last() + 0.1f, ys), 0.001f)
        assertEquals(ys.last(), RailMath.clampToRail(2000f, ys), 0.001f)
        assertEquals(42f, RailMath.clampToRail(42f, FloatArray(0)), 0.001f)
    }

    @Test
    fun `touch bounds add half an entry pitch past first and last glyphs`() {
        val ys = RailMath.railYs(23)
        val pitch = ys[1] - ys[0]
        val bounds = RailMath.touchBounds(ys)!!
        assertEquals(ys.first() - pitch / 2f, bounds.start, 0.001f)
        assertEquals(ys.last() + pitch / 2f, bounds.endInclusive, 0.001f)
        assertTrue(RailMath.isWithinTouchBounds(ys.first(), ys))
        assertTrue(RailMath.isWithinTouchBounds(ys[10], ys))
        assertTrue(RailMath.isWithinTouchBounds(ys.last(), ys))
        assertTrue(RailMath.isWithinTouchBounds(bounds.start, ys))
        assertTrue(RailMath.isWithinTouchBounds(bounds.endInclusive, ys))
        assertTrue(!RailMath.isWithinTouchBounds(bounds.start - 0.01f, ys))
        assertTrue(!RailMath.isWithinTouchBounds(bounds.endInclusive + 0.01f, ys))
    }

    @Test
    fun `touch bounds for single entry use fallback pitch and empty rail has none`() {
        val single = RailMath.touchBounds(floatArrayOf(500f), fallbackPitch = 20f)!!
        assertEquals(490f, single.start, 0.001f)
        assertEquals(510f, single.endInclusive, 0.001f)
        assertTrue(!RailMath.isWithinTouchBounds(489f, floatArrayOf(500f), fallbackPitch = 20f))
        assertEquals(null, RailMath.touchBounds(FloatArray(0)))
        assertTrue(!RailMath.isWithinTouchBounds(500f, FloatArray(0)))
    }

    @Test
    fun `amplitude follows finger left of rail and clamps`() {
        assertEquals(Tuning.WaveAmplitudeMinDp, RailMath.amplitudeForFinger(0f), 0.001f)
        assertEquals(Tuning.WaveAmplitudeMinDp, RailMath.amplitudeForFinger(20f), 0.001f)
        assertEquals(
            (Tuning.WaveAmplitudeMinDp + Tuning.WaveAmplitudeMaxDp) / 2f,
            RailMath.amplitudeForFinger(-Tuning.WaveAmplitudeFingerSpanDp / 2f),
            0.001f,
        )
        assertEquals(
            Tuning.WaveAmplitudeMaxDp,
            RailMath.amplitudeForFinger(-Tuning.WaveAmplitudeFingerSpanDp),
            0.001f,
        )
        assertEquals(Tuning.WaveAmplitudeMaxDp, RailMath.amplitudeForFinger(-999f), 0.001f)
    }

    @Test
    fun `wave is a leftward gaussian centred on the finger`() {
        val a = 100f
        val sigma = 80f
        assertEquals(-a, RailMath.waveOffsetDp(0f, a, sigma), 0.001f)
        val atSigma = RailMath.waveOffsetDp(sigma, a, sigma)
        assertEquals(-a * Math.exp(-0.5).toFloat(), atSigma, 0.01f)
        assertEquals(
            RailMath.waveOffsetDp(40f, a, sigma),
            RailMath.waveOffsetDp(-40f, a, sigma),
            0.0001f,
        )
        assertEquals(-a * Math.exp(-4.5).toFloat(), RailMath.waveOffsetDp(3 * sigma, a, sigma), 0.01f)
        assertEquals(0f, RailMath.waveOffsetDp(10f, 0f, sigma), 0f)
    }

    @Test
    fun `every section header sits at the fixed group top for a full alphabet list`() {
        val index = index(*(('A'..'Z').map { app("App $it", "$it") }).toTypedArray())
        val entries = RailEntry.build(index)
        val sections = RailSections.build(entries, index)
        assertEquals(('A'..'Z').map { it.toString() } + "Launcher", sections.map { it.title })
        assertTrue(sections.all { it.headerTopDp == Tuning.GroupHeaderTopDp })
        // Even the short tail sections (X, Y, Z, Launcher) stay at the same top as A-W.
        assertEquals(Tuning.GroupHeaderTopDp, sections.first { it.title == "X" }.headerTopDp, 0f)
        assertEquals(Tuning.GroupHeaderTopDp, sections.first { it.title == "Y" }.headerTopDp, 0f)
        assertEquals(Tuning.GroupHeaderTopDp, sections.first { it.title == "Z" }.headerTopDp, 0f)
        assertEquals(Tuning.GroupHeaderTopDp, sections.last().headerTopDp, 0f)
    }

    @Test
    fun `short two letter list keeps every section at the fixed group top`() {
        val index = index(app("Alpha", "A"), app("Zulu", "Z"))
        val entries = RailEntry.build(index)
        val sections = RailSections.build(entries, index)
        assertEquals(listOf("A", "Z", "Launcher"), sections.map { it.title })
        assertTrue(sections.all { it.headerTopDp == Tuning.GroupHeaderTopDp })
    }

    @Test
    fun `section heights follow row spacing and launcher base rows`() {
        val index = index(app("Alpha", "A"), app("Anvil", "A"), app("123", "#"))
        val letter = RailSections.sectionHeightDp(RailEntry.Letter("A"), index, rowSpacingDp = 60f)
        assertEquals(Tuning.GroupHeaderBlockDp + 2 * 60f + Tuning.SectionBottomMarginDp, letter, 0.001f)
        val missing = RailSections.sectionHeightDp(RailEntry.Letter("Q"), index, rowSpacingDp = 60f)
        assertEquals(Tuning.GroupHeaderBlockDp + Tuning.SectionBottomMarginDp, missing, 0.001f)
        val other = RailSections.sectionHeightDp(RailEntry.Other, index, rowSpacingDp = 60f)
        assertEquals(Tuning.GroupHeaderBlockDp + 60f + Tuning.SectionBottomMarginDp, other, 0.001f)
        val launcher60 = RailSections.sectionHeightDp(RailEntry.Launcher, index, rowSpacingDp = 60f)
        val launcher46 = RailSections.sectionHeightDp(RailEntry.Launcher, index, rowSpacingDp = 46f)
        assertEquals(
            Tuning.GroupHeaderBlockDp + Tuning.LauncherBaseRowCount * 60f + Tuning.SectionBottomMarginDp,
            launcher60,
            0.001f,
        )
        assertEquals((60f - 46f) * Tuning.LauncherBaseRowCount, launcher60 - launcher46, 0.001f)
    }

    @Test
    fun `sections include letters in rail order and launcher last`() {
        val index = index(
            app("Alpha", "A"),
            app("Beta", "B"),
            app("Beta Two", "B"),
            app("Charlie", "C"),
            app("Delta", "D"),
            app("Echo", "E"),
            app("Foxtrot", "F"),
            app("Golf", "G"),
            app("Hotel", "H"),
            app("Zebra", "Z"),
        )
        val entries = RailEntry.build(index)
        val sections = RailSections.build(entries, index)
        assertEquals((1..entries.lastIndex).toList(), sections.map { it.railIndex })
        assertEquals(
            listOf("A", "B", "C", "D", "E", "F", "G", "H", "Z", "Launcher"),
            sections.map { it.title },
        )
        assertEquals(1, sections[0].apps.size)
        assertEquals(2, sections[1].apps.size)
        val launcher = sections.last()
        assertEquals(RailEntry.Launcher, launcher.entry)
        assertTrue(sections.all { it.headerTopDp == Tuning.GroupHeaderTopDp })
        assertEquals(
            Tuning.GroupHeaderBlockDp + Tuning.LauncherBaseRowCount * Tuning.GroupRowPitchDp +
                Tuning.SectionBottomMarginDp,
            RailSections.sectionHeightDp(RailEntry.Launcher, index),
            0.01f,
        )
    }
}
