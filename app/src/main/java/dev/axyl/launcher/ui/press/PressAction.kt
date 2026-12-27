package dev.axyl.launcher.ui.press

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

/** Icon drawn inside the periwinkle action circle and in the header. */
enum class PressGlyph {
    Star,
    Folder,
    Trash,
    More,
    Gear,
    Pencil,
    Info,
    EyeOff,
    ChevronDown,
    Link,
}

/** One row in the press-and-hold action sheet. */
@Immutable
data class PressAction(
    val id: String,
    val label: String,
    val glyph: PressGlyph,
    val expandable: Boolean = false,
)

/** Stable ids shared by the launcher wiring, the demo screen and the sheet controller. */
object PressActionIds {
    const val EditFavorites = "press.edit_favorites"
    const val AddToFolder = "press.add_to_folder"
    const val MoveToFolder = "press.move_to_folder"
    const val MoveOutOfFolder = "press.move_out_of_folder"
    const val EditFolder = "press.edit_folder"
    const val RemoveFolder = "press.remove_folder"
    const val Uninstall = "press.uninstall"
    const val More = "press.more"
    const val HomeSettings = "press.home_settings"
    const val Rename = "press.rename"
    const val AppInfo = "press.app_info"
    const val Hide = "press.hide"
}

/**
 * Content for one opening of the press-and-hold sheet. The primary group ends with the
 * expandable "More" action; [moreActions] appear inline under More when expanded;
 * [secondaryActions] render as a separate group (Home Screen Settings).
 */
class PressSheetSession(
    val title: String,
    val icon: ImageBitmap?,
    val initial: String,
    val primaryActions: List<PressAction>,
    val moreActions: List<PressAction> = emptyList(),
    val secondaryActions: List<PressAction> = emptyList(),
    val onAction: (String) -> Unit,
    val onRename: () -> Unit = {},
    val onInfo: () -> Unit = {},
    val showInfo: Boolean = true,
) {
    companion object {
        fun initialOf(title: String): String =
            title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
    }
}
