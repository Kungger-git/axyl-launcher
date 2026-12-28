package dev.axyl.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.R
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.notifications.NotificationRules
import dev.axyl.launcher.ui.press.PressAnchor
import dev.axyl.launcher.ui.press.PressSheetController
import dev.axyl.launcher.ui.press.pressAndHold
import dev.axyl.launcher.ui.press.rememberPressRowState

/**
 * The folder tray shown at the same footprint as an app icon. It previews one to four apps,
 * replacing the fourth slot with +N when more apps are hidden inside.
 */
@Composable
fun FolderTile(
    apps: List<AppEntry>,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    size: Dp,
    metrics: HomeMetrics,
    accent: Color,
    iconsMasked: Boolean,
    modifier: Modifier = Modifier,
) {
    val cells = remember(apps.size) { FolderMath.previewCells(apps.size) }
    val icons = remember(apps.map { it.key }, iconVersion) { apps.map { iconFor(it.key) } }
    val shape = RoundedCornerShape(size * Tuning.FolderTileCornerFraction)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(accent.copy(alpha = Tuning.FolderTileFillAlpha))
            .border(
                width = metrics.dp(Tuning.FolderTileBorderWidthDp),
                color = accent.copy(alpha = Tuning.FolderTileBorderAlpha),
                shape = shape,
            ),
    ) {
        cells.forEach { cell ->
            val cellSize = size * cell.size
            Box(
                modifier = Modifier
                    .offset(x = size * cell.left, y = size * cell.top)
                    .size(cellSize),
                contentAlignment = Alignment.Center,
            ) {
                if (cell.appIndex != null) {
                    AppIcon(
                        bitmap = icons.getOrNull(cell.appIndex),
                        size = cellSize,
                        masked = iconsMasked,
                    )
                } else if (cell.overflowCount > 0) {
                    Text(
                        text = "+${cell.overflowCount}",
                        style = customTextStyle(
                            metrics = metrics,
                            fontSizeSp = Tuning.FolderOverflowFontSizeSp,
                            weight = FontWeight.Bold,
                            color = Tuning.TextPrimary,
                            lineHeightSp = Tuning.FolderOverflowFontSizeSp * 1.2f,
                        ).copy(textAlign = TextAlign.Center),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/** Home slot for a folder: same geometry, label and press behavior as [AppRow]. */
@Composable
fun FolderRow(
    folder: HomeItemUi.Folder,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    metrics: HomeMetrics,
    labelFontSizeSp: Float,
    labelMaxWidthDp: Float,
    labelOffsetYDp: Float,
    pressController: PressSheetController,
    onTap: (HomeItemUi.Folder, PressAnchor) -> Unit,
    onLongPress: (HomeItemUi.Folder, PressAnchor) -> Unit,
    modifier: Modifier = Modifier,
    iconsMasked: Boolean = false,
    notificationCount: Int? = null,
    accent: Color = Color(Tuning.DefaultAccentArgb),
) {
    val shadow = rememberAxylShadow()
    val labelStyle = remember(metrics, shadow, labelFontSizeSp, metrics.mirrored) {
        axylTextStyle(
            metrics = metrics,
            fontSizeSp = labelFontSizeSp,
            weight = FontWeight.Medium,
            shadow = shadow,
        ).copy(textAlign = if (metrics.mirrored) TextAlign.End else TextAlign.Start)
    }
    val pressState = rememberPressRowState()
    val iconSize = metrics.dp(metrics.iconSizeDp)
    val rowPitchDp = metrics.effectiveRowSpacingDp
    val rowLeadingDp = if (metrics.landscape) Tuning.LandscapeListRowLeftDp else Tuning.FavoritesLeftDp
    val count = notificationCount?.takeIf { it > 0 }
    val notificationText = count?.let { NotificationRules.formatCount(it) }
    val appCount = folder.apps.size
    val onClickLabel = if (notificationText != null) {
        axylPlural(R.plurals.open_folder_description_unread, appCount, folder.name, appCount, notificationText)
    } else {
        axylPlural(R.plurals.open_folder_description, appCount, folder.name, appCount)
    }
    val label: @Composable () -> Unit = {
        Text(
            text = folder.name,
            style = labelStyle,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .widthIn(max = metrics.dp(labelMaxWidthDp))
                .offset(y = metrics.dp(labelOffsetYDp)),
        )
    }
    val iconSlot: @Composable () -> Unit = {
        FolderTile(
            apps = folder.apps,
            iconVersion = iconVersion,
            iconFor = iconFor,
            size = iconSize,
            metrics = metrics,
            accent = accent,
            iconsMasked = iconsMasked,
            modifier = Modifier.graphicsLayer {
                val s = pressState.iconScale
                scaleX = s
                scaleY = s
            },
        )
    }
    val badge: @Composable () -> Unit = {
        if (notificationText != null) {
            Spacer(Modifier.width(metrics.dp(Tuning.NotificationBadgeGapDp)))
            NotificationCountBadge(
                text = notificationText,
                count = count ?: 0,
                metrics = metrics,
                accent = accent,
            )
        }
    }
    val nudgeDirection = if (metrics.mirrored) -1f else 1f
    val pressModifier = Modifier.pressAndHold(
        key = "folder:${folder.id}",
        controller = pressController,
        onTap = { anchor -> onTap(folder, anchor) },
        onLongPress = { anchor -> onLongPress(folder, anchor) },
        state = pressState,
        nudgeDirection = nudgeDirection,
        onClickLabel = onClickLabel,
        onLongClickLabel = axylString(R.string.folder_options, folder.name),
        accent = accent,
        pillFillsBounds = true,
        applyTransform = false,
    )
    PressRowSurface(
        rowHeight = metrics.dp(rowPitchDp),
        mirrored = metrics.mirrored,
        pressState = pressState,
        nudgeDirection = nudgeDirection,
        pressModifier = pressModifier,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(if (metrics.mirrored) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(
                    start = if (metrics.mirrored) 0.dp else metrics.dp(rowLeadingDp),
                    end = if (metrics.mirrored) metrics.dp(rowLeadingDp) else 0.dp,
                )
                .height(metrics.dp(rowPitchDp)),
        ) {
            if (metrics.mirrored) {
                badge()
                label()
                Spacer(Modifier.width(metrics.dp(metrics.iconLabelGapDp)))
                iconSlot()
            } else {
                iconSlot()
                Spacer(Modifier.width(metrics.dp(metrics.iconLabelGapDp)))
                label()
                badge()
            }
        }
    }
}

/**
 * Modal folder bloom over Home. The folder's apps use the same press-and-hold language as rows,
 * while the scrim closes on tap. Kept inside Home's overlay stack so the press sheet can open
 * above it without losing scroll or folder context.
 */
@Composable
fun FolderOverlay(
    folder: HomeItemUi.Folder?,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    metrics: HomeMetrics,
    insets: EdgeInsetsDp,
    accent: Color,
    iconsMasked: Boolean,
    notificationCounts: Map<String, Int>,
    pressController: PressSheetController,
    reducedMotion: Boolean,
    onEdit: (HomeItemUi.Folder) -> Unit,
    onDismiss: () -> Unit,
    onLaunchApp: (AppEntry, PressAnchor) -> Unit,
    onLongPressApp: (AppEntry, String, PressAnchor) -> Unit,
) {
    var lastFolder by remember { mutableStateOf(folder) }
    LaunchedEffect(folder) {
        if (folder != null) lastFolder = folder
    }
    val visible = folder != null
    val openMs = if (reducedMotion) Tuning.FolderReducedMotionMs else Tuning.FolderScrimOpenMs
    val closeMs = if (reducedMotion) Tuning.FolderReducedMotionMs else Tuning.FolderScrimCloseMs
    if (visible) {
        androidx.activity.compose.BackHandler(onBack = onDismiss)
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(openMs)),
        exit = fadeOut(tween(closeMs)),
        modifier = Modifier.fillMaxSize(),
    ) {
        val shown = folder ?: lastFolder
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Tuning.SheetScrim)
                .pointerInput(Unit) {
                    detectTapGestures { onDismiss() }
                },
        )
        if (shown != null) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(openMs)) + scaleIn(
                    initialScale = if (reducedMotion) 1f else Tuning.FolderOpenStartScale,
                    animationSpec = tween(openMs, easing = Tuning.SheetOpenEasing),
                ),
                exit = fadeOut(tween(closeMs)) + scaleOut(
                    targetScale = if (reducedMotion) 1f else Tuning.FolderOpenStartScale,
                    animationSpec = tween(closeMs, easing = Tuning.SheetCloseEasing),
                ),
                modifier = Modifier.fillMaxSize(),
            ) {
                FolderPanel(
                    folder = shown,
                    iconVersion = iconVersion,
                    iconFor = iconFor,
                    metrics = metrics,
                    insets = insets,
                    accent = accent,
                    iconsMasked = iconsMasked,
                    notificationCounts = notificationCounts,
                    pressController = pressController,
                    onEdit = onEdit,
                    onDismiss = onDismiss,
                    onLaunchApp = onLaunchApp,
                    onLongPressApp = onLongPressApp,
                )
            }
        }
    }
}

