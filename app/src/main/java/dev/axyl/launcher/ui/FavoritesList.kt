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
    favorites: List<AppEntry>,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    metrics: HomeMetrics,
    pressController: PressSheetController,
    onLaunch: (AppEntry, PressAnchor) -> Unit,
    onLongPress: (AppEntry, PressAnchor) -> Unit,
    modifier: Modifier = Modifier,
    iconsMasked: Boolean = false,
    notificationCounts: Map<String, Int> = emptyMap(),
    accent: Color = Color(Tuning.DefaultAccentArgb),
    portraitTopDp: Float = Tuning.FavoritesTopDp,
) {
    // Re-read the cache whenever the repository reports another background icon load.
    val rows = remember(favorites, iconVersion) { favorites.map { it to iconFor(it.key) } }
    if (!metrics.landscape) {
        Box(modifier.fillMaxSize()) {
            rows.forEachIndexed { index, (entry, icon) ->
                key(entry.key) {
                    AppRow(
                        entry = entry,
                        icon = icon,
                        metrics = metrics,
                        labelFontSizeSp = metrics.labelSizeSp,
                        labelMaxWidthDp = Tuning.FavoriteLabelMaxWidthDp,
                        labelOffsetYDp = Tuning.FavoriteLabelOffsetYDp,
                        pressController = pressController,
                        onTap = onLaunch,
                        onLongPress = onLongPress,
                        iconsMasked = iconsMasked,
                        notificationCount = notificationCounts[entry.packageName]?.takeIf { it > 0 },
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
    val grid = remember(favorites.size, geometry, metrics.rowSpacingDp, metrics.iconSizeDp, metrics.scale) {
        LandscapeLayout.favoritesGrid(
            count = favorites.size,
            geometry = geometry,
            rowSpacingDp = metrics.effectiveRowSpacingDp,
            iconSizeDp = metrics.iconSizeDp,
        )
    }
    Box(modifier.fillMaxSize()) {
        rows.forEachIndexed { index, (entry, icon) ->
            key(entry.key) {
                val column = grid.columnFor(index)
                val row = grid.rowFor(index)
                val cellLeft = LandscapeLayout.favoritesCellLeftDp(column, grid, geometry)
                val cellTop = LandscapeLayout.favoritesCellTopDp(row, grid)
                Box(
                    modifier = Modifier
                        .offset(x = metrics.dp(cellLeft), y = metrics.dp(cellTop))
                        .width(metrics.dp(grid.columnWidthDp)),
                ) {
                    AppRow(
                        entry = entry,
                        icon = icon,
                        metrics = metrics,
                        labelFontSizeSp = metrics.labelSizeSp,
                        labelMaxWidthDp = grid.labelMaxWidthDp,
                        labelOffsetYDp = Tuning.FavoriteLabelOffsetYDp,
                        pressController = pressController,
                        onTap = onLaunch,
                        onLongPress = onLongPress,
                        iconsMasked = iconsMasked,
                        notificationCount = notificationCounts[entry.packageName]?.takeIf { it > 0 },
                        accent = accent,
                    )
                }
            }
        }
    }
}
