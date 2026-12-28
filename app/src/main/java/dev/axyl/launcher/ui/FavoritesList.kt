package dev.axyl.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.EmberPalette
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
    onSwipeUpSearch: (() -> Unit)? = null,
) {
    val density = LocalDensity.current
    val thresholdPx = with(density) { metrics.dp(Tuning.SwipeUpSearchThresholdDp).toPx() }
    val fadePx = with(density) { metrics.dp(Tuning.FavoritesScrollFadeDp).toPx() }
    val endGap = metrics.dp(Tuning.FavoritesScrollEndGapDp)
    // Hoisted above the orientation branch so the scroll position survives live rotation.
    val scrollState = rememberScrollState()

    if (!metrics.landscape) {
        // Portrait: favorites scroll under the pinned clock/glance and are clipped at both edges.
        val topDp = metrics.dp(portraitTopDp)
        val viewportHeight = (
            metrics.heightDp - metrics.insets.bottom - topDp.value
            ).coerceAtLeast(0f).dp
        val rowPitch = metrics.dp(metrics.effectiveRowSpacingDp)
        val viewportPx = with(density) { viewportHeight.toPx() }
        val baseContentPx = with(density) { (rowPitch * items.size.toFloat()).toPx() }
        val endGapPx = with(density) { endGap.toPx() }
        val contentPx = FavoritesScrollMath.contentHeightPx(
            rowsPx = baseContentPx,
            viewportPx = viewportPx,
            endGapPx = endGapPx,
        )
        val scrollEndGap = if (contentPx > baseContentPx) endGap else 0.dp
        val swipeModifier = rememberFavoritesSwipeUpModifier(
            enabled = onSwipeUpSearch != null,
            scrollState = scrollState,
            thresholdPx = thresholdPx,
            onSearch = onSwipeUpSearch ?: {},
        )
        val railReservePx = with(density) {
            metrics.dp(metrics.touchSizeDp(Tuning.RailTouchWidthDp)).toPx()
        }
        val barMarginPx = with(density) { metrics.dp(Tuning.FavoritesScrollbarMarginDp).toPx() }
        val barWidthPx = with(density) { metrics.dp(Tuning.FavoritesScrollbarWidthDp).toPx() }

        Box(modifier.fillMaxSize()) {
            Box(
                Modifier
                    .offset(y = topDp)
                    .fillMaxWidth()
                    .height(viewportHeight)
                    .clipToBounds()
                    .then(swipeModifier),
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .favoritesFadeMask(scrollState, fadePx)
                        .verticalScroll(scrollState),
                ) {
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
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    if (scrollEndGap > 0.dp) Spacer(Modifier.height(scrollEndGap))
                }
                FavoritesScrollbar(
                    scrollState = scrollState,
                    contentPx = contentPx,
                    viewportPx = viewportPx,
                    metrics = metrics,
                    density = density,
                    barLeftPx = { widthPx ->
                        if (metrics.mirrored) {
                            railReservePx + barMarginPx
                        } else {
                            widthPx - railReservePx - barMarginPx - barWidthPx
                        }
                    },
                )
            }
        }
        return
    }

    // Landscape: a fixed two-column stack under the compressed clock header, scrolling vertically.
    val geometry = metrics.landscapeGeometry
    val grid = remember(
        items.size,
        geometry,
        metrics.effectiveRowSpacingDp,
        metrics.iconSizeDp,
    ) {
        LandscapeLayout.favoritesGrid(
            count = items.size,
            geometry = geometry,
            rowSpacingDp = metrics.effectiveRowSpacingDp,
            iconSizeDp = metrics.iconSizeDp,
        )
    }
    val topDp = metrics.dp(grid.topDp)
    val viewportHeightDp = (geometry.primaryPane.bottom - grid.topDp).coerceAtLeast(0f)
    val viewportPx = with(density) { metrics.dp(viewportHeightDp).toPx() }
    val contentHeightDp = FavoritesScrollMath.contentHeightPx(
        rowsPx = grid.contentHeightDp,
        viewportPx = viewportHeightDp,
        endGapPx = Tuning.FavoritesScrollEndGapDp,
    )
    val contentPx = with(density) { metrics.dp(contentHeightDp).toPx() }
    val swipeModifier = rememberFavoritesSwipeUpModifier(
        enabled = onSwipeUpSearch != null,
        scrollState = scrollState,
        thresholdPx = thresholdPx,
        onSearch = onSwipeUpSearch ?: {},
    )
    val barMarginPx = with(density) { metrics.dp(Tuning.FavoritesScrollbarMarginDp).toPx() }
    val barWidthPx = with(density) { metrics.dp(Tuning.FavoritesScrollbarWidthDp).toPx() }
    val gridLeadingDp = geometry.primaryPane.left

    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .offset(x = metrics.dp(geometry.primaryPane.left), y = topDp)
                .width(metrics.dp(geometry.primaryPane.width))
                .height(metrics.dp(viewportHeightDp))
                .clipToBounds()
                .then(swipeModifier),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .favoritesFadeMask(scrollState, fadePx)
                    .verticalScroll(scrollState),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(metrics.dp(contentHeightDp)),
                ) {
                    items.forEachIndexed { index, item ->
                        val column = grid.columnFor(index)
                        val row = grid.rowFor(index)
                        val cellLeft = LandscapeLayout.favoritesCellLeftDp(column, grid, geometry) - gridLeadingDp
                        key("slot:${item.token}") {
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
                                modifier = Modifier
                                    .offset(
                                        x = metrics.dp(cellLeft),
                                        y = metrics.dp(row * grid.rowPitchDp),
                                    )
                                    .width(metrics.dp(grid.columnWidthDp)),
                            )
                        }
                    }
                }
            }
            FavoritesScrollbar(
                scrollState = scrollState,
                contentPx = contentPx,
                viewportPx = viewportPx,
                metrics = metrics,
                density = density,
                barLeftPx = { widthPx ->
                    if (geometry.mirrored) {
                        barMarginPx
                    } else {
                        widthPx - barMarginPx - barWidthPx
                    }
                },
            )
        }
    }
}

