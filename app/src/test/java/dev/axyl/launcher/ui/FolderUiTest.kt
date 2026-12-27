package dev.axyl.launcher.ui

import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.data.AppFolder
import dev.axyl.launcher.data.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderUiTest {
    private fun app(
        pkg: String,
        label: String = pkg,
        userSerial: Long = 0L,
    ) = AppEntry(
        packageName = pkg,
        className = "$pkg.Main",
        label = label,
        initial = label.take(1).uppercase(),
        sortKey = label.lowercase(),
        firstInstallTime = 0L,
        userSerial = userSerial,
    )

    @Test
    fun `folder preview arranges one to four apps and collapses overflow`() {
        assertTrue(FolderMath.previewCells(0).isEmpty())

        val one = FolderMath.previewCells(1)
        assertEquals(1, one.size)
        assertEquals(0, one.single().appIndex)
        assertEquals(0, one.single().overflowCount)

        val two = FolderMath.previewCells(2)
        assertEquals(listOf(0, 1), two.map { it.appIndex })

        val three = FolderMath.previewCells(3)
        assertEquals(listOf(0, 1, 2), three.map { it.appIndex })

        val four = FolderMath.previewCells(4)
        assertEquals(listOf(0, 1, 2, 3), four.map { it.appIndex })
        assertTrue(four.all { it.overflowCount == 0 })

        val many = FolderMath.previewCells(7)
        assertEquals(listOf(0, 1, 2), many.map { it.appIndex }.filterNotNull())
        assertNull(many[3].appIndex)
        assertEquals(4, many[3].overflowCount)
    }

    @Test
    fun `folder grid uses three portrait and four landscape columns then steps down`() {
        assertEquals(
            Tuning.FolderPanelColumns,
            FolderMath.gridColumns(landscape = false, fontScale = 1f),
        )
        assertEquals(
            Tuning.FolderPanelWideColumns,
            FolderMath.gridColumns(landscape = true, fontScale = 1f),
        )
        assertEquals(
            Tuning.FolderPanelColumns,
            FolderMath.gridColumns(landscape = true, fontScale = Tuning.FolderPanelWideFontScale + 0.01f),
        )
        assertEquals(
            Tuning.FolderPanelColumns,
            FolderMath.gridColumns(landscape = true, fontScale = Tuning.FolderPanelLargeFontScale + 0.01f),
        )
        assertEquals(
            Tuning.FolderPanelNarrowColumns,
            FolderMath.gridColumns(landscape = false, fontScale = Tuning.FolderPanelLargeFontScale + 0.01f),
        )
        assertEquals(
            Tuning.FolderPanelNarrowColumns,
            FolderMath.gridColumns(landscape = true, fontScale = Tuning.FolderPanelNarrowFontScale + 0.01f),
        )
    }

    @Test
    fun `folder panel width respects max and side margins`() {
        assertEquals(
            Tuning.FolderPanelMaxWidthDp,
            FolderMath.panelWidthDp(1000f, landscape = false),
            0.001f,
        )
        assertEquals(
            Tuning.FolderPanelLandscapeMaxWidthDp,
            FolderMath.panelWidthDp(1000f, landscape = true),
            0.001f,
        )
        val narrow = FolderMath.panelWidthDp(300f, landscape = false)
        assertEquals(300f - Tuning.FolderPanelSideMarginDp * 2f, narrow, 0.001f)
    }

    @Test
    fun `resolver keeps folder order and hides unresolved or hidden apps`() {
        val a = app("com.a", "Alpha")
        val b = app("com.b", "Beta")
        val c = app("com.c", "Gamma")
        val hidden = app("com.hidden", "Hidden")
        val settings = LauncherSettings(
            favorites = listOf(a.key, "folder:f1", c.key),
            folders = listOf(
                AppFolder("f1", "Work", listOf(b.key, hidden.key, "com.missing/.Main")),
                AppFolder("f2", "Ghost", listOf("com.missing/.Main")),
            ),
            hiddenApps = setOf(hidden.key),
        )

        val items = HomeItemResolver.resolve(settings, listOf(a, b, c, hidden).associateBy { it.key })

        assertEquals(3, items.size)
        assertEquals(HomeItemUi.App(a), items[0])
        val folder = items[1] as HomeItemUi.Folder
        assertEquals("f1", folder.id)
        assertEquals("Work", folder.name)
        assertEquals(listOf(b), folder.apps)
        assertEquals(HomeItemUi.App(c), items[2])
        assertEquals("folder:f1", folder.token)
    }

    @Test
    fun `folder notification count sums distinct packages only`() {
        val primary = app("com.a", "Alpha")
        val workTwin = app("com.a", "Alpha", userSerial = 10L)
        val other = app("com.b", "Beta")
        val folder = HomeItemUi.Folder(id = "f1", name = "Work", apps = listOf(primary, workTwin, other))
        val counts = mapOf("com.a" to 3, "com.b" to 5, "com.c" to 9)

        assertEquals(8, HomeItemResolver.aggregateNotifications(folder, counts))
        assertNull(HomeItemResolver.badgeText(0))
        assertEquals("8", HomeItemResolver.badgeText(8))
        assertTrue(HomeItemResolver.badgeText(120)!!.startsWith("99"))
    }
}
