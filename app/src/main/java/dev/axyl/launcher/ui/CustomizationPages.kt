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
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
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
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.apps.IconPackInfo
import dev.axyl.launcher.data.ClockHourFormat
import dev.axyl.launcher.data.ClockStyle
import dev.axyl.launcher.data.CustomizationRules
import dev.axyl.launcher.data.IconShape
import dev.axyl.launcher.data.LauncherFont
import dev.axyl.launcher.data.LauncherSettings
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
            color = Tuning.SheetTextSecondary,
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
            color = Tuning.SheetTextSecondary,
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
                color = Tuning.SheetText,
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
                color = Tuning.SheetTextSecondary,
                lineHeightSp = Tuning.SheetInfoBodyLineHeightSp,
            ),
        )
    }
}

@Composable
internal fun SettingsCardGap(metrics: HomeMetrics) {
    Spacer(Modifier.height(metrics.dp(Tuning.SheetCardVerticalGapDp)))
}

// ------------------------------------------------------------------ clock style page

@Composable
internal fun ClockStylePage(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    previewTime: String,
    actions: HomeActions,
) {
    val accent = Color(settings.accentColorArgb)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = metrics.dp(Tuning.SheetSideMarginDp)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(metrics.dp(Tuning.ClockPreviewHeightDp))
                .clip(RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp)))
                .background(Tuning.SheetCard)
                .padding(horizontal = metrics.dp(Tuning.ClockPreviewHorizontalPaddingDp)),
            contentAlignment = Alignment.CenterStart,
        ) {
            ClockSampleText(
                text = previewTime,
                style = settings.clockStyle,
                metrics = metrics,
                color = Tuning.SheetText,
                fontSizeSp = Tuning.ClockPreviewFontSizeSp,
            )
        }
        Spacer(Modifier.height(metrics.dp(Tuning.SheetSubpageNoteGapDp)))
        SettingsNote("Pick a clock style for the Home clock. Changes apply immediately.", metrics)

        SettingsSectionLabel("CLOCK STYLE", metrics)
        ClockStyle.entries.forEachIndexed { index, style ->
            val selected = settings.clockStyle == style
            ClockStyleOptionRow(
                style = style,
                selected = selected,
                previewTime = previewTime,
                metrics = metrics,
                accent = accent,
                onClick = { actions.onClockStyleChange(style) },
            )
            if (index != ClockStyle.entries.lastIndex) SettingsCardGap(metrics)
        }

        SettingsSectionLabel("TIME FORMAT", metrics)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp)))
                .background(Tuning.SheetCard)
                .padding(metrics.dp(12f)),
            horizontalArrangement = Arrangement.spacedBy(metrics.dp(Tuning.SheetChipGapDp)),
        ) {
            ClockHourFormat.entries.forEach { format ->
                ChoiceChip(
                    label = format.title,
                    selected = settings.clockHourFormat == format,
                    accent = accent,
                    metrics = metrics,
                    modifier = Modifier.weight(1f),
                    onClick = { actions.onClockHourFormatChange(format) },
                )
            }
        }
        Spacer(Modifier.height(metrics.dp(10f)))
        SettingsNote(
            "System follows the device 12/24-hour setting. 12-hour hides the leading zero; both formats omit AM/PM.",
            metrics,
        )
        Spacer(Modifier.height(metrics.dp(Tuning.SheetGroupGapDp)))
    }
}

@Composable
private fun ClockStyleOptionRow(
    style: ClockStyle,
    selected: Boolean,
    previewTime: String,
    metrics: HomeMetrics,
    accent: Color,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp))
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(metrics.dp(metrics.touchSizeDp(Tuning.SheetStyleRowHeightDp)))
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
            .padding(start = metrics.dp(16f), end = metrics.dp(12f)),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = style.title,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                    weight = FontWeight.SemiBold,
                    color = Tuning.SheetText,
                    lineHeightSp = Tuning.SheetRowTitleLineHeightSp,
                ),
                maxLines = 1,
            )
            Text(
                text = style.subtitle,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetNoteFontSizeSp,
                    weight = FontWeight.Normal,
                    color = Tuning.SheetTextSecondary,
                    lineHeightSp = Tuning.SheetNoteLineHeightSp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(metrics.dp(Tuning.SheetStyleTextGapDp)))
        ClockSampleText(
            text = previewTime,
            style = style,
            metrics = metrics,
            color = Tuning.SheetText,
            fontSizeSp = Tuning.ClockRowPreviewFontSizeSp,
        )
        Spacer(Modifier.width(metrics.dp(Tuning.SheetStyleTextGapDp)))
        SelectionMark(selected = selected, accent = accent, metrics = metrics)
    }
}