/** Fades only the top edge of the viewport once the list has scrolled away from the top. */
private fun Modifier.favoritesFadeMask(
    scrollState: ScrollState,
    fadePx: Float,
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (fadePx <= 0f) return@drawWithContent
        val fade = FavoritesScrollMath.fadeFraction(scrollState.value.toFloat(), fadePx)
        if (fade <= 0.001f) return@drawWithContent
        val endY = fadePx.coerceAtMost(size.height)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Black.copy(alpha = 1f - fade), Color.Black),
                startY = 0f,
                endY = endY,
            ),
            blendMode = BlendMode.DstIn,
        )
    }

@Composable
private fun FavoritesScrollbar(
    scrollState: ScrollState,
    contentPx: Float,
    viewportPx: Float,
    metrics: HomeMetrics,
    density: Density,
    barLeftPx: (containerWidthPx: Float) -> Float,
    modifier: Modifier = Modifier,
) {
    val barWidthPx = with(density) { metrics.dp(Tuning.FavoritesScrollbarWidthDp).toPx() }
    val minThumbPx = with(density) { metrics.dp(Tuning.FavoritesScrollbarMinThumbDp).toPx() }
    val alpha by animateFloatAsState(
        targetValue = if (scrollState.isScrollInProgress) 1f else 0f,
        animationSpec = tween(Tuning.FavoritesScrollbarFadeMs),
        label = "favoritesScrollbar",
    )
    if (alpha <= 0.001f) return
    Canvas(modifier.fillMaxSize()) {
        val thumb = FavoritesScrollMath.thumb(
            viewportPx = viewportPx,
            contentPx = contentPx,
            scrollPx = scrollState.value.toFloat(),
            minThumbPx = minThumbPx,
        ) ?: return@Canvas
        drawRoundRect(
            color = EmberPalette.Scrollbar.copy(alpha = alpha),
            topLeft = Offset(barLeftPx(size.width), thumb.topPx),
            size = Size(barWidthPx, thumb.heightPx),
            cornerRadius = CornerRadius(barWidthPx / 2f, barWidthPx / 2f),
        )
    }
}

/**
 * Upward swipe over favorites opens search only when the list is at the top and the scroll
 * container did not consume the drag. Runs on the Main pass after verticalScroll, so an
 * overflowing list keeps scrolling from its top row.
 */
@Composable
private fun rememberFavoritesSwipeUpModifier(
    enabled: Boolean,
    scrollState: ScrollState,
    thresholdPx: Float,
    onSearch: () -> Unit,
): Modifier {
    val search by rememberUpdatedState(onSearch)
    if (!enabled) return Modifier
    return Modifier.pointerInput(scrollState, thresholdPx) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var totalDx = 0f
            var totalDy = 0f
            var triggered = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val delta = change.position - change.previousPosition
                totalDx += delta.x
                totalDy += delta.y
                if (!triggered && HomeGestureMath.shouldOpenSearchFromFavorites(
                        totalDx = totalDx,
                        totalDy = totalDy,
                        thresholdPx = thresholdPx,
                        scrollAtTop = scrollState.value == 0,
                    )
                ) {
                    triggered = true
                    change.consume()
                    search()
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
