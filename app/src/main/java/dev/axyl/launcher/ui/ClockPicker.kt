package dev.axyl.launcher.ui

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.clock.ClockTimeState
import dev.axyl.launcher.data.ClockAlignment
import dev.axyl.launcher.data.ClockHourFormat
import dev.axyl.launcher.data.ClockPreferenceRules
import dev.axyl.launcher.data.ClockPreferences
import dev.axyl.launcher.ui.clock.ClockInteractions
import dev.axyl.launcher.ui.clock.ClockStyle
import dev.axyl.launcher.ui.clock.ClockStyleRegistry
import dev.axyl.launcher.ui.clock.ClockTokenInput
import dev.axyl.launcher.ui.clock.ClockViewport
import dev.axyl.launcher.ui.clock.LocalClockInteractions
import dev.axyl.launcher.ui.clock.LocalClockRuntime
import dev.axyl.launcher.ui.clock.LocalClockViewport
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Bottom-sheet clock picker. Its window is transparent so every live preview sits directly over
 * the real wallpaper while the Home clock itself is hidden. Swiping snaps between styles; tapping
 * the focused preview confirms with haptics, persists, dismisses, and crossfades Home's clock.
 */
@Composable
internal fun ClockPicker(
    open: Boolean,
    metrics: HomeMetrics,
    accent: Color,
    hapticsEnabled: Boolean,
    onSelectStyle: (String) -> Unit,
    onHourFormatChange: (ClockHourFormat) -> Unit,
    onShowDateChange: (Boolean) -> Unit,
    onSizeChange: (Float) -> Unit,
    onAlignmentChange: (ClockAlignment) -> Unit,
    onDismissRequest: () -> Unit,
) {
    if (!open) return
    val runtime = LocalClockRuntime.current
    val time by runtime.timeSource.state.collectAsStateWithLifecycle()
    val preferences by runtime.preferences.collectAsStateWithLifecycle()
    val styles = ClockStyleRegistry.visible
    val pagerState = rememberPagerState(
        initialPage = ClockStyleRegistry.indexOfVisible(preferences.styleId),
        pageCount = { styles.size },
    )
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val entered = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        entered.animateTo(0f, animationSpec = tween(durationMillis = 280, easing = Tuning.SheetOpenEasing))
    }
    LaunchedEffect(pagerState, hapticsEnabled) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                if (page != ClockStyleRegistry.indexOfVisible(preferences.styleId) && hapticsEnabled) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
            }
    }

    fun applyStyle(style: ClockStyle) {
        if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onSelectStyle(style.id)
        onDismissRequest()
    }

    BackHandler(onBack = onDismissRequest)

    AxylTransparentModalDialog(
        paneTitle = "Clock style",
        onDismissRequest = onDismissRequest,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = 1f - entered.value
                    translationY = entered.value * 36.dp.toPx()
                },
        ) {
            if (metrics.landscape) {
                LandscapeClockPickerLayout(
                    metrics = metrics,
                    accent = accent,
                    preferences = preferences,
                    time = time,
                    pagerState = pagerState,
                    styles = styles,
                    onSelectStyle = { style ->
                        val focused = styles[pagerState.currentPage]
                        if (style.id == focused.id) applyStyle(style)
                        else scope.launch { pagerState.animateScrollToPage(styles.indexOf(style)) }
                    },
                    onHourFormatChange = onHourFormatChange,
                    onShowDateChange = onShowDateChange,
                    onSizeChange = onSizeChange,
                    onAlignmentChange = onAlignmentChange,
                    onDone = onDismissRequest,
                )
            } else {
                PortraitClockPickerLayout(
                    metrics = metrics,
                    accent = accent,
                    preferences = preferences,
                    time = time,
                    pagerState = pagerState,
                    styles = styles,
                    onSelectStyle = { style ->
                        val focused = styles[pagerState.currentPage]
                        if (style.id == focused.id) applyStyle(style)
                        else scope.launch { pagerState.animateScrollToPage(styles.indexOf(style)) }
                    },
                    onHourFormatChange = onHourFormatChange,
                    onShowDateChange = onShowDateChange,
                    onSizeChange = onSizeChange,
                    onAlignmentChange = onAlignmentChange,
                    onDone = onDismissRequest,
                )
            }
        }
    }
}

