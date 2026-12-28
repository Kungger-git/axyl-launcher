package dev.axyl.launcher.ui

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.axyl.launcher.R
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.apps.IconPackInfo
import dev.axyl.launcher.data.ClockHourFormat
import dev.axyl.launcher.data.CustomizationRules
import dev.axyl.launcher.data.IconShape
import dev.axyl.launcher.data.LauncherFont
import dev.axyl.launcher.data.LauncherSettings
import dev.axyl.launcher.ui.press.PressSheetController
import dev.axyl.launcher.ui.press.pressAndHold
import dev.axyl.launcher.ui.press.rememberPressRowState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// ------------------------------------------------------------------ shared style helpers

/** Picks whichever ember foreground (near-black or off-white) has better contrast on [accent]. */
internal fun contentColorOn(accent: Color): Color {
    val accentLuminance = accent.luminance()
    val backgroundLuminance = Tuning.SheetBackground.luminance()
    val foregroundLuminance = Tuning.TextPrimary.luminance()
    val darkContrast = (accentLuminance + 0.05f) / (backgroundLuminance + 0.05f)
    val lightContrast = (foregroundLuminance + 0.05f) / (accentLuminance + 0.05f)
    return if (darkContrast >= lightContrast) Tuning.SheetBackground else Tuning.TextPrimary
}

internal fun customTextStyle(
    metrics: HomeMetrics,
    fontSizeSp: Float,
    weight: FontWeight,
    color: Color,
    lineHeightSp: Float = fontSizeSp * 1.35f,
): TextStyle = TextStyle(
    color = color,
    fontFamily = metrics.fontFamily,
    fontSize = metrics.sp(fontSizeSp),
    fontWeight = weight,
    lineHeight = metrics.sp(lineHeightSp),
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

internal fun formatDecimal(value: Float, maxDecimals: Int = 1): String {
    val rounded = if (maxDecimals <= 0) value.roundToInt().toFloat() else {
        val factor = when (maxDecimals) { 1 -> 10f; else -> 100f }
        (value * factor).roundToInt() / factor
    }
    return if (abs(rounded - rounded.roundToInt()) < 0.01f) {
        rounded.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.${maxDecimals}f", rounded)
    }
}

@Composable
internal fun SettingsSectionLabel(text: String, metrics: HomeMetrics) {
    Text(
        text = text,
        style = customTextStyle(
            metrics = metrics,
            fontSizeSp = Tuning.SheetSectionLabelFontSizeSp,
            weight = FontWeight.SemiBold,
            color = axylSecondaryText,
            lineHeightSp = Tuning.SheetSectionLabelFontSizeSp * 1.3f,
        ),
        modifier = Modifier.padding(
            start = metrics.dp(4f),
            top = metrics.dp(Tuning.SheetSectionLabelTopDp),
            bottom = metrics.dp(Tuning.SheetSectionLabelBottomDp),
        ),
    )
}

@Composable
internal fun SettingsNote(text: String, metrics: HomeMetrics) {
    Text(
        text = text,
        style = customTextStyle(
            metrics = metrics,
            fontSizeSp = Tuning.SheetNoteFontSizeSp,
            weight = FontWeight.Normal,
            color = axylSecondaryText,
            lineHeightSp = Tuning.SheetNoteLineHeightSp,
        ),
    )
}

@Composable
internal fun SettingsEmptyCard(
    title: String,
    body: String,
    metrics: HomeMetrics,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp)))
            .background(Tuning.SheetCard)
            .padding(metrics.dp(Tuning.SheetControlCardPaddingDp)),
    ) {
        Text(
            text = title,
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                weight = FontWeight.SemiBold,
                color = axylPrimaryText,
                lineHeightSp = Tuning.SheetRowTitleLineHeightSp,
            ),
        )
        Spacer(Modifier.height(metrics.dp(6f)))
        Text(
            text = body,
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.SheetInfoBodyFontSizeSp,
                weight = FontWeight.Normal,
                color = axylSecondaryText,
                lineHeightSp = Tuning.SheetInfoBodyLineHeightSp,
            ),
        )
    }
}

@Composable
internal fun SettingsCardGap(metrics: HomeMetrics) {
    Spacer(Modifier.height(metrics.dp(Tuning.SheetCardVerticalGapDp)))
}

@Composable
internal fun SelectionMark(selected: Boolean, accent: Color, metrics: HomeMetrics, modifier: Modifier = Modifier) {
    val size = metrics.dp(Tuning.SheetCheckCircleDp)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (selected) accent else Color.Transparent)
            .then(
                if (selected) {
                    Modifier
                } else {
                    Modifier.border(metrics.dp(1.5f), Tuning.SheetUnselectedSwatchBorder, CircleShape)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            CheckGlyph(
                modifier = Modifier.size(metrics.dp(Tuning.SheetCheckGlyphDp)),
                color = contentColorOn(accent),
            )
        }
    }
}

@Composable
internal fun ChoiceChip(
    label: String,
    selected: Boolean,
    accent: Color,
    metrics: HomeMetrics,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    fontFamily: androidx.compose.ui.text.font.FontFamily? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(metrics.dp(Tuning.SheetChipCornerDp))
    Box(
        modifier = modifier
            .height(metrics.dp(metrics.touchSizeDp(Tuning.SheetChipHeightDp)))
            .clip(shape)
            .background(if (selected) accent else Tuning.SheetChipIdle)
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.SheetChipFontSizeSp,
                weight = FontWeight.SemiBold,
                color = if (selected) contentColorOn(accent) else axylPrimaryText,
                lineHeightSp = Tuning.SheetChipFontSizeSp * 1.2f,
            ).copy(fontFamily = fontFamily ?: metrics.fontFamily),
            maxLines = 1,
            softWrap = false,
        )
    }
}

// ------------------------------------------------------------------ favorites editor

