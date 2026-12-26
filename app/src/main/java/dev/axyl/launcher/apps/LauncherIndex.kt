package dev.axyl.launcher.apps

import java.util.Locale

/**
 * Applies user renames and hidden apps to the repository's raw index. Renaming re-buckets the
 * app under its new initial and re-sorts, so the A-Z rail stays consistent with visible labels.
 */
object LauncherIndex {
    fun visibleIndex(
        raw: AppIndex,
        renameOverrides: Map<String, String>,
        hiddenApps: Set<String>,
    ): AppIndex {
        val entries = raw.all.asSequence()
            .filter { it.key !in hiddenApps }
            .map { renamed(it, renameOverrides) }
            .sortedWith(
                compareBy<AppEntry> { it.sortKey }
                    .thenBy { it.packageName }
                    .thenBy { it.className }
                    .thenBy { it.userSerial },
            )
            .toList()
        return AppIndex.build(entries)
    }

    fun hiddenEntries(
        raw: AppIndex,
        renameOverrides: Map<String, String>,
        hiddenApps: Set<String>,
    ): List<AppEntry> = raw.all.asSequence()
        .filter { it.key in hiddenApps }
        .map { renamed(it, renameOverrides) }
        .sortedBy { it.label.lowercase(Locale.ROOT) }
        .toList()

    fun renamed(entry: AppEntry, renameOverrides: Map<String, String>): AppEntry {
        val label = renameOverrides[entry.key]?.takeIf { it.isNotBlank() } ?: return entry
        if (label == entry.label) return entry
        return entry.copy(
            label = label,
            initial = AppIndexer.initialOf(label),
            sortKey = AppIndexer.sortKey(label),
        )
    }
}