@Composable
private fun ClockSampleText(
    text: String,
    style: ClockStyle,
    metrics: HomeMetrics,
    color: Color,
    fontSizeSp: Float,
) {
    val spec = clockStyleSpec(style)
    val ratio = fontSizeSp / spec.fontSizeSp
    Text(
        text = text,
        style = TextStyle(
            color = color,
            fontFamily = metrics.fontFamily,
            fontSize = metrics.sp(fontSizeSp),
            fontWeight = spec.weight,
            letterSpacing = metrics.sp(spec.letterSpacingSp * ratio),
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        ),
        maxLines = 1,
        softWrap = false,
    )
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
                color = if (selected) contentColorOn(accent) else Tuning.SheetText,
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
    allApps: List<AppEntry>,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    actions: HomeActions,
    onAppLongPress: (AppEntry) -> Unit,
) {
    val accent = Color(settings.accentColorArgb)
    val view = LocalView.current
    val density = LocalDensity.current
    val pitchPx = with(density) {
        metrics.dp(
            metrics.touchSizeDp(Tuning.FavoriteEditorRowHeightDp) + Tuning.FavoriteEditorRowGapDp,
        ).toPx()
    }

    val appsByKey = remember(allApps) { allApps.associateBy { it.key } }
    val favoriteApps = remember(settings.favorites, appsByKey) {
        settings.favorites.mapNotNull { appsByKey[it] }
    }
    val favoriteKeySet = remember(settings.favorites) { settings.favorites.toSet() }
    val candidateApps = remember(allApps, favoriteKeySet) { allApps.filter { it.key !in favoriteKeySet } }

    var order by remember { mutableStateOf(favoriteApps.map { it.key }) }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragDelta by remember { mutableFloatStateOf(0f) }
    var dragMoved by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    // Resync from persisted state only when the persisted favorites actually change.
    LaunchedEffect(favoriteApps) {
        if (draggingKey == null) order = favoriteApps.map { it.key }
    }

    fun commit(newOrder: List<String>) {
        order = newOrder
        actions.onFavoritesChange(newOrder)
    }

    fun removeFavorite(key: String) {
        if (key in order) commit(order - key)
    }

    fun moveFavorite(key: String, delta: Int) {
        val moved = CustomizationRules.moveFavorite(order, key, delta)
        if (moved == order) return
        val newIndex = moved.indexOf(key)
        commit(moved)
        val label = appsByKey[key]?.label ?: key
        view.announceForAccessibility("Moved $label to position ${newIndex + 1} of ${moved.size}")
    }

    fun addFavorite(key: String) {
        if (key !in order) {
            commit(order + key)
            query = ""
        }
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
            actions.onFavoritesChange(order)
        }
    }

    fun onDragCancel(key: String) {
        if (draggingKey == key) {
            draggingKey = null
            dragDelta = 0f
            if (dragMoved) {
                dragMoved = false
                actions.onFavoritesChange(order)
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
            "Drag the handle to reorder, tap × to remove, and long-press an app for Rename, Hide, App info or Uninstall.",
            metrics,
        )

        SettingsSectionLabel("FAVORITES (${order.size})", metrics)
        if (order.isEmpty()) {
            SettingsEmptyCard(
                title = "No Favorites yet",
                body = "Add apps from the list below. They appear in this exact order under the clock on Home.",
                metrics = metrics,
            )
        } else {
            Column {
                order.forEachIndexed { position, key ->
                    val app = appsByKey[key] ?: return@forEachIndexed
                    androidx.compose.runtime.key(app.key) {
                        val icon = remember(app.key, iconVersion) { iconFor(app.key) }
                        FavoriteEditorRow(
                            app = app,
                            icon = icon,
                            metrics = metrics,
                            accent = accent,
                            iconsMasked = settings.iconShape != IconShape.System,
                            position = position,
                            total = order.size,
                            dragging = draggingKey == app.key,
                            dragDelta = dragDelta,
                            onRemove = { removeFavorite(app.key) },
                            onLongPress = { onAppLongPress(app) },
                            onMoveUp = { moveFavorite(app.key, -1) },
                            onMoveDown = { moveFavorite(app.key, 1) },
                            onDragStart = { onDragStart(app.key) },
                            onDrag = { dy -> onDrag(app.key, dy) },
                            onDragEnd = { onDragEnd(app.key) },
                            onDragCancel = { onDragCancel(app.key) },
                        )
                    }
                }
            }
        }

        SettingsSectionLabel("ADD APPS", metrics)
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
                    text = "Search apps",
                    style = customTextStyle(
                        metrics = metrics,
                        fontSizeSp = Tuning.FavoriteEditorSearchFontSizeSp,
                        weight = FontWeight.Normal,
                        color = Tuning.SheetTextSecondary,
                    ),
                    modifier = Modifier.padding(
                        horizontal = metrics.dp(Tuning.FavoriteEditorSearchHorizontalPaddingDp),
                    ),
                )
            }
            BasicTextField(
                value = query,
                onValueChange = { query = it.take(Tuning.ContextMenuRenameMaxLength) },
                singleLine = true,
                textStyle = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.FavoriteEditorSearchFontSizeSp,
                    weight = FontWeight.Medium,
                    color = Tuning.SheetText,
                ),
                cursorBrush = SolidColor(accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = metrics.dp(Tuning.FavoriteEditorSearchHorizontalPaddingDp)),
            )
        }
        Spacer(Modifier.height(metrics.dp(Tuning.FavoriteEditorRowGapDp + 2f)))

        if (candidateApps.isEmpty()) {
            SettingsEmptyCard(
                title = "All Apps Added",
                body = "Every visible app is already in Favorites. Hidden apps stay out of the list until you unhide them.",
                metrics = metrics,
            )
        } else if (filteredCandidates.isEmpty()) {
            SettingsEmptyCard(
                title = "No Matches",
                body = "No app matches \"${query.trim()}\". Try a different name.",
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
                            iconsMasked = settings.iconShape != IconShape.System,
                            onAdd = { addFavorite(app.key) },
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
private fun FavoriteEditorRow(
    app: AppEntry,
    icon: ImageBitmap?,
    metrics: HomeMetrics,
    accent: Color,
    iconsMasked: Boolean,
    position: Int,
    total: Int,
    dragging: Boolean,
    dragDelta: Float,
    onRemove: () -> Unit,
    onLongPress: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    val rowHeight = metrics.touchSizeDp(Tuning.FavoriteEditorRowHeightDp)
    val rowPitch = rowHeight + Tuning.FavoriteEditorRowGapDp
    val rowShape = RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp))
    val removeInteraction = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnMoveUp by rememberUpdatedState(onMoveUp)
    val currentOnMoveDown by rememberUpdatedState(onMoveDown)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    val moveActions = buildList {
        if (position > 0) {
            add(
                CustomAccessibilityAction("Move up") {
                    currentOnMoveUp()
                    true
                },
            )
        }
        if (position < total - 1) {
            add(
                CustomAccessibilityAction("Move down") {
                    currentOnMoveDown()
                    true
                },
            )
        }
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
                    .pointerInput(app.key) {
                        detectTapGestures(
                            onLongPress = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                currentOnLongPress()
                            },
                        )
                    }
                    .semantics(mergeDescendants = true) {
                        stateDescription = "Item ${position + 1} of $total"
                        onLongClick(label = "App options for ${app.label}") {
                            currentOnLongPress()
                            true
                        }
                        customActions = moveActions
                    }
                    .padding(
                        start = metrics.dp(Tuning.FavoriteEditorCardPaddingDp),
                        end = metrics.dp(4f),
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
                        color = Tuning.SheetText,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Box(
                modifier = Modifier
                    .size(metrics.dp(metrics.touchSizeDp(Tuning.FavoriteEditorActionSizeDp)))
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = removeInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "Remove ${app.label} from Favorites",
                    ) { onRemove() }
                    .semantics { contentDescription = "Remove ${app.label} from Favorites" },
                contentAlignment = Alignment.Center,
            ) {
                CloseGlyph(
                    modifier = Modifier.size(metrics.dp(Tuning.FavoriteEditorRemoveGlyphSizeDp)),
                    color = Tuning.SheetTextSecondary,
                )
            }
            Box(
                modifier = Modifier
                    .width(metrics.dp(metrics.touchSizeDp(Tuning.FavoriteEditorHandleWidthDp)))
                    .fillMaxHeight()
                    .pointerInput(app.key, metrics.scale) {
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
                        contentDescription = "Reorder ${app.label}"
                        stateDescription = "Item ${position + 1} of $total"
                        customActions = moveActions
                    },
                contentAlignment = Alignment.Center,
            ) {
                DragHandleGlyph(
                    modifier = Modifier.size(metrics.dp(Tuning.FavoriteEditorGlyphSizeDp)),
                    color = if (dragging) accent else Tuning.SheetTextSecondary,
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
                onClickLabel = "Add ${app.label} to Favorites",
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
                color = Tuning.SheetText,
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
) {
    val accent = Color(settings.accentColorArgb)
    val selectedPackLabel = iconPacks.firstOrNull { it.packageName == settings.iconPackPackage }?.label
        ?: if (settings.iconPackPackage.isEmpty()) "System icons" else "System icons (selected pack unavailable)"
SettingsNote("All options apply live and persist across restarts.", metrics)

SettingsSectionLabel("LAYOUT", metrics)
SliderSettingCard(
    title = "Icon size",
    value = settings.iconSizeDp,
    valueRange = Tuning.IconSizeMinDp..Tuning.IconSizeMaxDp,
    step = Tuning.SliderStepDp,
    accent = accent,
    metrics = metrics,
    formatValue = { "${formatDecimal(it, 0)} dp" },
    onValueChange = actions.onIconSizeChange,
)
SettingsCardGap(metrics)
SliderSettingCard(
    title = "Row spacing",
    value = settings.rowSpacingDp,
    valueRange = Tuning.RowSpacingMinDp..Tuning.RowSpacingMaxDp,
    step = Tuning.SliderRowSpacingStepDp,
    accent = accent,
    metrics = metrics,
    formatValue = { "${formatDecimal(it, 1)} dp" },
    onValueChange = actions.onRowSpacingChange,
)
SettingsCardGap(metrics)
SliderSettingCard(
    title = "Label size",
    value = settings.labelSizeSp,
    valueRange = Tuning.LabelSizeMinSp..Tuning.LabelSizeMaxSp,
    step = Tuning.SliderStepSp,
    accent = accent,
    metrics = metrics,
    formatValue = { "${formatDecimal(it, 1)} sp" },
    onValueChange = actions.onLabelSizeChange,
)
SettingsCardGap(metrics)
AccentColorCard(settings = settings, accent = accent, metrics = metrics, onAccentChange = actions.onAccentColorChange)
SettingsCardGap(metrics)
FontCard(settings = settings, accent = accent, metrics = metrics, onFontChange = actions.onFontChange)
SettingsCardGap(metrics)
SettingsChevronCard(
    title = "Icon pack",
    subtitle = selectedPackLabel,
    metrics = metrics,
    onClick = onOpenIconPack,
)

SettingsSectionLabel("APPEARANCE", metrics)
SettingsChevronCard(
    title = "Icon shape",
    subtitle = settings.iconShape.title,
    metrics = metrics,
    onClick = onOpenIconShape,
)
SettingsCardGap(metrics)
SettingsToggleCard(
    title = "Tinted icons",
    subtitle = "Tint monochrome icon layers with the accent color",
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
SettingsSectionLabel("GESTURES", metrics)
SliderSettingCard(
    title = "Wave amplitude",
    value = settings.waveAmplitudeDp,
    valueRange = Tuning.WaveAmplitudeMinSettingDp..Tuning.WaveAmplitudeMaxSettingDp,
    step = Tuning.SliderStepDp,
    accent = accent,
    metrics = metrics,
    formatValue = { "${formatDecimal(it, 0)} dp" },
    onValueChange = actions.onWaveAmplitudeChange,
)
SettingsCardGap(metrics)
SliderSettingCard(
    title = "Wave width",
    value = settings.waveWidthDp,
    valueRange = Tuning.WaveWidthMinDp..Tuning.WaveWidthMaxDp,
    step = Tuning.SliderStepDp,
    accent = accent,
    metrics = metrics,
    formatValue = { "${formatDecimal(it, 0)} dp" },
    onValueChange = actions.onWaveWidthChange,
)
SettingsCardGap(metrics)
SettingsToggleCard(
    title = "Haptics",
    subtitle = "Vibrate on letter changes and long presses",
    checked = settings.hapticsEnabled,
    accent = accent,
    metrics = metrics,
    onCheckedChange = actions.onHapticsChange,
)
SettingsCardGap(metrics)
SettingsToggleCard(
    title = "Left-handed mode",
    subtitle = "Mirror the home screen layout",
    checked = settings.leftHanded,
    accent = accent,
    metrics = metrics,
    onCheckedChange = actions.onLeftHandedChange,
)
SettingsCardGap(metrics)
SettingsToggleCard(
    title = "Double-tap to lock",
    subtitle = "Double-tap the Home background to turn off the screen",
    checked = settings.doubleTapToLock,
    accent = accent,
    metrics = metrics,
    onCheckedChange = actions.onDoubleTapToLockChange,
)

SettingsSectionLabel("APPS", metrics)
SettingsToggleCard(
    title = "Lock Hidden Apps",
    subtitle = "Require screen lock to open hidden apps",
    checked = settings.lockHiddenApps,
    accent = accent,
    metrics = metrics,
    onCheckedChange = actions.onLockHiddenAppsChange,
)
SettingsCardGap(metrics)
SettingsChevronCard(
    title = "Hidden apps",
    subtitle = if (hiddenApps.isEmpty()) "No hidden apps" else "${hiddenApps.size} hidden",
    metrics = metrics,
    onClick = onOpenHiddenApps,
)

SettingsSectionLabel("BACKUP", metrics)
SettingsActionCard(
    title = "Export settings",
    subtitle = "Save all preferences and Favorites to a JSON file",
    icon = { ExportGlyph(Modifier.fillMaxSize(), accent) },
    metrics = metrics,
    onClick = actions.onExportSettings,
)
SettingsCardGap(metrics)
SettingsActionCard(
    title = "Import settings",
    subtitle = "Restore preferences from a JSON backup",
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
                    color = Tuning.SheetText,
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
private fun AxylSlider(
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
                            CustomAccessibilityAction("Decrease $label") {
                                currentOnValueChange(decreased)
                                currentOnFinished()
                                true
                            },
                        )
                    }
                    if (increased > snappedValue + 0.0001f) {
                        add(
                            CustomAccessibilityAction("Increase $label") {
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
                text = "Accent color",
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                    weight = FontWeight.Medium,
                    color = Tuning.SheetText,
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
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(metrics.dp(metrics.touchSizeDp(Tuning.SheetAccentSwatchTouchDp)))
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.RadioButton,
                            onClickLabel = "Use ${option.name} accent",
                        ) { onAccentChange(option.argb) }
                        .semantics { contentDescription = "${option.name} accent" },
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
            text = "Font",
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                weight = FontWeight.Medium,
                color = Tuning.SheetText,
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
                    color = Tuning.SheetText,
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
                        color = Tuning.SheetTextSecondary,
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
                    color = Tuning.SheetText,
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
                        color = Tuning.SheetTextSecondary,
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
            color = Tuning.SheetText,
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
                    color = Tuning.SheetText,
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
                    color = Tuning.SheetTextSecondary,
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
            "Icon packs with an ADW-style appfilter.xml replace matching app icons. Apps not in the pack keep their system icon.",
            metrics,
        )
        if (settings.iconPackPackage.isNotEmpty() && !packInstalled) {
            Spacer(Modifier.height(metrics.dp(Tuning.SheetSubpageNoteGapDp)))
            SettingsNote(
                "The previously selected pack is no longer installed, so system icons are in use.",
                metrics,
            )
        }
        SettingsSectionLabel("INSTALLED PACKS", metrics)
        SimpleSelectableRow(
            title = "System icons",
            subtitle = "Default Android app icons",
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
                title = "No icon packs installed",
                body = "Install any ADW/Nova/GO-compatible icon pack; it will appear here and can be applied immediately.",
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
                    color = Tuning.SheetText,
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
                    color = Tuning.SheetTextSecondary,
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
            "Choose the mask applied to app icons across Home, search, menus and lists. System keeps each icon's original rendering.",
            metrics,
        )
        SettingsSectionLabel("ICON SHAPE", metrics)
        IconShape.entries.forEachIndexed { index, shape ->
            SimpleSelectableRow(
                title = shape.title,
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
            title = "Tinted icons",
            subtitle = "Use the API 33 monochrome layer tinted with the accent color; icons without one keep their normal icon.",
            checked = settings.tintedIcons,
            accent = accent,
            metrics = metrics,
            onCheckedChange = actions.onTintedIconsChange,
        )
        Spacer(Modifier.height(metrics.dp(Tuning.SheetGroupGapDp)))
    }
}

private fun iconShapeSubtitle(shape: IconShape): String = when (shape) {
    IconShape.System -> "Keep each app's original icon shape"
    IconShape.RoundedSquare -> "Soft rounded corners"
    IconShape.Squircle -> "Continuous rounded square"
    IconShape.Circle -> "Circular mask"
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
            "Hidden apps are removed from Favorites, A-Z sections and search until you unhide them here.",
            metrics,
        )
        SettingsSectionLabel("HIDDEN APPS (${hiddenApps.size})", metrics)
        if (hiddenApps.isEmpty()) {
            SettingsEmptyCard(
                title = "No hidden apps",
                body = "Long-press an app on Home or in a letter list, then choose Hide. It will be listed here.",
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
                                color = Tuning.SheetText,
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
                                    onClickLabel = "Unhide ${app.label}",
                                ) { actions.onUnhideApp(app.key) }
                                .padding(horizontal = metrics.dp(14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Unhide",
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