@Composable
internal fun FavoritesEditorPage(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    homeItems: List<HomeItemUi>,
    allApps: List<AppEntry>,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    actions: HomeActions,
    onAppLongPress: (AppEntry) -> Unit,
    onRequestRemoveFolder: (HomeItemUi.Folder) -> Unit,
    onFolderLongPress: (HomeItemUi.Folder) -> Unit,
) {
    val accent = Color(settings.accentColorArgb)
    val view = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val pitchPx = with(density) {
        metrics.dp(
            metrics.touchSizeDp(Tuning.FavoriteEditorRowHeightDp) + Tuning.FavoriteEditorRowGapDp,
        ).toPx()
    }
    val iconsMasked = settings.iconShape != IconShape.System

    val appsByKey = remember(allApps) { allApps.associateBy { it.key } }
    val itemsByToken = remember(homeItems) { homeItems.associateBy { it.token } }
    val placedAppKeys = remember(homeItems) {
        buildSet {
            for (item in homeItems) {
                when (item) {
                    is HomeItemUi.App -> add(item.entry.key)
                    is HomeItemUi.Folder -> item.apps.forEach { add(it.key) }
                }
            }
        }
    }
    val candidateApps = remember(allApps, placedAppKeys) {
        allApps.filter { it.key !in placedAppKeys }
    }

    var order by remember { mutableStateOf(homeItems.map { it.token }) }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragDelta by remember { mutableFloatStateOf(0f) }
    var dragMoved by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    // Resync from persisted state only when the persisted Home items actually change.
    LaunchedEffect(homeItems) {
        if (draggingKey == null) order = homeItems.map { it.token }
    }

    fun editorTitle(token: String): String = when (val item = itemsByToken[token]) {
        is HomeItemUi.App -> item.entry.label
        is HomeItemUi.Folder -> item.name
        null -> token
    }

    fun commit(newOrder: List<String>) {
        order = newOrder
        actions.onHomeOrderChange(newOrder)
    }

    fun removeItem(item: HomeItemUi) {
        when (item) {
            is HomeItemUi.App -> {
                order = order.filterNot { it == item.token }
                actions.onToggleFavorite(item.entry, false)
            }
            is HomeItemUi.Folder -> onRequestRemoveFolder(item)
        }
    }

    fun moveItem(token: String, delta: Int) {
        val moved = CustomizationRules.moveFavorite(order, token, delta)
        if (moved == order) return
        val newIndex = moved.indexOf(token)
        commit(moved)
        view.announceForAccessibility(
            context.getString(R.string.moved_item, editorTitle(token), newIndex + 1, moved.size),
        )
    }

    fun addItem(key: String) {
        if (key !in order) {
            val app = appsByKey[key] ?: return
            order = order + key
            actions.onToggleFavorite(app, true)
            query = ""
        }
    }

    fun onDragStart(token: String) {
        draggingKey = token
        dragDelta = 0f
        dragMoved = false
    }

    fun onDrag(token: String, dy: Float) {
        if (draggingKey != token) return
        dragDelta += dy
        val from = order.indexOf(token)
        if (from < 0) return
        var to = from
        var guard = 0
        while (dragDelta > pitchPx / 2f && to < order.lastIndex && guard < 2) {
            dragDelta -= pitchPx
            to++
            guard++
        }
        while (dragDelta < -pitchPx / 2f && to > 0 && guard < 2) {
            dragDelta += pitchPx
            to--
            guard++
        }
        if (to != from) {
            val mutable = order.toMutableList()
            mutable.removeAt(from)
            mutable.add(to, token)
            order = mutable
            dragMoved = true
            if (settings.hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }
    }

    fun onDragEnd(token: String) {
        if (draggingKey != token) return
        draggingKey = null
        dragDelta = 0f
        if (dragMoved) {
            dragMoved = false
            actions.onHomeOrderChange(order)
        }
    }

    fun onDragCancel(token: String) {
        if (draggingKey == token) {
            draggingKey = null
            dragDelta = 0f
            if (dragMoved) {
                dragMoved = false
                actions.onHomeOrderChange(order)
            }
        }
    }

    val filteredCandidates = remember(candidateApps, query) {
        val q = query.trim()
        if (q.isEmpty()) candidateApps else candidateApps.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = metrics.dp(Tuning.SheetSideMarginDp)),
    ) {
        SettingsNote(
            axylString(R.string.favorites_editor_note),
            metrics,
        )

        SettingsSectionLabel(axylString(R.string.home_section, order.size), metrics)
        if (order.isEmpty()) {
            SettingsEmptyCard(
                title = axylString(R.string.your_home_is_empty),
                body = axylString(R.string.your_home_is_empty_body),
                metrics = metrics,
            )
        } else {
            Column {
                order.forEachIndexed { position, token ->
                    val item = itemsByToken[token] ?: return@forEachIndexed
                    androidx.compose.runtime.key(token) {
                        when (item) {
                            is HomeItemUi.App -> {
                                val app = item.entry
                                val icon = remember(app.key, iconVersion) { iconFor(app.key) }
                                HomeEditorRow(
                                    itemKey = token,
                                    title = app.label,
                                    subtitle = null,
                                    metrics = metrics,
                                    accent = accent,
                                    position = position,
                                    total = order.size,
                                    dragging = draggingKey == token,
                                    dragDelta = dragDelta,
                                    removeDescription = axylString(R.string.remove_app_from_home, app.label),
                                    longClickLabel = axylString(R.string.app_options, app.label),
                                    onRemove = { removeItem(item) },
                                    onLongPress = { onAppLongPress(app) },
                                    onMoveUp = { moveItem(token, -1) },
                                    onMoveDown = { moveItem(token, 1) },
                                    onDragStart = { onDragStart(token) },
                                    onDrag = { dy -> onDrag(token, dy) },
                                    onDragEnd = { onDragEnd(token) },
                                    onDragCancel = { onDragCancel(token) },
                                    preview = {
                                        AppIcon(
                                            bitmap = icon,
                                            size = metrics.dp(Tuning.FavoriteEditorIconSizeDp),
                                            masked = iconsMasked,
                                        )
                                    },
                                )
                            }
                            is HomeItemUi.Folder -> {
                                val countLabel = axylPlural(R.plurals.app_count, item.apps.size, item.apps.size)
                                HomeEditorRow(
                                    itemKey = token,
                                    title = item.name,
                                    subtitle = countLabel,
                                    metrics = metrics,
                                    accent = accent,
                                    position = position,
                                    total = order.size,
                                    dragging = draggingKey == token,
                                    dragDelta = dragDelta,
                                    removeDescription = axylString(R.string.remove_folder_from_home, item.name),
                                    longClickLabel = axylString(R.string.folder_options, item.name),
                                    onRemove = { removeItem(item) },
                                    onLongPress = { onFolderLongPress(item) },
                                    onMoveUp = { moveItem(token, -1) },
                                    onMoveDown = { moveItem(token, 1) },
                                    onDragStart = { onDragStart(token) },
                                    onDrag = { dy -> onDrag(token, dy) },
                                    onDragEnd = { onDragEnd(token) },
                                    onDragCancel = { onDragCancel(token) },
                                    preview = {
                                        FolderTile(
                                            apps = item.apps,
                                            iconVersion = iconVersion,
                                            iconFor = iconFor,
                                            size = metrics.dp(Tuning.FavoriteEditorIconSizeDp),
                                            metrics = metrics,
                                            accent = accent,
                                            iconsMasked = iconsMasked,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        SettingsSectionLabel(axylString(R.string.add_apps_section), metrics)
        EditorSearchField(
            query = query,
            onQueryChange = { query = it.take(Tuning.ContextMenuRenameMaxLength) },
            metrics = metrics,
            accent = accent,
        )
        Spacer(Modifier.height(metrics.dp(Tuning.FavoriteEditorRowGapDp + 2f)))

        if (candidateApps.isEmpty()) {
            SettingsEmptyCard(
                title = axylString(R.string.all_apps_added),
                body = axylString(R.string.all_apps_added_body),
                metrics = metrics,
            )
        } else if (filteredCandidates.isEmpty()) {
            SettingsEmptyCard(
                title = axylString(R.string.no_matches),
                body = axylString(R.string.no_app_matches, query.trim()),
                metrics = metrics,
            )
        } else {
            Column {
                filteredCandidates.forEach { app ->
                    androidx.compose.runtime.key(app.key) {
                        val icon = remember(app.key, iconVersion) { iconFor(app.key) }
                        AddAppRow(
                            app = app,
                            icon = icon,
                            metrics = metrics,
                            accent = accent,
                            iconsMasked = iconsMasked,
                            destinationLabel = axylString(R.string.home_destination),
                            onAdd = { addItem(app.key) },
                        )
                        SettingsCardGap(metrics)
                    }
                }
            }
        }
        Spacer(Modifier.height(metrics.dp(Tuning.SheetGroupGapDp)))
    }
}

@Composable
internal fun FolderEditorPage(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    folder: HomeItemUi.Folder,
    allApps: List<AppEntry>,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    actions: HomeActions,
    onAppLongPress: (AppEntry) -> Unit,
    onRequestRenameFolder: (HomeItemUi.Folder) -> Unit,
    onRequestRemoveFolder: (HomeItemUi.Folder) -> Unit,
) {
    val accent = Color(settings.accentColorArgb)
    val view = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val pitchPx = with(density) {
        metrics.dp(
            metrics.touchSizeDp(Tuning.FavoriteEditorRowHeightDp) + Tuning.FavoriteEditorRowGapDp,
        ).toPx()
    }
    val iconsMasked = settings.iconShape != IconShape.System
    val folderKeys = remember(folder.apps) { folder.apps.map { it.key } }
    val folderKeySet = remember(folderKeys) { folderKeys.toSet() }
    val appsByKey = remember(allApps, folder.apps) {
        (allApps + folder.apps).associateBy { it.key }
    }
    val candidateApps = remember(allApps, folderKeySet) {
        allApps.filter { it.key !in folderKeySet }
    }

    var order by remember(folder.id) { mutableStateOf(folderKeys) }
    var draggingKey by remember(folder.id) { mutableStateOf<String?>(null) }
    var dragDelta by remember(folder.id) { mutableFloatStateOf(0f) }
    var dragMoved by remember(folder.id) { mutableStateOf(false) }
    var query by remember(folder.id) { mutableStateOf("") }

    LaunchedEffect(folder.id, folderKeys) {
        if (draggingKey == null) order = folderKeys
    }

    fun editorTitle(key: String): String = appsByKey[key]?.label ?: key

    fun moveApp(key: String, delta: Int) {
        val moved = CustomizationRules.moveFavorite(order, key, delta)
        if (moved == order) return
        order = moved
        actions.onReorderFolderApps(folder.id, moved)
        val newIndex = moved.indexOf(key)
        view.announceForAccessibility(
            context.getString(R.string.moved_item, editorTitle(key), newIndex + 1, moved.size),
        )
    }

    fun removeApp(key: String) {
        order = order.filterNot { it == key }
        actions.onRemoveAppFromFolder(key)
    }

    fun addApp(key: String) {
        if (key in order) return
        order = order + key
        actions.onAddAppToFolder(key, folder.id)
        query = ""
    }

    fun onDragStart(key: String) {
        draggingKey = key
        dragDelta = 0f
        dragMoved = false
    }

    fun onDrag(key: String, dy: Float) {
        if (draggingKey != key) return
        dragDelta += dy
        val from = order.indexOf(key)
        if (from < 0) return
        var to = from
        var guard = 0
        while (dragDelta > pitchPx / 2f && to < order.lastIndex && guard < 2) {
            dragDelta -= pitchPx
            to++
            guard++
        }
        while (dragDelta < -pitchPx / 2f && to > 0 && guard < 2) {
            dragDelta += pitchPx
            to--
            guard++
        }
        if (to != from) {
            val mutable = order.toMutableList()
            mutable.removeAt(from)
            mutable.add(to, key)
            order = mutable
            dragMoved = true
            if (settings.hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }
    }

    fun onDragEnd(key: String) {
        if (draggingKey != key) return
        draggingKey = null
        dragDelta = 0f
        if (dragMoved) {
            dragMoved = false
            actions.onReorderFolderApps(folder.id, order)
        }
    }

    fun onDragCancel(key: String) {
        if (draggingKey == key) {
            draggingKey = null
            dragDelta = 0f
            if (dragMoved) {
                dragMoved = false
                actions.onReorderFolderApps(folder.id, order)
            }
        }
    }

    val filteredCandidates = remember(candidateApps, query) {
        val q = query.trim()
        if (q.isEmpty()) candidateApps else candidateApps.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = metrics.dp(Tuning.SheetSideMarginDp)),
    ) {
        SettingsNote(
            axylString(R.string.folder_editor_note, folder.name),
            metrics,
        )
        Spacer(Modifier.height(metrics.dp(10f)))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            AxylSheetButton(
                label = axylString(R.string.rename_folder),
                metrics = metrics,
                accent = accent,
                onClick = { onRequestRenameFolder(folder) },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(metrics.dp(8f)))
            AxylSheetButton(
                label = axylString(R.string.remove_folder),
                metrics = metrics,
                accent = Tuning.ContextMenuDestructive,
                onClick = { onRequestRemoveFolder(folder) },
                modifier = Modifier.weight(1f),
            )
        }

        SettingsSectionLabel(axylString(R.string.apps_in_folder_section, folder.name.uppercase(), order.size), metrics)
        if (order.isEmpty()) {
            SettingsEmptyCard(
                title = axylString(R.string.folder_is_empty),
                body = axylString(R.string.folder_is_empty_body),
                metrics = metrics,
            )
        } else {
            Column {
                order.forEachIndexed { position, key ->
                    val app = appsByKey[key] ?: return@forEachIndexed
                    androidx.compose.runtime.key(key) {
                        val icon = remember(app.key, iconVersion) { iconFor(app.key) }
                        HomeEditorRow(
                            itemKey = key,
                            title = app.label,
                            subtitle = null,
                            metrics = metrics,
                            accent = accent,
                            position = position,
                            total = order.size,
                            dragging = draggingKey == key,
                            dragDelta = dragDelta,
                            removeDescription = axylString(R.string.move_app_out_of_folder, app.label, folder.name),
                            longClickLabel = axylString(R.string.app_options, app.label),
                            onRemove = { removeApp(key) },
                            onLongPress = { onAppLongPress(app) },
                            onMoveUp = { moveApp(key, -1) },
                            onMoveDown = { moveApp(key, 1) },
                            onDragStart = { onDragStart(key) },
                            onDrag = { dy -> onDrag(key, dy) },
                            onDragEnd = { onDragEnd(key) },
                            onDragCancel = { onDragCancel(key) },
                            preview = {
                                AppIcon(
                                    bitmap = icon,
                                    size = metrics.dp(Tuning.FavoriteEditorIconSizeDp),
                                    masked = iconsMasked,
                                )
                            },
                        )
                    }
                }
            }
        }

        SettingsSectionLabel(axylString(R.string.add_apps_section), metrics)
        EditorSearchField(
            query = query,
            onQueryChange = { query = it.take(Tuning.ContextMenuRenameMaxLength) },
            metrics = metrics,
            accent = accent,
        )
        Spacer(Modifier.height(metrics.dp(Tuning.FavoriteEditorRowGapDp + 2f)))

        if (candidateApps.isEmpty()) {
            SettingsEmptyCard(
                title = axylString(R.string.all_apps_in_folder),
                body = axylString(R.string.all_apps_in_folder_body, folder.name),
                metrics = metrics,
            )
        } else if (filteredCandidates.isEmpty()) {
            SettingsEmptyCard(
                title = axylString(R.string.no_matches),
                body = axylString(R.string.no_app_matches, query.trim()),
                metrics = metrics,
            )
        } else {
            Column {
                filteredCandidates.forEach { app ->
                    androidx.compose.runtime.key(app.key) {
                        val icon = remember(app.key, iconVersion) { iconFor(app.key) }
                        AddAppRow(
                            app = app,
                            icon = icon,
                            metrics = metrics,
                            accent = accent,
                            iconsMasked = iconsMasked,
                            destinationLabel = folder.name,
                            onAdd = { addApp(app.key) },
                        )
                        SettingsCardGap(metrics)
                    }
                }
            }
        }
        Spacer(Modifier.height(metrics.dp(Tuning.SheetGroupGapDp)))
    }
}

@Composable
private fun EditorSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    metrics: HomeMetrics,
    accent: Color,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(metrics.dp(metrics.touchSizeDp(Tuning.FavoriteEditorSearchHeightDp)))
            .clip(RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp)))
            .background(Tuning.SheetCard),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (query.isEmpty()) {
            Text(
                text = axylString(R.string.search_apps),
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.FavoriteEditorSearchFontSizeSp,
                    weight = FontWeight.Normal,
                    color = axylSecondaryText,
                ),
                modifier = Modifier.padding(
                    horizontal = metrics.dp(Tuning.FavoriteEditorSearchHorizontalPaddingDp),
                ),
            )
        }
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.FavoriteEditorSearchFontSizeSp,
                weight = FontWeight.Medium,
                color = axylPrimaryText,
            ),
            cursorBrush = SolidColor(accent),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = metrics.dp(Tuning.FavoriteEditorSearchHorizontalPaddingDp)),
        )
    }
}

