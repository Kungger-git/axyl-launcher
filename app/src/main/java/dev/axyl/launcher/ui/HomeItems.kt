package dev.axyl.launcher.ui

import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.data.HomeLayoutRules
import dev.axyl.launcher.data.HomeSlot
import dev.axyl.launcher.data.LauncherSettings
import dev.axyl.launcher.notifications.NotificationRules

/** Resolved Home content: stored keys become launchable entries before reaching Compose. */
sealed interface HomeItemUi {
    val token: String

    data class App(val entry: AppEntry) : HomeItemUi {
        override val token: String get() = entry.key
    }

    data class Folder(
        val id: String,
        val name: String,
        val apps: List<AppEntry>,
    ) : HomeItemUi {
        override val token: String get() = HomeLayoutRules.FOLDER_PREFIX + id
    }
}

object HomeItemResolver {
    fun resolve(settings: LauncherSettings, byKey: Map<String, AppEntry>): List<HomeItemUi> {
        val layout = HomeLayoutRules.sanitize(
            HomeLayoutRules.fromStored(settings.favorites, settings.folders),
            settings.hiddenApps,
        )
        return buildList {
            for (slot in layout.items) {
                when (slot) {
                    is HomeSlot.App -> byKey[slot.key]?.let { add(HomeItemUi.App(it)) }
                    is HomeSlot.Folder -> {
                        val folder = layout.folder(slot.id) ?: continue
                        val apps = folder.apps.mapNotNull { byKey[it] }
                        if (apps.isNotEmpty()) {
                            add(HomeItemUi.Folder(folder.id, folder.name, apps))
                        }
                    }
                }
            }
        }
    }

    /** One aggregate count per package so a secondary-profile twin cannot double count. */
    fun aggregateNotifications(
        folder: HomeItemUi.Folder,
        counts: Map<String, Int>,
    ): Int = folder.apps
        .map { it.packageName }
        .distinct()
        .sumOf { counts[it]?.coerceAtLeast(0) ?: 0 }

    fun badgeText(count: Int): String? =
        count.takeIf { it > 0 }?.let { NotificationRules.formatCount(it) }
}