@Composable
private fun PortraitClockPickerLayout(
    metrics: HomeMetrics,
    accent: Color,
    preferences: ClockPreferences,
    time: ClockTimeState,
    pagerState: androidx.compose.foundation.pager.PagerState,
    styles: List<ClockStyle>,
    onSelectStyle: (ClockStyle) -> Unit,
    onHourFormatChange: (ClockHourFormat) -> Unit,
    onShowDateChange: (Boolean) -> Unit,
    onSizeChange: (Float) -> Unit,
    onAlignmentChange: (ClockAlignment) -> Unit,
    onDone: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panelMaxHeight = maxHeight * 0.60f
        Column(Modifier.fillMaxSize()) {
            ClockPreviewArea(
                metrics = metrics,
                accent = accent,
                preferences = preferences,
                time = time,
                pagerState = pagerState,
                styles = styles,
                onSelectStyle = onSelectStyle,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                        ),
                    ),
            )
            ClockPickerPanel(
                metrics = metrics,
                accent = accent,
                preferences = preferences,
                onHourFormatChange = onHourFormatChange,
                onShowDateChange = onShowDateChange,
                onSizeChange = onSizeChange,
                onAlignmentChange = onAlignmentChange,
                onDone = onDone,
                focusedStyle = styles[pagerState.currentPage.coerceIn(0, styles.lastIndex)],
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = panelMaxHeight),
                landscape = false,
            )
        }
    }
}

@Composable
private fun LandscapeClockPickerLayout(
    metrics: HomeMetrics,
    accent: Color,
    preferences: ClockPreferences,
    time: ClockTimeState,
    pagerState: androidx.compose.foundation.pager.PagerState,
    styles: List<ClockStyle>,
    onSelectStyle: (ClockStyle) -> Unit,
    onHourFormatChange: (ClockHourFormat) -> Unit,
    onShowDateChange: (Boolean) -> Unit,
    onSizeChange: (Float) -> Unit,
    onAlignmentChange: (ClockAlignment) -> Unit,
    onDone: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ClockPreviewArea(
            metrics = metrics,
            accent = accent,
            preferences = preferences,
            time = time,
            pagerState = pagerState,
            styles = styles,
            onSelectStyle = onSelectStyle,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        ClockPickerPanel(
            metrics = metrics,
            accent = accent,
            preferences = preferences,
            onHourFormatChange = onHourFormatChange,
            onShowDateChange = onShowDateChange,
            onSizeChange = onSizeChange,
            onAlignmentChange = onAlignmentChange,
            onDone = onDone,
            focusedStyle = styles[pagerState.currentPage.coerceIn(0, styles.lastIndex)],
            modifier = Modifier
                .width(metrics.dp(Tuning.ClockPickerLandscapeControlsWidthDp))
                .fillMaxHeight(),
            landscape = true,
        )
    }
}