@Composable
private fun HomeEditorRow(
    itemKey: String,
    title: String,
    subtitle: String?,
    metrics: HomeMetrics,
    accent: Color,
    position: Int,
    total: Int,
    dragging: Boolean,
    dragDelta: Float,
    removeDescription: String,
    longClickLabel: String?,
    onRemove: () -> Unit,
    onLongPress: (() -> Unit)?,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    preview: @Composable () -> Unit,
) {
    val rowHeight = metrics.touchSizeDp(Tuning.FavoriteEditorRowHeightDp)
    val rowPitch = rowHeight + Tuning.FavoriteEditorRowGapDp
    val rowShape = RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp))
    val removeInteraction = remember { MutableInteractionSource() }
    val editorPressController = remember { PressSheetController() }
    val pressState = rememberPressRowState()
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnMoveUp by rememberUpdatedState(onMoveUp)
    val currentOnMoveDown by rememberUpdatedState(onMoveDown)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    val positionDescription = axylString(R.string.item_position, position + 1, total)
    val reorderDescription = axylString(R.string.reorder_item, title)
    val moveActions = buildList {
        if (position > 0) {
            add(
                CustomAccessibilityAction(axylString(R.string.move_up)) {
                    currentOnMoveUp()
                    true
                },
            )
        }
        if (position < total - 1) {
            add(
                CustomAccessibilityAction(axylString(R.string.move_down)) {
                    currentOnMoveDown()
                    true
                },
            )
        }
    }
    val longPressModifier = if (onLongPress != null) {
        Modifier.pressAndHold(
            key = itemKey,
            controller = editorPressController,
            onTap = null,
            onLongPress = { currentOnLongPress?.invoke() },
            state = pressState,
            onLongClickLabel = longClickLabel,
            accent = accent,
        )
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(metrics.dp(rowPitch))
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer { translationY = if (dragging) dragDelta else 0f },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = metrics.dp(Tuning.FavoriteEditorRowGapDp))
                .height(metrics.dp(rowHeight))
                .clip(rowShape)
                .background(if (dragging) Tuning.SheetChipIdle else Tuning.SheetCard),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(longPressModifier)
                    .semantics(mergeDescendants = true) {
                        stateDescription = positionDescription
                        customActions = moveActions
                    }
                    .padding(
                        start = metrics.dp(Tuning.FavoriteEditorCardPaddingDp),
                        end = metrics.dp(4f),
                    ),
            ) {
                preview()
                Spacer(Modifier.width(metrics.dp(Tuning.FavoriteEditorIconGapDp)))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = customTextStyle(
                            metrics = metrics,
                            fontSizeSp = Tuning.FavoriteEditorLabelFontSizeSp,
                            weight = FontWeight.Medium,
                            color = axylPrimaryText,
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = customTextStyle(
                                metrics = metrics,
                                fontSizeSp = Tuning.FolderPickerSubtitleFontSizeSp,
                                weight = FontWeight.Normal,
                                color = axylSecondaryText,
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(metrics.dp(metrics.touchSizeDp(Tuning.FavoriteEditorActionSizeDp)))
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = removeInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = removeDescription,
                    ) { onRemove() }
                    .semantics { contentDescription = removeDescription },
                contentAlignment = Alignment.Center,
            ) {
                CloseGlyph(
                    modifier = Modifier.size(metrics.dp(Tuning.FavoriteEditorRemoveGlyphSizeDp)),
                    color = axylSecondaryText,
                )
            }
            Box(
                modifier = Modifier
                    .width(metrics.dp(metrics.touchSizeDp(Tuning.FavoriteEditorHandleWidthDp)))
                    .fillMaxHeight()
                    .pointerInput(itemKey, metrics.scale) {
                        detectDragGestures(
                            onDragStart = { currentOnDragStart() },
                            onDragEnd = { currentOnDragEnd() },
                            onDragCancel = { currentOnDragCancel() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                currentOnDrag(dragAmount.y)
                            },
                        )
                    }
                    .semantics {
                        contentDescription = reorderDescription
                        stateDescription = positionDescription
                        customActions = moveActions
                    },
                contentAlignment = Alignment.Center,
            ) {
                DragHandleGlyph(
                    modifier = Modifier.size(metrics.dp(Tuning.FavoriteEditorGlyphSizeDp)),
                    color = if (dragging) accent else axylSecondaryText,
                )
            }
        }
    }
}