@Composable
private fun FolderPanel(
    folder: HomeItemUi.Folder,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    metrics: HomeMetrics,
    insets: EdgeInsetsDp,
    accent: Color,
    iconsMasked: Boolean,
    notificationCounts: Map<String, Int>,
    pressController: PressSheetController,
    onEdit: (HomeItemUi.Folder) -> Unit,
    onDismiss: () -> Unit,
    onLaunchApp: (AppEntry, PressAnchor) -> Unit,
    onLongPressApp: (AppEntry, String, PressAnchor) -> Unit,
) {
    val landscape = metrics.landscape
    val outerPadding = if (landscape) {
        val pane = metrics.landscapeGeometry.primaryPane
        PaddingValues(
            start = metrics.dp(pane.left),
            end = metrics.dp(metrics.widthDp - pane.right),
            top = metrics.dp(insets.top + Tuning.FolderPanelTopMarginDp),
            bottom = metrics.dp(insets.bottom + Tuning.FolderPanelTopMarginDp),
        )
    } else {
        PaddingValues(
            start = metrics.dp(Tuning.FolderPanelSideMarginDp),
            end = metrics.dp(Tuning.FolderPanelSideMarginDp),
            top = metrics.dp(insets.top + Tuning.FolderPanelTopMarginDp),
            bottom = metrics.dp(insets.bottom + Tuning.FolderPanelTopMarginDp),
        )
    }
    val panelMaxWidth = metrics.dp(
        if (landscape) Tuning.FolderPanelLandscapeMaxWidthDp else Tuning.FolderPanelMaxWidthDp,
    )
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(outerPadding),
        contentAlignment = Alignment.Center,
    ) {
        val maxPanelHeight = maxHeight * Tuning.FolderPanelMaxHeightFraction
        val shape = RoundedCornerShape(metrics.dp(Tuning.FolderPanelCornerDp))
        val density = LocalDensity.current
        val columns = FolderMath.gridColumns(landscape, density.fontScale)
        val scroll = rememberScrollState()
        Column(
            modifier = Modifier
                .widthIn(max = panelMaxWidth)
                .fillMaxWidth()
                .heightIn(max = maxPanelHeight)
                .clip(shape)
                .background(Tuning.SheetBackground)
                .pointerInput(Unit) { detectTapGestures { } }
                .semantics { paneTitle = folder.name },
        ) {
            FolderPanelHeader(
                folder = folder,
                metrics = metrics,
                accent = accent,
                onEdit = { onEdit(folder) },
                onDismiss = onDismiss,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(
                        start = metrics.dp(Tuning.FolderPanelGridSidePaddingDp),
                        end = metrics.dp(Tuning.FolderPanelGridSidePaddingDp),
                        top = metrics.dp(Tuning.FolderPanelGridTopPaddingDp),
                        bottom = metrics.dp(Tuning.FolderPanelGridBottomPaddingDp),
                    ),
            ) {
                val rows = folder.apps.chunked(columns)
                rows.forEachIndexed { rowIndex, rowApps ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(
                            metrics.dp(Tuning.FolderPanelColumnGapDp),
                        ),
                    ) {
                        rowApps.forEach { entry ->
                            FolderAppCell(
                                entry = entry,
                                iconVersion = iconVersion,
                                iconFor = iconFor,
                                metrics = metrics,
                                accent = accent,
                                iconsMasked = iconsMasked,
                                notificationCount = notificationCounts[entry.packageName]?.takeIf { it > 0 },
                                pressController = pressController,
                                modifier = Modifier.weight(1f),
                                onLaunch = { anchor -> onLaunchApp(entry, anchor) },
                                onLongPress = { anchor -> onLongPressApp(entry, folder.id, anchor) },
                            )
                        }
                        repeat(columns - rowApps.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                    if (rowIndex != rows.lastIndex) {
                        Spacer(Modifier.height(metrics.dp(Tuning.FolderPanelRowGapDp)))
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderPanelHeader(
    folder: HomeItemUi.Folder,
    metrics: HomeMetrics,
    accent: Color,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val count = folder.apps.size
    val countLabel = axylPlural(R.plurals.app_count, count, count)
    val editDescription = axylString(R.string.edit_folder_description, folder.name)
    val closeDescription = axylString(R.string.close_folder_description, folder.name)
    val title: @Composable RowScope.() -> Unit = {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.name,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.FolderPanelHeaderTitleFontSizeSp,
                    weight = FontWeight.Bold,
                    color = axylPrimaryText,
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(metrics.dp(Tuning.FolderPanelHeaderGapDp)))
            Text(
                text = countLabel,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.FolderPanelHeaderCountFontSizeSp,
                    weight = FontWeight.Medium,
                    color = axylSecondaryText,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
    val actions: @Composable RowScope.() -> Unit = {
        val editInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .height(metrics.dp(metrics.touchSizeDp(Tuning.FolderPanelActionSizeDp)))
                .widthIn(min = metrics.dp(metrics.touchSizeDp(Tuning.FolderPanelActionSizeDp)))
                .clip(RoundedCornerShape(percent = 50))
                .clickable(
                    interactionSource = editInteraction,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = editDescription,
                ) { onEdit() }
                .padding(horizontal = metrics.dp(10f))
                .semantics { contentDescription = editDescription },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = axylString(R.string.edit),
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.FolderDialogButtonFontSizeSp,
                    weight = FontWeight.Bold,
                    color = accent,
                ),
                maxLines = 1,
            )
        }
        val closeInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(metrics.dp(metrics.touchSizeDp(Tuning.FolderPanelActionSizeDp)))
                .clip(RoundedCornerShape(percent = 50))
                .clickable(
                    interactionSource = closeInteraction,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = closeDescription,
                ) { onDismiss() }
                .semantics { contentDescription = closeDescription },
            contentAlignment = Alignment.Center,
        ) {
            CloseGlyph(
                modifier = Modifier.size(metrics.dp(Tuning.FolderPanelActionGlyphDp)),
                color = axylSecondaryText,
            )
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(metrics.dp(Tuning.FolderPanelHeaderHeightDp))
            .padding(horizontal = metrics.dp(Tuning.FolderPanelHeaderPaddingDp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (metrics.mirrored) {
            actions()
            title()
        } else {
            title()
            actions()
        }
    }
}

@Composable
private fun FolderAppCell(
    entry: AppEntry,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    metrics: HomeMetrics,
    accent: Color,
    iconsMasked: Boolean,
    notificationCount: Int?,
    pressController: PressSheetController,
    modifier: Modifier = Modifier,
    onLaunch: (PressAnchor) -> Unit,
    onLongPress: (PressAnchor) -> Unit,
) {
    val pressState = rememberPressRowState()
    val iconSize = metrics.dp(
        metrics.iconSizeDp.coerceIn(Tuning.FavoriteIconSizeDp, Tuning.FolderGridIconMaxDp),
    )
    val labelSize = (metrics.labelSizeSp - 2f).coerceAtLeast(Tuning.FolderGridLabelMinFontSizeSp)
    val labelShadow = rememberAxylShadow()
    val labelStyle = remember(metrics, labelSize, labelShadow) {
        axylTextStyle(
            metrics = metrics,
            fontSizeSp = labelSize,
            weight = FontWeight.Medium,
            shadow = labelShadow,
        ).copy(
            textAlign = TextAlign.Center,
            lineHeight = metrics.sp(Tuning.FolderGridLabelLineHeightSp.coerceAtLeast(labelSize * 1.25f)),
        )
    }
    val icon = remember(entry.key, iconVersion) { iconFor(entry.key) }
    val count = notificationCount?.takeIf { it > 0 }
    val notificationText = count?.let { NotificationRules.formatCount(it) }
    val onClickLabel = if (notificationText != null) {
        axylString(R.string.open_app_unread, entry.label, notificationText)
    } else {
        axylString(R.string.open_app, entry.label)
    }
    val pressModifier = Modifier.pressAndHold(
        key = "folder-app:${entry.key}",
        controller = pressController,
        onTap = { anchor -> onLaunch(anchor) },
        onLongPress = { anchor -> onLongPress(anchor) },
        state = pressState,
        onClickLabel = onClickLabel,
        onLongClickLabel = axylString(R.string.app_options, entry.label),
        accent = accent,
    )
    Column(
        modifier = modifier
            .then(pressModifier)
            .padding(vertical = metrics.dp(4f)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(iconSize),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                bitmap = icon,
                size = iconSize,
                masked = iconsMasked,
                modifier = Modifier.graphicsLayer {
                    val s = pressState.iconScale
                    scaleX = s
                    scaleY = s
                },
            )
            if (count != null && notificationText != null) {
                NotificationCountBadge(
                    text = notificationText,
                    count = count,
                    metrics = metrics,
                    accent = accent,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(
                            x = metrics.dp(Tuning.FolderGridBadgeOffsetDp),
                            y = -metrics.dp(Tuning.FolderGridBadgeOffsetDp),
                        ),
                )
            }
            if (entry.isSecondaryProfile) {
                ProfileBadge(
                    entry = entry,
                    metrics = metrics,
                    modifier = Modifier.align(
                        if (metrics.mirrored) Alignment.BottomStart else Alignment.BottomEnd,
                    ),
                )
            }
        }
        Spacer(Modifier.height(metrics.dp(Tuning.FolderGridLabelGapDp)))
        Text(
            text = entry.label,
            style = labelStyle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
