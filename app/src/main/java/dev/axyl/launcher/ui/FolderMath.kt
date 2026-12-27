package dev.axyl.launcher.ui

import dev.axyl.launcher.Tuning
import kotlin.math.min

/** One preview cell inside a folder tray, expressed as fractions of the tray's side. */
data class FolderPreviewCell(
    val left: Float,
    val top: Float,
    val size: Float,
    val appIndex: Int?,
    val overflowCount: Int = 0,
)

/** Pure folder preview/grid math shared by Home, the folder sheet and editors. */
object FolderMath {
    fun previewCells(count: Int): List<FolderPreviewCell> {
        if (count <= 0) return emptyList()
        if (count == 1) {
            return listOf(
                FolderPreviewCell(
                    Tuning.FolderSingleLeft,
                    Tuning.FolderSingleTop,
                    Tuning.FolderSingleSize,
                    appIndex = 0,
                ),
            )
        }
        if (count == 2) {
            return listOf(
                FolderPreviewCell(Tuning.FolderPairLeft, Tuning.FolderPairTop, Tuning.FolderPairSize, 0),
                FolderPreviewCell(Tuning.FolderPairSecondLeft, Tuning.FolderPairTop, Tuning.FolderPairSize, 1),
            )
        }
        if (count == 3) {
            return listOf(
                FolderPreviewCell(
                    Tuning.FolderTrioTopLeft,
                    Tuning.FolderTrioTop,
                    Tuning.FolderTrioTopSize,
                    0,
                ),
                FolderPreviewCell(
                    Tuning.FolderTrioBottomLeft,
                    Tuning.FolderTrioBottom,
                    Tuning.FolderTrioBottomSize,
                    1,
                ),
                FolderPreviewCell(
                    Tuning.FolderTrioBottomSecondLeft,
                    Tuning.FolderTrioBottom,
                    Tuning.FolderTrioBottomSize,
                    2,
                ),
            )
        }
        val slots = listOf(
            Tuning.FolderQuadLeft to Tuning.FolderQuadTop,
            Tuning.FolderQuadSecondLeft to Tuning.FolderQuadTop,
            Tuning.FolderQuadLeft to Tuning.FolderQuadSecondTop,
            Tuning.FolderQuadSecondLeft to Tuning.FolderQuadSecondTop,
        )
        return slots.mapIndexed { index, (left, top) ->
            if (count > Tuning.FolderPreviewMaxIcons && index == 3) {
                FolderPreviewCell(
                    left = left,
                    top = top,
                    size = Tuning.FolderQuadSize,
                    appIndex = null,
                    overflowCount = count - Tuning.FolderPreviewOverflowAfter,
                )
            } else {
                FolderPreviewCell(left, top, Tuning.FolderQuadSize, appIndex = index)
            }
        }
    }

    /** Portrait uses three columns, landscape four, stepping down for large system fonts. */
    fun gridColumns(landscape: Boolean, fontScale: Float): Int {
        if (fontScale > Tuning.FolderPanelNarrowFontScale) return Tuning.FolderPanelNarrowColumns
        if (!landscape) {
            return if (fontScale > Tuning.FolderPanelLargeFontScale) {
                Tuning.FolderPanelNarrowColumns
            } else {
                Tuning.FolderPanelColumns
            }
        }
        if (fontScale > Tuning.FolderPanelLargeFontScale) return Tuning.FolderPanelColumns
        return if (fontScale > Tuning.FolderPanelWideFontScaleForFour) {
            Tuning.FolderPanelColumns
        } else {
            Tuning.FolderPanelWideColumns
        }
    }

    fun panelWidthDp(availableWidthDp: Float, landscape: Boolean): Float {
        val max = if (landscape) {
            Tuning.FolderPanelLandscapeMaxWidthDp
        } else {
            Tuning.FolderPanelMaxWidthDp
        }
        val available = (availableWidthDp - Tuning.FolderPanelSideMarginDp * 2f).coerceAtLeast(0f)
        return min(max, available)
    }
}