@Composable
private fun AddAppRow(
    app: AppEntry,
    icon: ImageBitmap?,
    metrics: HomeMetrics,
    accent: Color,
    iconsMasked: Boolean,
    destinationLabel: String,
    onAdd: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(metrics.dp(metrics.touchSizeDp(Tuning.FavoriteEditorAddRowHeightDp)))
            .clip(RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp)))
            .background(Tuning.SheetCard)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = axylString(R.string.add_app_to_destination, app.label, destinationLabel),
            ) { onAdd() }
            .padding(
                start = metrics.dp(Tuning.FavoriteEditorCardPaddingDp),
                end = metrics.dp(Tuning.FavoriteEditorCardPaddingDp),
            ),
    ) {
        AppIcon(
            bitmap = icon,
            size = metrics.dp(Tuning.FavoriteEditorIconSizeDp),
            masked = iconsMasked,
        )
        Spacer(Modifier.width(metrics.dp(Tuning.FavoriteEditorIconGapDp)))
        Text(
            text = app.label,
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.FavoriteEditorLabelFontSizeSp,
                weight = FontWeight.Medium,
                color = axylPrimaryText,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(metrics.dp(metrics.touchSizeDp(Tuning.FavoriteEditorAddButtonSizeDp)))
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.20f)),
            contentAlignment = Alignment.Center,
        ) {
            PlusGlyph(
                modifier = Modifier.size(metrics.dp(Tuning.FavoriteEditorAddGlyphSizeDp)),
                color = accent,
            )
        }
    }
}

// ------------------------------------------------------------------ home screen settings

@Composable
internal fun HomeSettingsPage(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    hiddenApps: List<AppEntry>,
    iconPacks: List<IconPackInfo>,
    actions: HomeActions,
    onOpenIconPack: () -> Unit,
    onOpenHiddenApps: () -> Unit,
    onOpenIconShape: () -> Unit,
    onOpenWidgets: () -> Unit,
) {
    if (metrics.landscape) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = metrics.dp(Tuning.LandscapeSheetSideMarginDp)),
        ) {
            Column(Modifier.weight(1f)) {
                HomeSettingsLeftColumn(
                    metrics = metrics,
                    settings = settings,
                    iconPacks = iconPacks,
                    actions = actions,
                    onOpenIconPack = onOpenIconPack,
                    onOpenIconShape = onOpenIconShape,
                    onOpenWidgets = onOpenWidgets,
                )
            }
            Spacer(Modifier.width(metrics.dp(12f)))
            Column(Modifier.weight(1f)) {
                HomeSettingsRightColumn(
                    metrics = metrics,
                    settings = settings,
                    hiddenApps = hiddenApps,
                    actions = actions,
                    onOpenHiddenApps = onOpenHiddenApps,
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = metrics.dp(Tuning.SheetSideMarginDp)),
        ) {
            HomeSettingsLeftColumn(
                metrics = metrics,
                settings = settings,
                iconPacks = iconPacks,
                actions = actions,
                onOpenIconPack = onOpenIconPack,
                onOpenIconShape = onOpenIconShape,
                onOpenWidgets = onOpenWidgets,
            )
            HomeSettingsRightColumn(
                metrics = metrics,
                settings = settings,
                hiddenApps = hiddenApps,
                actions = actions,
                onOpenHiddenApps = onOpenHiddenApps,
            )
        }
    }
}

