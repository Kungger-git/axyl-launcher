package dev.axyl.launcher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.ui.press.PressAnchor
import dev.axyl.launcher.ui.press.PressSheetController

@Composable
fun FavoritesList(
    items: List<HomeItemUi>,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    metrics: HomeMetrics,
    pressController: PressSheetController,
    onLaunch: (AppEntry, PressAnchor) -> Unit,
    onAppLongPress: (AppEntry, PressAnchor) -> Unit,
    onFolderTap: (HomeItemUi.Folder, PressAnchor) -> Unit,
    onFolderLongPress: (HomeItemUi.Folder, PressAnchor) -> Unit,
    modifier: Modifier = Modifier,
    iconsMasked: Boolean = false,
    notificationCounts: Map<String, Int> = emptyMap(),
    accent: Color = Color(Tuning.DefaultAccentArgb),
    portraitTopDp: Float = Tuning.FavoritesTopDp,
) {
    if (!metrics.landscape) {
        Box(modifier.fillMaxSize()) {
            items.forEachIndexed { index, item ->
                key("slot:${item.token}") {
                    HomeItemSlot(
                        item = item,
                        iconVersion = iconVersion,
                        iconFor = iconFor,
                        metrics = metrics,
                        labelFontSizeSp = metrics.labelSizeSp,
                        labelMaxWidthDp = Tuning.FavoriteLabelMaxWidthDp,
                        labelOffsetYDp = Tuning.FavoriteLabelOffsetYDp,
                        pressController = pressController,
                        onLaunch = onLaunch,
                        onAppLongPress = onAppLongPress,
                        onFolderTap = onFolderTap,
                        onFolderLongPress = onFolderLongPress,
                        iconsMasked = iconsMasked,
                        notificationCounts = notificationCounts,
                        accent = accent,
                        modifier = Modifier.offset(
                            y = metrics.dp(
                                portraitTopDp + index * metrics.effectiveRowSpacingDp,
                            ),
                        ),
                    )
                }
            }
        }
        return
    }

    // Landscape: a grid inside the primary pane; two columns of four when rows don't fit.
    val geometry = metrics.landscapeGeometry
    val grid = remember(items.size, geometry, metrics.rowSpacingDp, metrics.iconSizeDp, metrics.scale) {
        LandscapeLayout.favoritesGrid(
            count = items.size,
            geometry = geometry,
            rowSpacingDp = metrics.effectiveRowSpacingDp,
            iconSizeDp = metrics.iconSizeDp,
        )
    }
    Box(modifier.fillMaxSize()) {
        items.forEachIndexed { index, item ->
            key("slot:${item.token}") {
                val column = grid.columnFor(index)
                val row = grid.rowFor(index)
                val cellLeft = LandscapeLayout.favoritesCellLeftDp(column, grid, geometry)
                val cellTop = LandscapeLayout.favoritesCellTopDp(row, grid)
                Box(
                    modifier = Modifier
                        .offset(x = metrics.dp(cellLeft), y = metrics.dp(cellTop))
                        .width(metrics.dp(grid.columnWidthDp)),
                ) {
                    HomeItemSlot(
                        item = item,
                        iconVersion = iconVersion,
                        iconFor = iconFor,
                        metrics = metrics,
                        labelFontSizeSp = metrics.labelSizeSp,
                        labelMaxWidthDp = grid.labelMaxWidthDp,
                        labelOffsetYDp = Tuning.FavoriteLabelOffsetYDp,
                        pressController = pressController,
                        onLaunch = onLaunch,
                        onAppLongPress = onAppLongPress,
                        onFolderTap = onFolderTap,
                        onFolderLongPress = onFolderLongPress,
                        iconsMasked = iconsMasked,
                        notificationCounts = notificationCounts,
                        accent = accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeItemSlot(
    item: HomeItemUi,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    metrics: HomeMetrics,
    labelFontSizeSp: Float,
    labelMaxWidthDp: Float,
    labelOffsetYDp: Float,
    pressController: PressSheetController,
    onLaunch: (AppEntry, PressAnchor) -> Unit,
    onAppLongPress: (AppEntry, PressAnchor) -> Unit,
    onFolderTap: (HomeItemUi.Folder, PressAnchor) -> Unit,
    onFolderLongPress: (HomeItemUi.Folder, PressAnchor) -> Unit,
    iconsMasked: Boolean,
    notificationCounts: Map<String, Int>,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    when (item) {
        is HomeItemUi.App -> {
            val entry = item.entry
            val icon = remember(entry.key, iconVersion) { iconFor(entry.key) }
            AppRow(
                entry = entry,
                icon = icon,
                metrics = metrics,
                labelFontSizeSp = labelFontSizeSp,
                labelMaxWidthDp = labelMaxWidthDp,
                labelOffsetYDp = labelOffsetYDp,
                pressController = pressController,
                onTap = onLaunch,
                onLongPress = onAppLongPress,
                iconsMasked = iconsMasked,
                notificationCount = notificationCounts[entry.packageName]?.takeIf { it > 0 },
                accent = accent,
                modifier = modifier,
            )
        }
        is HomeItemUi.Folder -> {
            FolderRow(
                folder = item,
                iconVersion = iconVersion,
                iconFor = iconFor,
                metrics = metrics,
                labelFontSizeSp = labelFontSizeSp,
                labelMaxWidthDp = labelMaxWidthDp,
                labelOffsetYDp = labelOffsetYDp,
                pressController = pressController,
                onTap = onFolderTap,
                onLongPress = onFolderLongPress,
                iconsMasked = iconsMasked,
                notificationCount = HomeItemResolver
                    .aggregateNotifications(item, notificationCounts)
                    .takeIf { it > 0 },
                accent = accent,
                modifier = modifier,
            )
        }
    }
}
