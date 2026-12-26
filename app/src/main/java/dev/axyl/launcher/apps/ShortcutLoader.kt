package dev.axyl.launcher.apps

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dev.axyl.launcher.Tuning

/** One launcher shortcut shown in the app context menu. */
data class AppShortcut(
    val id: String,
    val label: String,
    val icon: ImageBitmap?,
)

/**
 * Loads dynamic + pinned LauncherApps shortcuts for one app/profile and renders their icons.
 * Call from a background dispatcher: all LauncherApps and bitmap work happens here.
 */
object ShortcutLoader {
    fun load(context: Context, entry: AppEntry): List<AppShortcut> {
        return try {
            val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return emptyList()
            val user = ProfileHandles.resolve(context, launcherApps, entry.userSerial) ?: return emptyList()
            val query = LauncherApps.ShortcutQuery().apply {
                setPackage(entry.packageName)
                setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
                )
            }
            val shortcuts = launcherApps.getShortcuts(query, user).orEmpty()
            val density = context.resources.displayMetrics.densityDpi
            shortcuts.asSequence()
                .map { info -> toShortcut(launcherApps, info, density) }
                .distinctBy { it.id }
                .take(Tuning.ContextMenuShortcutMax)
                .toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun toShortcut(launcherApps: LauncherApps, info: ShortcutInfo, density: Int): AppShortcut {
        val label = ShortcutLabels.label(info.shortLabel?.toString(), info.longLabel?.toString())
        val icon = try {
            launcherApps.getShortcutIconDrawable(info, density)?.let { render(it) }
        } catch (_: Exception) {
            null
        }
        return AppShortcut(id = info.id, label = label, icon = icon)
    }

    private fun render(drawable: Drawable): ImageBitmap? = try {
        val size = Tuning.ShortcutIconRenderPx
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        bitmap.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}