@Composable
private fun HomeSettingsLeftColumn(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    iconPacks: List<IconPackInfo>,
    actions: HomeActions,
    onOpenIconPack: () -> Unit,
    onOpenIconShape: () -> Unit,
    onOpenWidgets: () -> Unit,
) {
    val accent = Color(settings.accentColorArgb)
    val context = LocalContext.current
    val selectedPackLabel = iconPacks.firstOrNull { it.packageName == settings.iconPackPackage }?.label
        ?: if (settings.iconPackPackage.isEmpty()) axylString(R.string.system_icons) else axylString(R.string.system_icons_pack_unavailable)
SettingsNote(axylString(R.string.settings_live_note), metrics)
SettingsSectionLabel(axylString(R.string.widgets_section), metrics)
SettingsChevronCard(
    title = axylString(R.string.widgets_title),
    subtitle = axylString(R.string.widgets_subtitle),
    metrics = metrics,
    onClick = onOpenWidgets,
)
SettingsCardGap(metrics)

SettingsSectionLabel(axylString(R.string.layout_section), metrics)
SliderSettingCard(
    title = axylString(R.string.icon_size),
    value = settings.iconSizeDp,
    valueRange = Tuning.IconSizeMinDp..Tuning.IconSizeMaxDp,
    step = Tuning.SliderStepDp,
    accent = accent,
    metrics = metrics,
    formatValue = { context.getString(R.string.dp_value, formatDecimal(it, 0)) },
    onValueChange = actions.onIconSizeChange,
)
SettingsCardGap(metrics)
SliderSettingCard(
    title = axylString(R.string.row_spacing),
    value = settings.rowSpacingDp,
    valueRange = Tuning.RowSpacingMinDp..Tuning.RowSpacingMaxDp,
    step = Tuning.SliderRowSpacingStepDp,
    accent = accent,
    metrics = metrics,
    formatValue = { context.getString(R.string.dp_value, formatDecimal(it, 1)) },
    onValueChange = actions.onRowSpacingChange,
)
SettingsCardGap(metrics)
SliderSettingCard(
    title = axylString(R.string.label_size),
    value = settings.labelSizeSp,
    valueRange = Tuning.LabelSizeMinSp..Tuning.LabelSizeMaxSp,
    step = Tuning.SliderStepSp,
    accent = accent,
    metrics = metrics,
    formatValue = { context.getString(R.string.sp_value, formatDecimal(it, 1)) },
    onValueChange = actions.onLabelSizeChange,
)
SettingsCardGap(metrics)
AccentColorCard(settings = settings, accent = accent, metrics = metrics, onAccentChange = actions.onAccentColorChange)
SettingsCardGap(metrics)
FontCard(settings = settings, accent = accent, metrics = metrics, onFontChange = actions.onFontChange)
SettingsCardGap(metrics)
SettingsChevronCard(
    title = axylString(R.string.icon_pack),
    subtitle = selectedPackLabel,
    metrics = metrics,
    onClick = onOpenIconPack,
)

SettingsSectionLabel(axylString(R.string.appearance_section), metrics)
SettingsChevronCard(
    title = axylString(R.string.icon_shape),
    subtitle = iconShapeTitle(settings.iconShape),
    metrics = metrics,
    onClick = onOpenIconShape,
)
SettingsCardGap(metrics)
SettingsToggleCard(
    title = axylString(R.string.tinted_icons),
    subtitle = axylString(R.string.tinted_icons_subtitle),
    checked = settings.tintedIcons,
    accent = accent,
    metrics = metrics,
    onCheckedChange = actions.onTintedIconsChange,
)
}

@Composable
private fun HomeSettingsRightColumn(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    hiddenApps: List<AppEntry>,
    actions: HomeActions,
    onOpenHiddenApps: () -> Unit,
) {
    val accent = Color(settings.accentColorArgb)
    val context = LocalContext.current
SettingsSectionLabel(axylString(R.string.gestures_section), metrics)
SliderSettingCard(
    title = axylString(R.string.wave_amplitude),
    value = settings.waveAmplitudeDp,
    valueRange = Tuning.WaveAmplitudeMinSettingDp..Tuning.WaveAmplitudeMaxSettingDp,
    step = Tuning.SliderStepDp,
    accent = accent,
    metrics = metrics,
    formatValue = { context.getString(R.string.dp_value, formatDecimal(it, 0)) },
    onValueChange = actions.onWaveAmplitudeChange,
)
SettingsCardGap(metrics)
SliderSettingCard(
    title = axylString(R.string.wave_width),
    value = settings.waveWidthDp,
    valueRange = Tuning.WaveWidthMinDp..Tuning.WaveWidthMaxDp,
    step = Tuning.SliderStepDp,
    accent = accent,
    metrics = metrics,
    formatValue = { context.getString(R.string.dp_value, formatDecimal(it, 0)) },
    onValueChange = actions.onWaveWidthChange,
)
SettingsCardGap(metrics)
SettingsToggleCard(
    title = axylString(R.string.text_contrast),
    subtitle = axylString(R.string.text_contrast_subtitle),
    checked = settings.textContrast,
    accent = accent,
    metrics = metrics,
    onCheckedChange = actions.onTextContrastChange,
)
SettingsCardGap(metrics)
SettingsToggleCard(
    title = axylString(R.string.haptics),
    subtitle = axylString(R.string.haptics_subtitle),
    checked = settings.hapticsEnabled,
    accent = accent,
    metrics = metrics,
    onCheckedChange = actions.onHapticsChange,
)
SettingsCardGap(metrics)
SettingsToggleCard(
    title = axylString(R.string.left_handed_mode),
    subtitle = axylString(R.string.left_handed_subtitle),
    checked = settings.leftHanded,
    accent = accent,
    metrics = metrics,
    onCheckedChange = actions.onLeftHandedChange,
)
SettingsCardGap(metrics)
SettingsToggleCard(
    title = axylString(R.string.double_tap_lock),
    subtitle = axylString(R.string.double_tap_lock_subtitle),
    checked = settings.doubleTapToLock,
    accent = accent,
    metrics = metrics,
    onCheckedChange = actions.onDoubleTapToLockChange,
)

SettingsSectionLabel(axylString(R.string.apps_section), metrics)
SettingsToggleCard(
    title = axylString(R.string.lock_hidden_apps),
    subtitle = axylString(R.string.lock_hidden_apps_subtitle),
    checked = settings.lockHiddenApps,
    accent = accent,
    metrics = metrics,
    onCheckedChange = actions.onLockHiddenAppsChange,
)
SettingsCardGap(metrics)
SettingsChevronCard(
    title = axylString(R.string.hidden_apps_title),
    subtitle = if (hiddenApps.isEmpty()) axylString(R.string.no_hidden_apps) else axylString(R.string.hidden_apps_count, hiddenApps.size),
    metrics = metrics,
    onClick = onOpenHiddenApps,
)

SettingsSectionLabel(axylString(R.string.backup_section), metrics)
SettingsActionCard(
    title = axylString(R.string.export_settings),
    subtitle = axylString(R.string.export_settings_subtitle),
    icon = { ExportGlyph(Modifier.fillMaxSize(), accent) },
    metrics = metrics,
    onClick = actions.onExportSettings,
)
SettingsCardGap(metrics)
SettingsActionCard(
    title = axylString(R.string.import_settings),
    subtitle = axylString(R.string.import_settings_subtitle),
    icon = { ImportGlyph(Modifier.fillMaxSize(), accent) },
    metrics = metrics,
    onClick = actions.onImportSettings,
)
Spacer(Modifier.height(metrics.dp(Tuning.SheetGroupGapDp)))
}