@Composable
private fun ClockPreviewArea(
    metrics: HomeMetrics,
    accent: Color,
    preferences: ClockPreferences,
    time: ClockTimeState,
    pagerState: androidx.compose.foundation.pager.PagerState,
    styles: List<ClockStyle>,
    onSelectStyle: (ClockStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val horizontalMargin = metrics.dp(ClockPickerSideMarginDp)
        val availableWidth = maxWidth
        val cardWidth = minOf(
            metrics.dp(Tuning.ClockPickerPreviewMaxWidthDp),
            availableWidth - horizontalMargin * 2,
        ).coerceAtLeast(metrics.dp(180f))
        val cardHeight = metrics.dp(Tuning.ClockPickerPreviewMaxHeightDp - 55f)
        val cardWidthDesign = (cardWidth.value / metrics.scale.coerceAtLeast(0.01f)).coerceAtLeast(180f)
        val sidePadding = ((availableWidth - cardWidth) / 2f).coerceAtLeast(0.dp)
        val gap = metrics.dp(Tuning.ClockPickerPageGapDp)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = metrics.dp(6f)),
            pageSize = PageSize.Fixed(cardWidth),
            pageSpacing = gap,
            contentPadding = PaddingValues(horizontal = sidePadding),
            verticalAlignment = Alignment.Top,
        ) { page ->
            val style = styles[page]
            val pageOffset = abs(
                (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction,
            ).coerceIn(0f, 1f)
            val focused = pageOffset < 0.5f
            val near = (1f - pageOffset).coerceIn(0f, 1f)
            val alpha = 0.5f + 0.5f * near
            val scale = 0.93f + 0.07f * near
            Column(
                modifier = Modifier
                    .width(cardWidth)
                    .graphicsLayer {
                        this.alpha = alpha
                        scaleX = scale
                        scaleY = scale
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                key(style.id) {
                    PreviewCard(
                        style = style,
                        time = time,
                        preferences = preferences,
                        metrics = metrics,
                        accent = accent,
                        width = cardWidth,
                        height = cardHeight,
                        cardWidthDesign = cardWidthDesign,
                        focused = focused,
                        onClick = { onSelectStyle(style) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewCard(
    style: ClockStyle,
    time: ClockTimeState,
    preferences: ClockPreferences,
    metrics: HomeMetrics,
    accent: Color,
    width: Dp,
    height: Dp,
    cardWidthDesign: Float,
    focused: Boolean,
    onClick: () -> Unit,
) {
    val baseDensity = LocalDensity.current
    val previewDensity = remember(baseDensity, metrics.scale) {
        Density(baseDensity.density * metrics.scale, baseDensity.fontScale)
    }
    val viewport = remember(cardWidthDesign, metrics.mirrored) {
        ClockViewport.preview(mirrored = metrics.mirrored).copy(
            widthDp = cardWidthDesign,
            windowWidthDp = cardWidthDesign,
        )
    }
    val input = ClockTokenInput(
        preferences = preferences,
        viewport = viewport,
        launcherFont = metrics.fontFamily,
        accent = accent,
        is24Hour = time.is24Hour,
    )
    val tokens = remember(style, input) { style.tokens(input) }
    val shape = RoundedCornerShape(metrics.dp(Tuning.ClockPickerCornerDp))
    val borderColor = if (focused) accent.copy(alpha = 0.95f) else Color.White.copy(alpha = 0.16f)
    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .clip(shape)
            .border(
                width = if (focused) metrics.dp(1.8f) else metrics.dp(1.2f),
                color = borderColor,
                shape = shape,
            )
            .clickable(
                onClickLabel = if (focused) "Apply ${style.displayName}" else "Show ${style.displayName}",
                onClick = onClick,
            )
            .semantics {
                contentDescription = if (focused) {
                    "${style.displayName} clock preview, tap to apply"
                } else {
                    "${style.displayName} clock preview"
                }
            },
    ) {
        CompositionLocalProvider(
            LocalDensity provides previewDensity,
            LocalClockViewport provides viewport,
            LocalClockInteractions provides null,
        ) {
            style.Render(time, tokens)
        }
    }
}

@Composable
private fun ClockPickerPanel(
    metrics: HomeMetrics,
    accent: Color,
    preferences: ClockPreferences,
    onHourFormatChange: (ClockHourFormat) -> Unit,
    onShowDateChange: (Boolean) -> Unit,
    onSizeChange: (Float) -> Unit,
    onAlignmentChange: (ClockAlignment) -> Unit,
    onDone: () -> Unit,
    focusedStyle: ClockStyle,
    modifier: Modifier = Modifier,
    landscape: Boolean,
) {
    val shape = if (landscape) {
        RoundedCornerShape(metrics.dp(Tuning.ClockPickerCornerDp))
    } else {
        RoundedCornerShape(
            topStart = metrics.dp(Tuning.ClockPickerCornerDp),
            topEnd = metrics.dp(Tuning.ClockPickerCornerDp),
        )
    }
    val scrollState = rememberScrollState()
    Box(
        modifier = modifier
            .clip(shape)
            .background(Tuning.SheetBackground.copy(alpha = 0.97f)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .then(if (landscape) Modifier else Modifier.navigationBarsPadding())
                .padding(
                    start = metrics.dp(Tuning.ClockPickerHorizontalPaddingDp),
                    end = metrics.dp(Tuning.ClockPickerHorizontalPaddingDp),
                    top = metrics.dp(Tuning.ClockPickerTopPaddingDp),
                    bottom = metrics.dp(Tuning.ClockPickerBottomPaddingDp),
                ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Clock style",
                        style = customTextStyle(
                            metrics = metrics,
                            fontSizeSp = 20f,
                            weight = FontWeight.Bold,
                            color = Tuning.SheetText,
                            lineHeightSp = 25f,
                        ),
                    )
                    Text(
                        text = focusedStyle.displayName,
                        style = customTextStyle(
                            metrics = metrics,
                            fontSizeSp = 13.5f,
                            weight = FontWeight.SemiBold,
                            color = accent,
                            lineHeightSp = 18f,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${focusedStyle.subtitle} · Tap to apply",
                        style = customTextStyle(
                            metrics = metrics,
                            fontSizeSp = 11f,
                            weight = FontWeight.Normal,
                            color = Tuning.SheetTextSecondary,
                            lineHeightSp = 15f,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(metrics.dp(8f)))
                Box(
                    modifier = Modifier
                        .heightIn(min = metrics.dp(metrics.touchSizeDp(40f)))
                        .clip(CircleShape)
                        .background(Tuning.SheetCard)
                        .clickable(onClickLabel = "Close clock picker", onClick = onDone)
                        .padding(horizontal = metrics.dp(16f), vertical = metrics.dp(9f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Done",
                        style = customTextStyle(
                            metrics = metrics,
                            fontSizeSp = 13.5f,
                            weight = FontWeight.SemiBold,
                            color = accent,
                            lineHeightSp = 17f,
                        ),
                    )
                }
            }
            Spacer(Modifier.size(metrics.dp(12f)))
            PickerSegmented(
                title = "Hour format",
                options = ClockHourFormat.entries,
                selected = preferences.hourFormat,
                label = { it.title },
                onSelect = onHourFormatChange,
                metrics = metrics,
                accent = accent,
            )
            Spacer(Modifier.size(metrics.dp(10f)))
            ShowDateRow(
                checked = preferences.showDate,
                onCheckedChange = onShowDateChange,
                metrics = metrics,
                accent = accent,
            )
            Spacer(Modifier.size(metrics.dp(10f)))
            ClockSizeCard(
                value = preferences.sizeScale,
                metrics = metrics,
                accent = accent,
                onValueChange = onSizeChange,
            )
            Spacer(Modifier.size(metrics.dp(10f)))
            PickerSegmented(
                title = "Alignment",
                options = ClockAlignment.entries,
                selected = preferences.alignment,
                label = { it.title },
                onSelect = onAlignmentChange,
                metrics = metrics,
                accent = accent,
            )
        }
    }
}

@Composable
private fun ShowDateRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    metrics: HomeMetrics,
    accent: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = metrics.dp(metrics.touchSizeDp(48f)))
            .clip(RoundedCornerShape(metrics.dp(14f)))
            .background(Tuning.SheetCard)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = metrics.dp(16f), vertical = metrics.dp(8f)),
    ) {
        Text(
            text = "Show date",
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = 14.5f,
                weight = FontWeight.Medium,
                color = Tuning.SheetText,
                lineHeightSp = 19f,
            ),
            modifier = Modifier.weight(1f),
        )
        AxylSwitch(checked = checked, metrics = metrics, accent = accent)
    }
}

@Composable
private fun ClockSizeCard(
    value: Float,
    metrics: HomeMetrics,
    accent: Color,
    onValueChange: (Float) -> Unit,
) {
    var dragValue by remember { mutableStateOf<Float?>(null) }
    var lastSentAt by remember { mutableLongStateOf(0L) }
    val shown = dragValue ?: value
    val percent = (ClockPreferenceRules.clampSizeScale(shown) * 100f).roundToInt()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(metrics.dp(14f)))
            .background(Tuning.SheetCard)
            .padding(
                start = metrics.dp(16f),
                end = metrics.dp(16f),
                top = metrics.dp(10f),
                bottom = metrics.dp(6f),
            ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Size",
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = 14.5f,
                    weight = FontWeight.Medium,
                    color = Tuning.SheetText,
                    lineHeightSp = 19f,
                ),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$percent%",
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = 13.5f,
                    weight = FontWeight.SemiBold,
                    color = accent,
                    lineHeightSp = 17f,
                ),
            )
        }
        AxylSlider(
            label = "Clock size",
            valueText = "$percent%",
            value = shown,
            min = Tuning.ClockSizeMinScale,
            max = Tuning.ClockSizeMaxScale,
            step = Tuning.ClockSizeStep,
            accent = accent,
            metrics = metrics,
            modifier = Modifier.fillMaxWidth(),
            onValueChange = { raw ->
                val snapped = ClockPreferenceRules.clampSizeScale(raw)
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
private fun <T> PickerSegmented(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    metrics: HomeMetrics,
    accent: Color,
) {
    Column {
        Text(
            text = title,
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = 12f,
                weight = FontWeight.SemiBold,
                color = Tuning.SheetTextSecondary,
                lineHeightSp = 16f,
            ),
            modifier = Modifier.padding(start = metrics.dp(4f), bottom = metrics.dp(5f)),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(metrics.dp(14f)))
                .background(Tuning.SheetCard)
                .padding(metrics.dp(3f)),
            horizontalArrangement = Arrangement.spacedBy(metrics.dp(3f)),
        ) {
            options.forEach { option ->
                key(option) {
                    val isSelected = option == selected
                    val itemModifier = Modifier
                        .weight(1f)
                        .heightIn(min = metrics.dp(metrics.touchSizeDp(42f)))
                        .clip(RoundedCornerShape(metrics.dp(11f)))
                        .background(if (isSelected) accent.copy(alpha = 0.22f) else Color.Transparent)
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { onSelect(option) },
                        )
                        .semantics {
                            this.selected = isSelected
                            contentDescription = "$title ${label(option)}"
                        }
                    Box(
                        modifier = itemModifier,
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label(option),
                            style = customTextStyle(
                                metrics = metrics,
                                fontSizeSp = 14f,
                                weight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) Tuning.SheetText else Tuning.SheetTextSecondary,
                                lineHeightSp = 18f,
                            ),
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

private val ClockPickerSideMarginDp = 24f
