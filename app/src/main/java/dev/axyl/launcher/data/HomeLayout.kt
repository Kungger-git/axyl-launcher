package dev.axyl.launcher.data

import dev.axyl.launcher.Tuning

/** A named group of apps shown as one Home slot. Folders are never empty. */
data class AppFolder(
    val id: String,
    val name: String,
    val apps: List<String>,
)

/** One ordered top-level Home slot: a standalone app or a folder reference. */
sealed interface HomeSlot {
    data class App(val key: String) : HomeSlot
    data class Folder(val id: String) : HomeSlot
}

/**
 * Canonical Home organization. [items] owns top-level order and [folders] owns names/contents.
 * An app appears at most once across the whole layout.
 */
data class HomeLayout(
    val items: List<HomeSlot> = emptyList(),
    val folders: List<AppFolder> = emptyList(),
) {
    fun folder(id: String): AppFolder? = folders.firstOrNull { it.id == id }

    fun containsApp(key: String): Boolean =
        items.any { it is HomeSlot.App && it.key == key } || folders.any { key in it.apps }

    fun containingFolder(key: String): AppFolder? = folders.firstOrNull { key in it.apps }
}

/**
 * Pure Home organization rules shared by editing, hiding, backup and the UI tests. Every
 * mutation returns a layout that still obeys: unique folder ids, no empty/unreferenced folders,
 * at most one Home location per app, and folder names cleaned with the app-label limit.
 */
object HomeLayoutRules {
    const val FOLDER_PREFIX = "folder:"
    const val DEFAULT_FOLDER_NAME = "Folder"

    fun token(slot: HomeSlot): String = when (slot) {
        is HomeSlot.App -> slot.key
        is HomeSlot.Folder -> FOLDER_PREFIX + slot.id
    }

    fun cleanFolderName(raw: String): String =
        SettingsCodec.cleanLabel(raw)
            .take(Tuning.ContextMenuRenameMaxLength)
            .trim()
            .ifEmpty { DEFAULT_FOLDER_NAME }

    /** Decodes stored tokens without dropping unavailable package keys. */
    fun fromStored(slots: List<String>, folders: List<AppFolder>): HomeLayout {
        val folderIds = folders.mapTo(mutableSetOf()) { it.id }
        val items = buildList {
            for (raw in slots) {
                val token = raw.trim()
                if (token.isEmpty()) continue
                if (token.startsWith(FOLDER_PREFIX)) {
                    val id = token.removePrefix(FOLDER_PREFIX)
                    if (id in folderIds) add(HomeSlot.Folder(id))
                } else {
                    add(HomeSlot.App(token))
                }
            }
        }
        return HomeLayout(items, folders)
    }

    fun toStored(layout: HomeLayout): List<String> = layout.items.map(::token)

    /**
     * Deterministic cleanup for persisted, imported or legacy state. Hidden apps disappear from
     * both levels. Top-level occurrences win if corrupt data places an app twice.
     */
    fun sanitize(
        layout: HomeLayout,
        hiddenApps: Set<String>,
    ): HomeLayout {
        val seenFolderIds = mutableSetOf<String>()
        val cleanedFolders = LinkedHashMap<String, AppFolder>()
        for (folder in layout.folders) {
            val id = folder.id.trim()
            if (id.isEmpty() || !seenFolderIds.add(id)) continue
            val apps = folder.apps
                .map { it.trim() }
                .filter { it.isNotEmpty() && it !in hiddenApps }
                .distinct()
            if (apps.isEmpty()) continue
            cleanedFolders[id] = AppFolder(id, cleanFolderName(folder.name), apps)
        }

        val placedApps = mutableSetOf<String>()
        val placedFolders = mutableSetOf<String>()
        val remainingFolderApps = cleanedFolders.mapValues { it.value.apps.toMutableList() }
        val items = mutableListOf<HomeSlot>()

        for (slot in layout.items) {
            when (slot) {
                is HomeSlot.App -> {
                    val key = slot.key.trim()
                    if (key.isEmpty() || key in hiddenApps || !placedApps.add(key)) continue
                    items += HomeSlot.App(key)
                }
                is HomeSlot.Folder -> {
                    val id = slot.id
                    val folder = cleanedFolders[id] ?: continue
                    if (!placedFolders.add(id)) continue
                    val remaining = remainingFolderApps.getValue(id)
                    remaining.removeAll { it in placedApps }
                    if (remaining.isEmpty()) {
                        placedFolders.remove(id)
                        continue
                    }
                    remaining.forEach { placedApps += it }
                    items += HomeSlot.Folder(id)
                }
            }
        }

        val kept = LinkedHashSet<String>()
        for (slot in items) {
            if (slot is HomeSlot.Folder) kept += slot.id
        }
        val folders = layout.folders
            .mapNotNull { cleanedFolders[it.id] }
            .filter { it.id in kept }
            .map { folder ->
                val remaining = remainingFolderApps.getValue(folder.id)
                folder.copy(apps = remaining.toList())
            }
        return HomeLayout(items, folders)
    }