@Composable
private fun SliderSettingCard(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    accent: Color,
    metrics: HomeMetrics,
    formatValue: (Float) -> String,
    onValueChange: (Float) -> Unit,
) {
    var dragValue by remember { mutableStateOf<Float?>(null) }
    var lastSentAt by remember { mutableLongStateOf(0L) }
    val shown = dragValue ?: value
    val cardShape = RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(Tuning.SheetCard)
            .padding(
                start = metrics.dp(Tuning.SheetCardHorizontalPaddingDp),
                end = metrics.dp(Tuning.SheetCardHorizontalPaddingDp),
                top = metrics.dp(Tuning.SliderCardVerticalPaddingDp),
                bottom = metrics.dp(Tuning.SliderCardVerticalPaddingDp - 4f),
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = title,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                    weight = FontWeight.Medium,
                    color = axylPrimaryText,
                    lineHeightSp = Tuning.SheetRowTitleLineHeightSp,
                ),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = formatValue(shown),
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetInfoBodyFontSizeSp,
                    weight = FontWeight.SemiBold,
                    color = accent,
                ),
            )
        }
        Spacer(Modifier.height(metrics.dp(Tuning.SliderLabelGapDp)))
        AxylSlider(
            label = title,
            valueText = formatValue(shown),
            value = shown,
            min = valueRange.start,
            max = valueRange.endInclusive,
            step = step,
            accent = accent,
            metrics = metrics,
            modifier = Modifier.fillMaxWidth(),
            onValueChange = { raw ->
                val snapped = CustomizationRules.snap(raw, valueRange.start, valueRange.endInclusive, step)
                if (snapped != dragValue) {
                    dragValue = snapped
                    val now = SystemClock.uptimeMillis()
                    if (now - lastSentAt >= Tuning.SliderLivePersistIntervalMs) {
                        lastSentAt = now
                        onValueChange(snapped)
                    }
                }
            },
            onValueChangeFinished = {
                dragValue?.let { finalValue ->
                    if (finalValue != value) onValueChange(finalValue)
                }
                dragValue = null
                lastSentAt = 0L
            },
        )
    }
}

@Composable
internal fun AxylSlider(
    label: String,
    valueText: String,
    value: Float,
    min: Float,
    max: Float,
    step: Float,
    accent: Color,
    metrics: HomeMetrics,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val insetPx = with(density) { metrics.dp(Tuning.SliderHorizontalInsetDp).toPx() }
    val trackHeightPx = with(density) { metrics.dp(Tuning.SliderTrackHeightDp).toPx() }
    val thumbRadiusPx = with(density) { metrics.dp(Tuning.SliderThumbRadiusDp).toPx() }
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)

    fun valueAt(x: Float, width: Float): Float {
        val usable = (width - insetPx * 2f).coerceAtLeast(1f)
        val fraction = ((x - insetPx) / usable).coerceIn(0f, 1f)
        return CustomizationRules.snap(min + fraction * (max - min), min, max, step)
    }

    val snappedValue = CustomizationRules.snap(value, min, max, step)
    val decreased = CustomizationRules.stepValue(snappedValue, -1, min, max, step)
    val increased = CustomizationRules.stepValue(snappedValue, 1, min, max, step)
    val decreaseLabel = axylString(R.string.decrease_label, label)
    val increaseLabel = axylString(R.string.increase_label, label)
    Canvas(
        modifier = modifier
            .height(metrics.dp(metrics.touchSizeDp(Tuning.SliderHeightDp)))
            .semantics {
                contentDescription = label
                stateDescription = valueText
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = snappedValue,
                    range = min..max,
                    steps = CustomizationRules.sliderSteps(min, max, step),
                )
                setProgress { target ->
                    currentOnValueChange(CustomizationRules.snap(target, min, max, step))
                    currentOnFinished()
                    true
                }
                val actions = buildList {
                    if (decreased < snappedValue - 0.0001f) {
                        add(
                            CustomAccessibilityAction(decreaseLabel) {
                                currentOnValueChange(decreased)
                                currentOnFinished()
                                true
                            },
                        )
                    }
                    if (increased > snappedValue + 0.0001f) {
                        add(
                            CustomAccessibilityAction(increaseLabel) {
                                currentOnValueChange(increased)
                                currentOnFinished()
                                true
                            },
                        )
                    }
                }
                if (actions.isNotEmpty()) customActions = actions
            }
            .pointerInput(min, max, step, insetPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    var current = valueAt(down.position.x, size.width.toFloat())
                    currentOnValueChange(current)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        val next = valueAt(change.position.x, size.width.toFloat())
                        if (next != current) {
                            current = next
                            currentOnValueChange(next)
                        }
                        change.consume()
                    }
                    currentOnFinished()
                }
            },
    ) {
        val y = size.height / 2f
        val startX = insetPx
        val endX = (size.width - insetPx).coerceAtLeast(startX + 1f)
        val fraction = if (max > min) ((value - min) / (max - min)).coerceIn(0f, 1f) else 0f
        val thumbX = startX + (endX - startX) * fraction
        val radius = trackHeightPx / 2f
        drawRoundRect(
            color = Tuning.SheetSliderTrack,
            topLeft = Offset(startX, y - radius),
            size = Size(endX - startX, trackHeightPx),
            cornerRadius = CornerRadius(radius, radius),
        )
        val activeWidth = (thumbX - startX).coerceAtLeast(0f)
        if (activeWidth > 0f) {
            drawRoundRect(
                color = accent,
                topLeft = Offset(startX, y - radius),
                size = Size(activeWidth, trackHeightPx),
                cornerRadius = CornerRadius(radius, radius),
            )
        }
        drawCircle(
            color = Tuning.TextPrimary,
            radius = thumbRadiusPx,
            center = Offset(thumbX, y),
        )
        drawCircle(
            color = accent,
            radius = thumbRadiusPx * 0.42f,
            center = Offset(thumbX, y),
        )
    }
}

