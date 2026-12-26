package dev.axyl.launcher

import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.apps.AppIndex
import dev.axyl.launcher.apps.AppIndexer
import dev.axyl.launcher.apps.LauncherIndex
import dev.axyl.launcher.ui.RailEntry
import dev.axyl.launcher.ui.RailMath
import dev.axyl.launcher.ui.RailSections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherIndexTest {
    private fun app(label: String, pkg: String = "pkg.${label.lowercase()}", install: Long = 0L): AppEntry {
        val trimmed = label.trim()
        return AppEntry(
            packageName = pkg,
            className = "$pkg.Main",
            label = trimmed,
            initial = AppIndexer.initialOf(trimmed),
            sortKey = AppIndexer.sortKey(trimmed),
            firstInstallTime = install,
        )
    }

    @Test
    fun `hidden apps leave the visible index and stay available for the hidden list`() {
        val a = app("Alpha")
        val b = app("Beta")
        val c = app("Café")
        val raw = AppIndex.build(listOf(a, b, c).sortedBy { it.sortKey })
        val hiddenKey = b.key
        val visible = LauncherIndex.visibleIndex(raw, emptyMap(), setOf(hiddenKey))
        assertEquals(listOf(a, c), visible.all)
        assertEquals(listOf("A", "C"), visible.letters)
        assertEquals(emptyList<AppEntry>(), visible.byLetter["B"].orEmpty())
        assertEquals(listOf(b), LauncherIndex.hiddenEntries(raw, emptyMap(), setOf(hiddenKey)))
    }

    @Test
    fun `rename re-buckets and re-sorts by the new label`() {
        val alpha = app("Alpha")
        val beta = app("Beta")
        val raw = AppIndex.build(listOf(alpha, beta))
        val renamed = LauncherIndex.visibleIndex(raw, mapOf(beta.key to "Zulu"), emptySet())
        assertEquals(listOf("Alpha", "Zulu"), renamed.all.map { it.label })
        assertEquals(listOf("A", "Z"), renamed.letters)
        assertEquals("Zulu", renamed.byKey.getValue(beta.key).label)
        assertEquals("Z", renamed.byKey.getValue(beta.key).initial)
        // Hidden list also uses the rename override.
        val hidden = LauncherIndex.hiddenEntries(raw, mapOf(beta.key to "Zulu"), setOf(beta.key))
        assertEquals("Zulu", hidden.single().label)
    }

    @Test
    fun `blank rename override keeps the original label`() {
        val alpha = app("Alpha")
        val renamed = LauncherIndex.renamed(alpha, mapOf(alpha.key to "  "))
        assertEquals(alpha, renamed)
    }

    @Test
    fun `sections and rail follow renames and hidden apps`() {
        val a = app("Alpha")
        val b = app("Beta")
        val c = app("Charlie")
        val raw = AppIndex.build(listOf(a, b, c))
        val visible = LauncherIndex.visibleIndex(
            raw = raw,
            renameOverrides = mapOf(b.key to "Zed"),
            hiddenApps = setOf(c.key),
        )
        val entries = RailEntry.build(visible)
        assertEquals(
            listOf(RailEntry.Star, RailEntry.Letter("A"), RailEntry.Letter("Z"), RailEntry.Launcher),
            entries,
        )
        val sections = RailSections.build(entries, visible, rowSpacingDp = 60f)
        assertTrue(sections.all { it.headerTopDp == Tuning.GroupHeaderTopDp })
        val last = sections.last()
        val lastBottom = last.headerTopDp + Tuning.GroupHeaderBlockDp +
            Tuning.LauncherBaseRowCount * 60f + Tuning.SectionBottomMarginDp
        // Short list: every section sits at the fixed group top with the live 60 dp row pitch.
        assertEquals(423.3f, lastBottom, 0.01f)
        assertEquals("Zed", sections.first { it.title == "Z" }.apps.single().label)
        assertTrue(sections.none { it.title == "C" })
    }

    @Test
    fun `row spacing setting changes section heights`() {
        val alpha = app("Alpha")
        val index = AppIndex.build(listOf(alpha))
        val tight = RailSections.sectionHeightDp(RailEntry.Letter("A"), index, 46f)
        val wide = RailSections.sectionHeightDp(RailEntry.Letter("A"), index, 68f)
        assertEquals(22f, wide - tight, 0f)
        val built = RailSections.build(listOf(RailEntry.Star, RailEntry.Letter("A")), index, 46f).single()
        assertEquals(Tuning.GroupHeaderBlockDp + 46f + Tuning.SectionBottomMarginDp, built.let {
            RailSections.sectionHeightDp(RailEntry.Letter("A"), index, 46f)
        }, 0f)
    }

    @Test
    fun `wave math accepts live amplitude settings`() {
        val mid = RailMath.amplitudeForFinger(-48f, minDp = 24f, maxDp = 160f)
        assertEquals(24f + (160f - 24f) / 2f, mid, 0.01f)
        val capped = RailMath.amplitudeForFinger(-999f, minDp = 24f, maxDp = 56f)
        assertEquals(56f, capped, 0f)
    }
}