    /** Creates a folder containing [appKey]. The folder takes the app's old slot when possible. */
    fun addAppToNewFolder(
        layout: HomeLayout,
        appKey: String,
        folderId: String,
        name: String,
    ): HomeLayout {
        val key = appKey.trim()
        val id = folderId.trim()
        if (key.isEmpty() || id.isEmpty()) return layout
        if (layout.folder(id) != null || layout.folders.any { it.id == id }) return layout
        val newFolder = AppFolder(id, cleanFolderName(name), listOf(key))
        val items = layout.items.toMutableList()
        val folders = layout.folders.toMutableList()

        val topIndex = items.indexOfFirst { it is HomeSlot.App && it.key == key }
        val source = layout.containingFolder(key)
        if (topIndex >= 0) {
            items[topIndex] = HomeSlot.Folder(id)
        } else if (source != null) {
            val sourceSlotIndex = items.indexOfFirst { it is HomeSlot.Folder && it.id == source.id }
            val remaining = source.apps.filterNot { it == key }
            var insertAt: Int
            if (remaining.isEmpty()) {
                val folderIndex = folders.indexOfFirst { it.id == source.id }
                if (folderIndex >= 0) folders.removeAt(folderIndex)
                if (sourceSlotIndex >= 0) {
                    items.removeAt(sourceSlotIndex)
                    insertAt = sourceSlotIndex
                } else {
                    insertAt = items.size
                }
            } else {
                val folderIndex = folders.indexOfFirst { it.id == source.id }
                if (folderIndex >= 0) folders[folderIndex] = source.copy(apps = remaining)
                insertAt = (sourceSlotIndex + 1).coerceIn(0, items.size)
            }
            items.add(insertAt.coerceIn(0, items.size), HomeSlot.Folder(id))
        } else {
            items.add(HomeSlot.Folder(id))
        }
        folders.add(newFolder)
        return HomeLayout(items, folders)
    }

    /** Moves [appKey] into an existing folder, removing its old Home location. */
    fun addAppToFolder(layout: HomeLayout, appKey: String, folderId: String): HomeLayout {
        val target = layout.folder(folderId) ?: return layout
        if (appKey in target.apps) return layout
        val items = layout.items.toMutableList()
        val folders = layout.folders.toMutableList()

        val topIndex = items.indexOfFirst { it is HomeSlot.App && it.key == appKey }
        if (topIndex >= 0) items.removeAt(topIndex)
        val source = layout.containingFolder(appKey)
        if (source != null && source.id != folderId) {
            val remaining = source.apps.filterNot { it == appKey }
            val sourceSlotIndex = items.indexOfFirst { it is HomeSlot.Folder && it.id == source.id }
            if (remaining.isEmpty()) {
                if (sourceSlotIndex >= 0) items.removeAt(sourceSlotIndex)
                folders.removeAll { it.id == source.id }
            } else {
                val idx = folders.indexOfFirst { it.id == source.id }
                if (idx >= 0) folders[idx] = source.copy(apps = remaining)
            }
        }
        val targetIndex = folders.indexOfFirst { it.id == folderId }
        if (targetIndex < 0) return layout
        folders[targetIndex] = folders[targetIndex].copy(apps = folders[targetIndex].apps + appKey)
        return HomeLayout(items, folders)
    }