@Composable
private fun AccentColorCard(
    settings: LauncherSettings,
    accent: Color,
    metrics: HomeMetrics,
    onAccentChange: (Int) -> Unit,
) {
    val preset = Tuning.AccentPresets.firstOrNull { it.argb == settings.accentColorArgb }
    val valueLabel = preset?.name ?: String.format(Locale.US, "#%06X", settings.accentColorArgb and 0xFFFFFF)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp)))
            .background(Tuning.SheetCard)
            .padding(
                horizontal = metrics.dp(Tuning.SheetCardHorizontalPaddingDp),
                vertical = metrics.dp(Tuning.SliderCardVerticalPaddingDp),
            ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = axylString(R.string.accent_color),
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                    weight = FontWeight.Medium,
                    color = axylPrimaryText,
                    lineHeightSp = Tuning.SheetRowTitleLineHeightSp,
                ),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueLabel,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetInfoBodyFontSizeSp,
                    weight = FontWeight.SemiBold,
                    color = accent,
                ),
            )
        }
        Spacer(Modifier.height(metrics.dp(10f)))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Tuning.AccentPresets.forEach { option ->
                val color = Color(option.argb)
                val selected = option.argb == settings.accentColorArgb
                val optionDescription = axylString(R.string.accent_option, option.name)
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(metrics.dp(metrics.touchSizeDp(Tuning.SheetAccentSwatchTouchDp)))
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.RadioButton,
                            onClickLabel = axylString(R.string.use_accent, option.name),
                        ) { onAccentChange(option.argb) }
                        .semantics { contentDescription = optionDescription },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(metrics.dp(Tuning.SheetAccentSwatchDp))
                            .clip(CircleShape)
                            .background(color)
                            .then(
                                if (selected) {
                                    Modifier.border(
                                        metrics.dp(Tuning.SheetAccentSwatchBorderDp),
                                        Tuning.TextPrimary,
                                        CircleShape,
                                    )
                                } else {
                                    Modifier.border(
                                        metrics.dp(1f),
                                        Tuning.SheetUnselectedSwatchBorder,
                                        CircleShape,
                                    )
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            CheckGlyph(
                                modifier = Modifier.size(metrics.dp(Tuning.SheetCheckGlyphDp)),
                                color = contentColorOn(color),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FontCard(
    settings: LauncherSettings,
    accent: Color,
    metrics: HomeMetrics,
    onFontChange: (LauncherFont) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp)))
            .background(Tuning.SheetCard)
            .padding(
                horizontal = metrics.dp(Tuning.SheetCardHorizontalPaddingDp),
                vertical = metrics.dp(Tuning.SliderCardVerticalPaddingDp),
            ),
    ) {
        Text(
            text = axylString(R.string.font),
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                weight = FontWeight.Medium,
                color = axylPrimaryText,
                lineHeightSp = Tuning.SheetRowTitleLineHeightSp,
            ),
        )
        Spacer(Modifier.height(metrics.dp(10f)))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(metrics.dp(6f)),
        ) {
            LauncherFont.entries.forEach { font ->
                ChoiceChip(
                    label = font.title,
                    selected = settings.font == font,
                    accent = accent,
                    metrics = metrics,
                    modifier = Modifier.weight(1f),
                    onClick = { onFontChange(font) },
                    fontFamily = font.toFontFamily(),
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleCard(
    title: String,
    subtitle: String?,
    checked: Boolean,
    accent: Color,
    metrics: HomeMetrics,
    onCheckedChange: (Boolean) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val cardShape = RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = metrics.dp(metrics.touchSizeDp(Tuning.SheetRowMinHeightDp)))
            .clip(cardShape)
            .background(Tuning.SheetCard)
            .toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(
                start = metrics.dp(Tuning.SheetCardHorizontalPaddingDp),
                end = metrics.dp(Tuning.SheetRowEndPaddingDp),
                top = metrics.dp(Tuning.SheetSwitchCardVerticalPaddingDp),
                bottom = metrics.dp(Tuning.SheetSwitchCardVerticalPaddingDp),
            ),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                    weight = FontWeight.SemiBold,
                    color = axylPrimaryText,
                    lineHeightSp = Tuning.SheetRowTitleLineHeightSp,
                ),
                maxLines = 1,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(metrics.dp(Tuning.SheetRowSubtitleGapDp)))
                Text(
                    text = subtitle,
                    style = customTextStyle(
                        metrics = metrics,
                        fontSizeSp = Tuning.SheetRowSubtitleFontSizeSp,
                        weight = FontWeight.Normal,
                        color = axylSecondaryText,
                        lineHeightSp = Tuning.SheetRowSubtitleLineHeightSp,
                    ),
                )
            }
        }
        Spacer(Modifier.width(metrics.dp(12f)))
        AxylSwitch(checked = checked, metrics = metrics, accent = accent)
    }
}

@Composable
private fun SettingsChevronCard(
    title: String,
    subtitle: String?,
    metrics: HomeMetrics,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val cardShape = RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = metrics.dp(metrics.touchSizeDp(Tuning.SheetRowMinHeightDp)))
            .clip(cardShape)
            .background(Tuning.SheetCard)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
            ) { onClick() }
            .padding(
                start = metrics.dp(Tuning.SheetCardHorizontalPaddingDp),
                end = metrics.dp(Tuning.SheetRowEndPaddingDp),
                top = metrics.dp(Tuning.SheetSwitchCardVerticalPaddingDp),
                bottom = metrics.dp(Tuning.SheetSwitchCardVerticalPaddingDp),
            ),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                    weight = FontWeight.SemiBold,
                    color = axylPrimaryText,
                    lineHeightSp = Tuning.SheetRowTitleLineHeightSp,
                ),
                maxLines = 1,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(metrics.dp(Tuning.SheetRowSubtitleGapDp)))
                Text(
                    text = subtitle,
                    style = customTextStyle(
                        metrics = metrics,
                        fontSizeSp = Tuning.SheetRowSubtitleFontSizeSp,
                        weight = FontWeight.Normal,
                        color = axylSecondaryText,
                        lineHeightSp = Tuning.SheetRowSubtitleLineHeightSp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(metrics.dp(12f)))
        ChevronGlyph(
            expanded = false,
            modifier = Modifier.size(metrics.dp(Tuning.SheetChevronSizeDp)),
            color = axylPrimaryText,
        )
    }
}

@Composable
private fun SettingsActionCard(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    metrics: HomeMetrics,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val cardShape = RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = metrics.dp(metrics.touchSizeDp(Tuning.SheetRowMinHeightDp)))
            .clip(cardShape)
            .background(Tuning.SheetCard)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
            ) { onClick() }
            .padding(
                start = metrics.dp(Tuning.SheetCardHorizontalPaddingDp),
                end = metrics.dp(Tuning.SheetRowEndPaddingDp),
                top = metrics.dp(Tuning.SheetSwitchCardVerticalPaddingDp),
                bottom = metrics.dp(Tuning.SheetSwitchCardVerticalPaddingDp),
            ),
    ) {
        Box(
            modifier = Modifier.size(metrics.dp(Tuning.SheetIconSizeDp)),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Spacer(Modifier.width(metrics.dp(Tuning.SheetActionGlyphGapDp)))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                    weight = FontWeight.SemiBold,
                    color = axylPrimaryText,
                    lineHeightSp = Tuning.SheetRowTitleLineHeightSp,
                ),
                maxLines = 1,
            )
            Spacer(Modifier.height(metrics.dp(Tuning.SheetRowSubtitleGapDp)))
            Text(
                text = subtitle,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetNoteFontSizeSp,
                    weight = FontWeight.Normal,
                    color = axylSecondaryText,
                    lineHeightSp = Tuning.SheetNoteLineHeightSp,
                ),
            )
        }
    }
}

// ------------------------------------------------------------------ icon packs + hidden apps

