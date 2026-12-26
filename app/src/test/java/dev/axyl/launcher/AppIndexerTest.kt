package dev.axyl.launcher

import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.apps.AppIndex
import dev.axyl.launcher.apps.AppIndexer
import dev.axyl.launcher.apps.DefaultFavorites
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIndexerTest {
    private fun entry(label: String, pkg: String = "pkg.${label.lowercase()}") = AppEntry(
        packageName = pkg,
        className = "Main",
        label = label,
        initial = AppIndexer.initialOf(label),
        sortKey = AppIndexer.sortKey(label),
        firstInstallTime = 0L,
    )

    @Test
    fun `initial folds case and diacritics`() {
        assertEquals("C", AppIndexer.initialOf("Camera"))
        assertEquals("E", AppIndexer.initialOf("éclair"))
        assertEquals("Z", AppIndexer.initialOf("  zed"))
        assertEquals("A", AppIndexer.initialOf("Ångström"))
    }

    @Test
    fun `non letters go to the other bucket`() {
        assertEquals("#", AppIndexer.initialOf(""))
        assertEquals("#", AppIndexer.initialOf("   "))
        assertEquals("#", AppIndexer.initialOf("123 Sync"))
        assertEquals("#", AppIndexer.initialOf("ßeta"))
        assertEquals("#", AppIndexer.initialOf("日本語"))
    }

    @Test
    fun `sort key is trimmed lowercase and accent free`() {
        assertEquals("eclair", AppIndexer.sortKey("  Éclair "))
        assertEquals("camera", AppIndexer.sortKey("Camera"))
    }

    @Test
    fun `index contains only letters with apps plus other`() {
        val entries = listOf(
            entry("Alpha", "a.alpha"),
            entry("Beta", "b.beta"),
            entry("Brave", "b.brave"),
            entry("Zed", "z.zed"),
            entry("123 Sync", "o.sync"),
        )
        val index = AppIndex.build(entries)
        assertEquals(listOf("A", "B", "Z"), index.letters)
        assertEquals(listOf("Beta", "Brave"), index.byLetter.getValue("B").map { it.label })
        assertEquals(listOf("123 Sync"), index.other.map { it.label })
        assertEquals("b.brave/Main", index.byKey.getValue("b.brave/Main").key)
        assertTrue(index.byLetter.keys.none { it == "C" })
    }

    @Test
    fun `default seed follows the reference order when every app exists`() {
        val labels = listOf(
            "Brave", "Camera", "Claude", "JW Library", "Maps",
            "Settings", "Spotify", "Termux", "Notes", "Zed",
        )
        val indices = DefaultFavorites.seedIndices(labels)
        assertEquals(listOf(1, 2, 6, 3, 4, 0, 7, 5), indices)
        assertEquals(
            listOf("Camera", "Claude", "Spotify", "JW Library", "Maps", "Brave", "Termux", "Settings"),
            indices.map { labels[it] },
        )
    }

    @Test
    fun `default seed fills missing slots alphabetically and never duplicates`() {
        val labels = listOf("Alpha", "Camera", "Beta", "Claude", "Gamma")
        assertEquals(listOf(1, 3, 0), DefaultFavorites.seedIndices(labels, count = 3))
        assertEquals(listOf(1, 3, 0, 2, 4), DefaultFavorites.seedIndices(labels, count = 8))
        assertEquals(emptyList<Int>(), DefaultFavorites.seedIndices(emptyList()))
    }
}