    /** Moves an app out of its folder. It lands immediately after the folder, or replaces it. */
    fun removeAppFromFolder(layout: HomeLayout, appKey: String): HomeLayout {
        val source = layout.containingFolder(appKey) ?: return layout
        val items = layout.items.toMutableList()
        val folders = layout.folders.toMutableList()
        val remaining = source.apps.filterNot { it == appKey }
        val slotIndex = items.indexOfFirst { it is HomeSlot.Folder && it.id == source.id }
        if (remaining.isEmpty()) {
            if (slotIndex >= 0) items[slotIndex] = HomeSlot.App(appKey)
            folders.removeAll { it.id == source.id }
        } else {
            val idx = folders.indexOfFirst { it.id == source.id }
            if (idx >= 0) folders[idx] = source.copy(apps = remaining)
            val insertAt = if (slotIndex >= 0) slotIndex + 1 else items.size
            items.add(insertAt.coerceIn(0, items.size), HomeSlot.App(appKey))
        }
        return HomeLayout(items, folders)
    }

    /** Dissolves a folder, returning its apps to Home in folder order at the folder's slot. */
    fun removeFolder(layout: HomeLayout, folderId: String): HomeLayout {
        val folder = layout.folder(folderId) ?: return layout
        val items = buildList {
            for (slot in layout.items) {
                if (slot is HomeSlot.Folder && slot.id == folderId) {
                    folder.apps.forEach { add(HomeSlot.App(it)) }
                } else {
                    add(slot)
                }
            }
        }
        return HomeLayout(items, layout.folders.filterNot { it.id == folderId })
    }

    fun renameFolder(layout: HomeLayout, folderId: String, name: String): HomeLayout {
        val cleaned = SettingsCodec.cleanLabel(name).take(Tuning.ContextMenuRenameMaxLength).trim()
        if (cleaned.isEmpty()) return layout
        val idx = layout.folders.indexOfFirst { it.id == folderId }
        if (idx < 0) return layout
        val folders = layout.folders.toMutableList()
        folders[idx] = folders[idx].copy(name = cleaned)
        return layout.copy(folders = folders)
    }

    fun addAppToHome(layout: HomeLayout, appKey: String): HomeLayout {
        if (appKey.isBlank() || layout.containsApp(appKey)) return layout
        return layout.copy(items = layout.items + HomeSlot.App(appKey))
    }

    fun removeAppFromHome(layout: HomeLayout, appKey: String): HomeLayout {
        val source = layout.containingFolder(appKey)
        if (source != null) return removeAppFromFolder(layout, appKey).let { moved ->
            // removeAppFromFolder re-adds at top level, so drop that fresh top-level slot.
            val items = moved.items.toMutableList()
            val idx = items.indexOfLast { it is HomeSlot.App && it.key == appKey }
            if (idx >= 0) items.removeAt(idx)
            moved.copy(items = items)
        }
        val items = layout.items.filterNot { it is HomeSlot.App && it.key == appKey }
        return layout.copy(items = items)
    }

    /**
     * Rebuilds top-level order from tokens. Tokens that are currently not represented in the
     * editor (for example apps on an uninstalled work profile) keep their original position so
     * reinstalling restores placement. Unreferenced folders are pruned by sanitize.
     */
    fun reorderTopLevel(layout: HomeLayout, orderedTokens: List<String>): HomeLayout {
        val originalTokens = layout.items.map(::token)
        val known = originalTokens.toSet()
        val requested = orderedTokens
            .map { it.trim() }
            .filter { it in known }
            .distinct()
        val requestedSet = requested.toSet()
        val result = ArrayList<String>(originalTokens.size)
        var next = 0
        for (original in originalTokens) {
            if (original in requestedSet) {
                result += requested[next++]
            } else {
                result += original
            }
        }
        while (next < requested.size) result += requested[next++]
        return sanitize(HomeLayoutRules.fromStored(result, layout.folders), emptySet())
    }

    /** Reorders visible folder apps without dropping unavailable keys from their folder. */
    fun reorderFolderApps(layout: HomeLayout, folderId: String, orderedKeys: List<String>): HomeLayout {
        val idx = layout.folders.indexOfFirst { it.id == folderId }
        if (idx < 0) return layout
        val current = layout.folders[idx].apps
        val currentSet = current.toSet()
        val ordered = orderedKeys.map { it.trim() }.filter { it in currentSet }.distinct()
        val kept = ordered + current.filterNot { it in ordered }
        val folders = layout.folders.toMutableList()
        folders[idx] = folders[idx].copy(apps = kept)
        return layout.copy(folders = folders)
    }
}