@Composable
internal fun IconPackPage(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    iconPacks: List<IconPackInfo>,
    actions: HomeActions,
) {
    val accent = Color(settings.accentColorArgb)
    val packInstalled = iconPacks.any { it.packageName == settings.iconPackPackage }
    val effectiveSelected = if (packInstalled) settings.iconPackPackage else ""
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = metrics.dp(Tuning.SheetSideMarginDp)),
    ) {
        SettingsNote(
            axylString(R.string.icon_pack_note),
            metrics,
        )
        if (settings.iconPackPackage.isNotEmpty() && !packInstalled) {
            Spacer(Modifier.height(metrics.dp(Tuning.SheetSubpageNoteGapDp)))
            SettingsNote(
                axylString(R.string.icon_pack_unavailable),
                metrics,
            )
        }
        SettingsSectionLabel(axylString(R.string.installed_packs_section), metrics)
        SimpleSelectableRow(
            title = axylString(R.string.system_icons),
            subtitle = axylString(R.string.system_icon_subtitle),
            selected = effectiveSelected.isEmpty(),
            accent = accent,
            metrics = metrics,
            onClick = { actions.onIconPackChange("") },
        )
        iconPacks.forEach { pack ->
            SettingsCardGap(metrics)
            SimpleSelectableRow(
                title = pack.label,
                subtitle = pack.packageName,
                selected = effectiveSelected == pack.packageName,
                accent = accent,
                metrics = metrics,
                onClick = { actions.onIconPackChange(pack.packageName) },
            )
        }
        if (iconPacks.isEmpty()) {
            Spacer(Modifier.height(metrics.dp(12f)))
            SettingsEmptyCard(
                title = axylString(R.string.no_icon_packs_title),
                body = axylString(R.string.no_icon_packs_body),
                metrics = metrics,
            )
        }
        Spacer(Modifier.height(metrics.dp(Tuning.SheetGroupGapDp)))
    }
}

@Composable
private fun SimpleSelectableRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    metrics: HomeMetrics,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp))
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = metrics.dp(metrics.touchSizeDp(Tuning.SheetRowMinHeightDp)))
            .clip(shape)
            .background(Tuning.SheetCard)
            .then(
                if (selected) {
                    Modifier.border(metrics.dp(Tuning.SheetSelectedBorderDp), accent, shape)
                } else {
                    Modifier
                },
            )
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(
                start = metrics.dp(Tuning.SheetCardHorizontalPaddingDp),
                end = metrics.dp(Tuning.SheetRowEndPaddingDp),
                top = metrics.dp(Tuning.SheetSwitchCardVerticalPaddingDp),
                bottom = metrics.dp(Tuning.SheetSwitchCardVerticalPaddingDp),
            ),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                    weight = FontWeight.SemiBold,
                    color = axylPrimaryText,
                    lineHeightSp = Tuning.SheetRowTitleLineHeightSp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetNoteFontSizeSp,
                    weight = FontWeight.Normal,
                    color = axylSecondaryText,
                    lineHeightSp = Tuning.SheetNoteLineHeightSp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(metrics.dp(12f)))
        SelectionMark(selected = selected, accent = accent, metrics = metrics)
    }
}

@Composable
internal fun IconShapePage(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    actions: HomeActions,
) {
    val accent = Color(settings.accentColorArgb)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = metrics.dp(Tuning.SheetSideMarginDp)),
    ) {
        SettingsNote(
            axylString(R.string.icon_shape_note),
            metrics,
        )
        SettingsSectionLabel(axylString(R.string.icon_shape_section), metrics)
        IconShape.entries.forEachIndexed { index, shape ->
            SimpleSelectableRow(
                title = iconShapeTitle(shape),
                subtitle = iconShapeSubtitle(shape),
                selected = settings.iconShape == shape,
                accent = accent,
                metrics = metrics,
                onClick = { actions.onIconShapeChange(shape) },
            )
            if (index != IconShape.entries.lastIndex) SettingsCardGap(metrics)
        }
        Spacer(Modifier.height(metrics.dp(Tuning.SheetGroupGapDp)))
        SettingsToggleCard(
            title = axylString(R.string.tinted_icons),
            subtitle = axylString(R.string.tinted_icons_shape_subtitle),
            checked = settings.tintedIcons,
            accent = accent,
            metrics = metrics,
            onCheckedChange = actions.onTintedIconsChange,
        )
        Spacer(Modifier.height(metrics.dp(Tuning.SheetGroupGapDp)))
    }
}

@Composable
private fun iconShapeSubtitle(shape: IconShape): String = when (shape) {
    IconShape.System -> axylString(R.string.shape_system_subtitle)
    IconShape.RoundedSquare -> axylString(R.string.shape_rounded_square_subtitle)
    IconShape.Squircle -> axylString(R.string.shape_squircle_subtitle)
    IconShape.Circle -> axylString(R.string.shape_circle_subtitle)
}

@Composable
private fun iconShapeTitle(shape: IconShape): String = when (shape) {
    IconShape.System -> axylString(R.string.shape_system_title)
    IconShape.RoundedSquare -> axylString(R.string.shape_rounded_square_title)
    IconShape.Squircle -> axylString(R.string.shape_squircle_title)
    IconShape.Circle -> axylString(R.string.shape_circle_title)
}

@Composable
internal fun HiddenAppsPage(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    hiddenApps: List<AppEntry>,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    actions: HomeActions,
) {
    val accent = Color(settings.accentColorArgb)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = metrics.dp(Tuning.SheetSideMarginDp)),
    ) {
        SettingsNote(
            axylString(R.string.hidden_apps_note),
            metrics,
        )
        SettingsSectionLabel(axylString(R.string.hidden_apps_section, hiddenApps.size), metrics)
        if (hiddenApps.isEmpty()) {
            SettingsEmptyCard(
                title = axylString(R.string.no_hidden_apps_title),
                body = axylString(R.string.no_hidden_apps_body),
                metrics = metrics,
            )
        } else {
            hiddenApps.forEach { app ->
                androidx.compose.runtime.key(app.key) {
                    val icon = remember(app.key, iconVersion) { iconFor(app.key) }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = metrics.dp(metrics.touchSizeDp(Tuning.FavoriteEditorAddRowHeightDp)))
                            .clip(RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp)))
                            .background(Tuning.SheetCard)
                            .padding(
                                start = metrics.dp(Tuning.FavoriteEditorCardPaddingDp),
                                end = metrics.dp(12f),
                            ),
                    ) {
                        AppIcon(
                            bitmap = icon,
                            size = metrics.dp(Tuning.FavoriteEditorIconSizeDp),
                            masked = settings.iconShape != IconShape.System,
                        )
                        Spacer(Modifier.width(metrics.dp(Tuning.FavoriteEditorIconGapDp)))
                        Text(
                            text = app.label,
                            style = customTextStyle(
                                metrics = metrics,
                                fontSizeSp = Tuning.FavoriteEditorLabelFontSizeSp,
                                weight = FontWeight.Medium,
                                color = axylPrimaryText,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(metrics.dp(8f)))
                        val interactionSource = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .height(metrics.dp(metrics.touchSizeDp(34f)))
                                .clip(RoundedCornerShape(metrics.dp(Tuning.SheetChipCornerDp)))
                                .background(accent)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Button,
                                    onClickLabel = axylString(R.string.unhide_app, app.label),
                                ) { actions.onUnhideApp(app.key) }
                                .padding(horizontal = metrics.dp(14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = axylString(R.string.unhide),
                                style = customTextStyle(
                                    metrics = metrics,
                                    fontSizeSp = Tuning.SheetSectionLabelFontSizeSp,
                                    weight = FontWeight.SemiBold,
                                    color = contentColorOn(accent),
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                    SettingsCardGap(metrics)
                }
            }
        }
        Spacer(Modifier.height(metrics.dp(Tuning.SheetGroupGapDp)))
    }
}
