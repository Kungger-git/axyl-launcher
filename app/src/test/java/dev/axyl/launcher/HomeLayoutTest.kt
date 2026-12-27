package dev.axyl.launcher

import dev.axyl.launcher.data.AppFolder
import dev.axyl.launcher.data.FolderCodec
import dev.axyl.launcher.data.HomeLayout
import dev.axyl.launcher.data.HomeLayoutRules
import dev.axyl.launcher.data.HomeSlot
import dev.axyl.launcher.data.LauncherSettings
import dev.axyl.launcher.data.SettingsBackup
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutTest {
    private fun layout(
        slots: List<String>,
        folders: List<AppFolder>,
    ) = HomeLayoutRules.sanitize(HomeLayoutRules.fromStored(slots, folders), emptySet())

    @Test
    fun `sanitize prunes hidden duplicates and empty or unreferenced folders`() {
        val dirty = HomeLayout(
            items = listOf(
                HomeSlot.App(" a "),
                HomeSlot.App("hidden"),
                HomeSlot.App("a"),
                HomeSlot.Folder("empty"),
                HomeSlot.Folder("f1"),
                HomeSlot.Folder("missing"),
                HomeSlot.Folder("f1"),
            ),
            folders = listOf(
                AppFolder("", "No id", listOf("x")),
                AppFolder("empty", "Empty", listOf("hidden")),
                AppFolder("f1", "  Work\n", listOf(" b ", "a", "b")),
                AppFolder("unused", "Unused", listOf("c")),
            ),
        )

        val clean = HomeLayoutRules.sanitize(dirty, setOf("hidden"))

        assertEquals(listOf(HomeSlot.App("a"), HomeSlot.Folder("f1")), clean.items)
        assertEquals(listOf(AppFolder("f1", "Work", listOf("b"))), clean.folders)
        assertEquals(listOf("a", "folder:f1"), HomeLayoutRules.toStored(clean))
        assertTrue(clean.containsApp("a"))
        assertTrue(clean.containsApp("b"))
        assertEquals("f1", clean.containingFolder("b")?.id)
    }

    @Test
    fun `new folder takes top level app slot and appends otherwise`() {
        val base = layout(listOf("a", "b"), emptyList())

        val fromTop = HomeLayoutRules.addAppToNewFolder(base, "b", "f1", "  Work  ")
        assertEquals(
            listOf(HomeSlot.App("a"), HomeSlot.Folder("f1")),
            fromTop.items,
        )
        assertEquals("Work", fromTop.folder("f1")?.name)
        assertEquals(listOf("b"), fromTop.folder("f1")?.apps)

        val fromElsewhere = HomeLayoutRules.addAppToNewFolder(base, "c", "f2", "")
        assertEquals(
            listOf(HomeSlot.App("a"), HomeSlot.App("b"), HomeSlot.Folder("f2")),
            fromElsewhere.items,
        )
        assertEquals(HomeLayoutRules.DEFAULT_FOLDER_NAME, fromElsewhere.folder("f2")?.name)
        assertEquals(listOf("c"), fromElsewhere.folder("f2")?.apps)
        assertFalse(fromElsewhere.containsApp("missing"))
        assertEquals(fromElsewhere, HomeLayoutRules.addAppToNewFolder(fromElsewhere, "c", "f2", "Again"))
    }

    @Test
    fun `new folder from folder replaces source when emptied or sits after it otherwise`() {
        val two = layout(
            listOf("a", "folder:f1", "z"),
            listOf(AppFolder("f1", "One", listOf("b", "c"))),
        )
        val kept = HomeLayoutRules.addAppToNewFolder(two, "c", "f2", "Two")
        assertEquals(
            listOf(
                HomeSlot.App("a"),
                HomeSlot.Folder("f1"),
                HomeSlot.Folder("f2"),
                HomeSlot.App("z"),
            ),
            kept.items,
        )
        assertEquals(listOf("b"), kept.folder("f1")?.apps)
        assertEquals(listOf("c"), kept.folder("f2")?.apps)

        val single = layout(
            listOf("a", "folder:f1", "z"),
            listOf(AppFolder("f1", "One", listOf("b"))),
        )
        val replaced = HomeLayoutRules.addAppToNewFolder(single, "b", "f2", "Two")
        assertEquals(
            listOf(HomeSlot.App("a"), HomeSlot.Folder("f2"), HomeSlot.App("z")),
            replaced.items,
        )
        assertNull(replaced.folder("f1"))
        assertEquals(listOf("b"), replaced.folder("f2")?.apps)
    }

    @Test
    fun `adding to existing folder moves app and prunes emptied source folder`() {
        val base = layout(
            listOf("a", "folder:f1", "folder:f2"),
            listOf(
                AppFolder("f1", "One", listOf("b")),
                AppFolder("f2", "Two", listOf("c")),
            ),
        )

        val movedTop = HomeLayoutRules.addAppToFolder(base, "a", "f2")
        assertEquals(
            listOf(HomeSlot.Folder("f1"), HomeSlot.Folder("f2")),
            movedTop.items,
        )
        assertEquals(listOf("c", "a"), movedTop.folder("f2")?.apps)

        val movedFolder = HomeLayoutRules.addAppToFolder(base, "b", "f2")
        assertEquals(listOf(HomeSlot.App("a"), HomeSlot.Folder("f2")), movedFolder.items)
        assertNull(movedFolder.folder("f1"))
        assertEquals(listOf("c", "b"), movedFolder.folder("f2")?.apps)
        assertEquals(movedFolder, HomeLayoutRules.addAppToFolder(movedFolder, "b", "f2"))
        assertEquals(base, HomeLayoutRules.addAppToFolder(base, "b", "missing"))
    }

    @Test
    fun `moving out returns after folder and dissolves a one app folder in place`() {
        val base = layout(
            listOf("a", "folder:f1", "z"),
            listOf(AppFolder("f1", "Work", listOf("b", "c"))),
        )
        val after = HomeLayoutRules.removeAppFromFolder(base, "b")
        assertEquals(
            listOf(
                HomeSlot.App("a"),
                HomeSlot.Folder("f1"),
                HomeSlot.App("b"),
                HomeSlot.App("z"),
            ),
            after.items,
        )
        assertEquals(listOf("c"), after.folder("f1")?.apps)

        val one = layout(listOf("a", "folder:f1"), listOf(AppFolder("f1", "One", listOf("b"))))
        val dissolved = HomeLayoutRules.removeAppFromFolder(one, "b")
        assertEquals(listOf(HomeSlot.App("a"), HomeSlot.App("b")), dissolved.items)
        assertTrue(dissolved.folders.isEmpty())
    }

    @Test
    fun `removing folder expands apps in place and rename cleans labels`() {
        val base = layout(
            listOf("a", "folder:f1", "z"),
            listOf(AppFolder("f1", "Work", listOf("b", "c"))),
        )
        val removed = HomeLayoutRules.removeFolder(base, "f1")
        assertEquals(
            listOf(HomeSlot.App("a"), HomeSlot.App("b"), HomeSlot.App("c"), HomeSlot.App("z")),
            removed.items,
        )
        assertTrue(removed.folders.isEmpty())
        assertEquals(base, HomeLayoutRules.removeFolder(base, "missing"))

        val renamed = HomeLayoutRules.renameFolder(base, "f1", "  New\tName\nExtra  ")
        assertEquals("New Name Extra", renamed.folder("f1")?.name)
        assertEquals(base, HomeLayoutRules.renameFolder(base, "f1", "   "))
        assertTrue(HomeLayoutRules.renameFolder(base, "missing", "X") == base)
    }

    @Test
    fun `removing app from home handles top level and folder contents`() {
        val base = layout(
            listOf("a", "folder:f1", "z"),
            listOf(AppFolder("f1", "One", listOf("b"))),
        )
        assertEquals(listOf(HomeSlot.Folder("f1"), HomeSlot.App("z")),
            HomeLayoutRules.removeAppFromHome(base, "a").items)
        val folder = HomeLayoutRules.removeAppFromHome(base, "b")
        assertEquals(listOf(HomeSlot.App("a"), HomeSlot.App("z")), folder.items)
        assertTrue(folder.folders.isEmpty())
        assertEquals(base, HomeLayoutRules.removeAppFromHome(base, "missing"))
    }

    @Test
    fun `reorder top level rebuilds order and reorder apps preserves unavailable keys`() {
        val base = layout(
            listOf("a", "folder:f1", "b"),
            listOf(AppFolder("f1", "Work", listOf("x", "y", "z"))),
        )
        val reordered = HomeLayoutRules.reorderTopLevel(
            base,
            listOf("b", "folder:f1", "a"),
        )
        assertEquals(listOf("b", "folder:f1", "a"), HomeLayoutRules.toStored(reordered))

        // Slots omitted by the editor (for example an unavailable app) stay in place.
        val withUnavailable = layout(
            listOf("a", "missing.app/.Main", "folder:f1", "b"),
            listOf(AppFolder("f1", "Work", listOf("x"))),
        )
        val reorderedWithMissing = HomeLayoutRules.reorderTopLevel(
            withUnavailable,
            listOf("b", "folder:f1", "a"),
        )
        assertEquals(
            listOf("b", "missing.app/.Main", "folder:f1", "a"),
            HomeLayoutRules.toStored(reorderedWithMissing),
        )

        val apps = HomeLayoutRules.reorderFolderApps(base, "f1", listOf("z", "missing", "x"))
        assertEquals(listOf("z", "x", "y"), apps.folder("f1")?.apps)
    }

    @Test
    fun `folder codec round trips and tolerates malformed data`() {
        val folders = listOf(
            AppFolder("f1", "Work", listOf("a", "b")),
            AppFolder("f2", "Empty", emptyList()),
        )
        assertEquals(folders, FolderCodec.decode(FolderCodec.encode(folders)))
        assertTrue(FolderCodec.decode(null).isEmpty())
        assertTrue(FolderCodec.decode("not json").isEmpty())
        assertTrue(FolderCodec.decode("{}").isEmpty())
        val partial = JSONArray().put(
            JSONObject().put("id", "f3").put("name", "No apps"),
        )
        assertEquals(emptyList<String>(), FolderCodec.fromJsonArray(partial).single().apps)
    }

    @Test
    fun `backup version 2 round trips folders and version 1 stays flat`() {
        val original = LauncherSettings(
            favorites = listOf("com.a/.Main", "folder:f1", "com.z/.Main"),
            folders = listOf(AppFolder("f1", "Work", listOf("com.b/.Main", "com.c/.Main"))),
            favoritesSeeded = true,
        )
        val encoded = SettingsBackup.encode(original)
        val decoded = SettingsBackup.decode(encoded)
        assertNotNull(decoded)
        assertEquals(original.favorites, decoded!!.launcher.favorites)
        assertEquals(original.folders, decoded.launcher.folders)
        assertTrue(decoded.launcher.favoritesSeeded)

        val legacy = JSONObject()
            .put("version", 1)
            .put("favorites", JSONArray().put("com.a/.Main"))
        val old = SettingsBackup.decode(legacy.toString())
        assertNotNull(old)
        assertEquals(listOf("com.a/.Main"), old!!.launcher.favorites)
        assertTrue(old.launcher.folders.isEmpty())
        assertNull(SettingsBackup.decode("""{"version":3,"favorites":[]}"""))
    }
}
