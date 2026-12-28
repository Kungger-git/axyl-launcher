package dev.axyl.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.axyl.launcher.R
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.calendar.CalendarEvent
import dev.axyl.launcher.calendar.CalendarMath
import dev.axyl.launcher.data.LauncherSettings
import dev.axyl.launcher.data.TemperatureUnit
import dev.axyl.launcher.ui.clock.LocalClockRuntime
import dev.axyl.launcher.widgets.PinnedWidgetInfo
import dev.axyl.launcher.widgets.WidgetHostManager
import dev.axyl.launcher.widgets.WidgetProviderOption
import dev.axyl.launcher.widgets.WidgetSearch

/** Step 5 settings pages: calendar access/preview, weather units, widget picker and widget order. */

@Composable
internal fun CalendarPage(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    actions: HomeActions,
    accessGranted: Boolean,
    events: List<CalendarEvent>,
) {
    val accent = Color(settings.accentColorArgb)
    val clockPreferences by LocalClockRuntime.current.preferences.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = metrics.dp(Tuning.SheetSideMarginDp)),
    ) {
        SettingsNote(
            axylString(R.string.calendar_note),
            metrics,
        )
        SettingsSectionLabel(axylString(R.string.calendar_section), metrics)
        SheetToggleRow(
            title = axylString(R.string.show_upcoming_events),
            subtitle = axylString(R.string.calendar_events_subtitle),
            metrics = metrics,
            checked = settings.calendarShowEvents,
            onCheckedChange = actions.onCalendarShowEventsChange,
            accent = accent,
            icon = {
                CalendarGlyph(
                    Modifier.fillMaxSize(),
                    axylPrimaryText,
                    metrics.sp(Tuning.SheetCalendarNumberFontSizeSp),
                    metrics.fontFamily,
                )
            },
        )
        SettingsCardGap(metrics)
        SheetToggleRow(
            title = axylString(R.string.show_date),
            subtitle = axylString(R.string.date_subtitle),
            metrics = metrics,
            checked = clockPreferences.showDate,
            onCheckedChange = actions.onCalendarShowDateChange,
            accent = accent,
            icon = { ClockGlyph(Modifier.fillMaxSize(), axylPrimaryText) },
        )

        SettingsSectionLabel(axylString(R.string.calendar_access_section), metrics)
        if (accessGranted) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp)))
                    .background(Tuning.SheetCard)
                    .padding(metrics.dp(Tuning.SheetControlCardPaddingDp)),
            ) {
                Text(
                    text = axylString(R.string.calendar_access_granted),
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
                    text = if (settings.calendarShowEvents) {
                        axylString(R.string.calendar_visible_events_description, Tuning.CalendarLookaheadDays)
                    } else {
                        axylString(R.string.calendar_enable_hint)
                    },
                    style = customTextStyle(
                        metrics = metrics,
                        fontSizeSp = Tuning.SheetInfoBodyFontSizeSp,
                        weight = FontWeight.Normal,
                        color = axylSecondaryText,
                        lineHeightSp = Tuning.SheetInfoBodyLineHeightSp,
                    ),
                )
            }

            if (settings.calendarShowEvents) {
                SettingsSectionLabel(axylString(R.string.upcoming_events_section), metrics)
                if (events.isEmpty()) {
                    SettingsEmptyCard(
                        title = axylString(R.string.no_upcoming_events_title),
                        body = axylString(R.string.no_upcoming_events_body, Tuning.CalendarLookaheadDays),
                        metrics = metrics,
                    )
                } else {
                    events.take(Tuning.CalendarPageEventLimit).forEachIndexed { index, event ->
                        CalendarEventRow(
                            event = event,
                            metrics = metrics,
                            accent = accent,
                        )
                        if (index != events.take(Tuning.CalendarPageEventLimit).lastIndex) SettingsCardGap(metrics)
                    }
                }
            }
        } else if (settings.calendarShowEvents) {
            SettingsAccessCard(
                title = axylString(R.string.calendar_access_needed),
                body = axylString(R.string.calendar_access_home_body),
                buttonLabel = axylString(R.string.allow_calendar),
                metrics = metrics,
                accent = accent,
                onClick = actions.onRequestCalendarPermission,
            )
        } else {
            SettingsEmptyCard(
                title = axylString(R.string.calendar_access_off),
                body = axylString(R.string.calendar_access_off_body),
                metrics = metrics,
            )
        }
        Spacer(Modifier.height(metrics.dp(Tuning.SheetGroupGapDp)))
    }
}

@Composable
private fun CalendarEventRow(
    event: CalendarEvent,
    metrics: HomeMetrics,
    accent: Color,
) {
    val clockRuntime = LocalClockRuntime.current
    val clockPreferences by clockRuntime.preferences.collectAsStateWithLifecycle()
    val timeState by clockRuntime.timeSource.state.collectAsStateWithLifecycle()
    val dotColor = event.color?.let { Color(it.toLong() or 0xFF000000L) } ?: accent
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp)))
            .background(Tuning.SheetCard)
            .padding(
                start = metrics.dp(Tuning.SheetCardHorizontalPaddingDp),
                end = metrics.dp(Tuning.SheetRowEndPaddingDp),
                top = metrics.dp(11f),
                bottom = metrics.dp(11f),
            ),
    ) {
        Box(
            modifier = Modifier
                .size(metrics.dp(9f))
                .clip(CircleShape)
                .background(dotColor),
        )
        Spacer(Modifier.width(metrics.dp(12f)))
        Column(Modifier.weight(1f)) {
            Text(
                text = event.title,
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
            Spacer(Modifier.height(metrics.dp(2f)))
            val time = CalendarMath.timeLabel(
                beginMillis = event.beginMillis,
                allDay = event.allDay,
                hourFormat = clockPreferences.hourFormat,
                system24Hour = timeState.is24Hour,
                nowMillis = timeState.nowMillis,
                allDayLabel = axylString(R.string.all_day),
                tomorrowLabel = axylString(R.string.tomorrow),
            )
            val subtitle = if (!event.location.isNullOrBlank()) "$time · ${event.location}" else time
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
}

@Composable
internal fun WeatherUnitCard(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    actions: HomeActions,
) {
    val accent = Color(settings.accentColorArgb)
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
            text = axylString(R.string.temperature_units),
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                weight = FontWeight.Medium,
                color = axylPrimaryText,
                lineHeightSp = Tuning.SheetRowTitleLineHeightSp,
            ),
        )
        Spacer(Modifier.height(metrics.dp(8f)))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(metrics.dp(Tuning.SheetChipGapDp)),
        ) {
            TemperatureUnit.entries.forEach { unit ->
                ChoiceChip(
                    label = axylString(R.string.temperature_unit_option, unit.symbol, temperatureUnitTitle(unit)),
                    selected = settings.weatherUnit == unit,
                    accent = accent,
                    metrics = metrics,
                    modifier = Modifier.weight(1f),
                    onClick = { actions.onWeatherUnitChange(unit) },
                )
            }
        }
    }
}

@Composable
internal fun SettingsAccessCard(
    title: String,
    body: String,
    buttonLabel: String,
    metrics: HomeMetrics,
    accent: Color,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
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
        Spacer(Modifier.height(metrics.dp(12f)))
        AxylSheetButton(label = buttonLabel, metrics = metrics, accent = accent, onClick = onClick)
    }
}

@Composable
internal fun AxylSheetButton(
    label: String,
    metrics: HomeMetrics,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    heightDp: Float = Tuning.SheetButtonHeightDp,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(metrics.dp(metrics.touchSizeDp(heightDp)))
            .clip(RoundedCornerShape(metrics.dp(Tuning.SheetButtonCornerDp)))
            .background(accent)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.SheetButtonFontSizeSp,
                weight = FontWeight.SemiBold,
                color = contentColorOn(accent),
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
internal fun AddWidgetPage(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    providers: List<WidgetProviderOption>,
    actions: HomeActions,
) {
    val accent = Color(settings.accentColorArgb)
    var query by remember { mutableStateOf("") }
    val filtered = remember(providers, query) { WidgetSearch.filter(providers, query) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = metrics.dp(Tuning.SheetSideMarginDp)),
    ) {
        SettingsNote(
            axylString(R.string.widget_picker_note),
            metrics,
        )
        Spacer(Modifier.height(metrics.dp(Tuning.WidgetSearchTopGapDp)))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(metrics.dp(metrics.touchSizeDp(Tuning.WidgetSearchHeightDp)))
                .clip(RoundedCornerShape(metrics.dp(Tuning.WidgetSearchCornerDp)))
                .background(Tuning.SheetCard),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = axylString(R.string.search_widgets),
                    style = customTextStyle(
                        metrics = metrics,
                        fontSizeSp = Tuning.WidgetSearchFontSizeSp,
                        weight = FontWeight.Normal,
                        color = axylSecondaryText,
                    ),
                    modifier = Modifier.padding(
                        horizontal = metrics.dp(Tuning.WidgetSearchHorizontalPaddingDp),
                    ),
                )
            }
            BasicTextField(
                value = query,
                onValueChange = { query = it.take(Tuning.ContextMenuRenameMaxLength) },
                singleLine = true,
                textStyle = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.WidgetSearchFontSizeSp,
                    weight = FontWeight.Medium,
                    color = axylPrimaryText,
                ),
                cursorBrush = SolidColor(accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = metrics.dp(Tuning.WidgetSearchHorizontalPaddingDp)),
            )
        }
        val countLabel = if (query.isBlank()) {
            axylString(R.string.widget_providers, providers.size)
        } else {
            axylString(R.string.widget_providers_filtered, filtered.size, providers.size)
        }
        SettingsSectionLabel(countLabel, metrics)
        if (providers.isEmpty()) {
            SettingsEmptyCard(
                title = axylString(R.string.no_widget_providers_title),
                body = axylString(R.string.no_widget_providers_body),
                metrics = metrics,
            )
        } else if (filtered.isEmpty()) {
            SettingsEmptyCard(
                title = axylString(R.string.no_matching_widgets_title),
                body = axylString(R.string.no_matching_widgets_body, query.trim()),
                metrics = metrics,
            )
        } else {
            filtered.forEachIndexed { index, option ->
                WidgetProviderRow(
                    option = option,
                    metrics = metrics,
                    accent = accent,
                    onAdd = { actions.onAddWidget(option) },
                )
                if (index != filtered.lastIndex) SettingsCardGap(metrics)
            }
        }
        Spacer(Modifier.height(metrics.dp(Tuning.SheetGroupGapDp)))
    }
}

@Composable
private fun WidgetProviderRow(
    option: WidgetProviderOption,
    metrics: HomeMetrics,
    accent: Color,
    onAdd: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val addLabel = axylString(R.string.add_widget_option, option.label)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = metrics.dp(metrics.touchSizeDp(Tuning.WidgetRowMinHeightDp)))
            .clip(RoundedCornerShape(metrics.dp(Tuning.WidgetRowCornerDp)))
            .background(Tuning.SheetCard)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = addLabel,
                onClick = onAdd,
            )
            .padding(
                start = metrics.dp(Tuning.WidgetRowPaddingDp),
                end = metrics.dp(Tuning.WidgetRowPaddingDp),
                top = metrics.dp(8f),
                bottom = metrics.dp(8f),
            )
            .semantics { contentDescription = addLabel },
    ) {
        Box(
            modifier = Modifier.size(metrics.dp(Tuning.SheetIconSizeDp)),
            contentAlignment = Alignment.Center,
        ) {
            WidgetGlyph(Modifier.fillMaxSize(), axylPrimaryText)
        }
        Spacer(Modifier.width(metrics.dp(14f)))
        Column(Modifier.weight(1f)) {
            Text(
                text = option.label,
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
            Spacer(Modifier.height(metrics.dp(Tuning.WidgetProviderGapDp)))
            Text(
                text = WidgetHostManager.providerSummary(option),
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
        Spacer(Modifier.width(metrics.dp(8f)))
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

@Composable
internal fun MoveWidgetPage(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    pinnedWidgets: List<PinnedWidgetInfo>,
    actions: HomeActions,
) {
    val accent = Color(settings.accentColorArgb)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = metrics.dp(Tuning.SheetSideMarginDp)),
    ) {
        SettingsNote(
            axylString(R.string.reorder_widgets_note),
            metrics,
        )
        SettingsSectionLabel(axylString(R.string.pinned_widgets_section, pinnedWidgets.size), metrics)
        if (pinnedWidgets.isEmpty()) {
            SettingsEmptyCard(
                title = axylString(R.string.no_pinned_widgets),
                body = axylString(R.string.no_pinned_widgets_body),
                metrics = metrics,
            )
        } else {
            pinnedWidgets.forEachIndexed { index, widget ->
                PinnedWidgetRow(
                    widget = widget,
                    index = index,
                    lastIndex = pinnedWidgets.lastIndex,
                    metrics = metrics,
                    accent = accent,
                    onConfigure = { actions.onConfigureWidget(widget.id) },
                    onMoveUp = { actions.onMoveWidget(widget.id, -1) },
                    onMoveDown = { actions.onMoveWidget(widget.id, 1) },
                    onRemove = { actions.onRemoveWidget(widget.id) },
                )
                if (index != pinnedWidgets.lastIndex) SettingsCardGap(metrics)
            }
        }
        Spacer(Modifier.height(metrics.dp(Tuning.SheetGroupGapDp)))
    }
}

@Composable
private fun PinnedWidgetRow(
    widget: PinnedWidgetInfo,
    index: Int,
    lastIndex: Int,
    metrics: HomeMetrics,
    accent: Color,
    onConfigure: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = metrics.dp(metrics.touchSizeDp(Tuning.WidgetRowMinHeightDp)))
            .clip(RoundedCornerShape(metrics.dp(Tuning.WidgetRowCornerDp)))
            .background(Tuning.SheetCard)
            .padding(horizontal = metrics.dp(Tuning.WidgetRowPaddingDp), vertical = metrics.dp(8f)),
    ) {
        Box(
            modifier = Modifier.size(metrics.dp(Tuning.WidgetListIconDp)),
            contentAlignment = Alignment.Center,
        ) {
            WidgetGlyph(Modifier.fillMaxSize(), axylPrimaryText)
        }
        Spacer(Modifier.width(metrics.dp(12f)))
        Column(Modifier.weight(1f)) {
            Text(
                text = widget.label,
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
            Spacer(Modifier.height(metrics.dp(Tuning.WidgetProviderGapDp)))
            Text(
                text = widget.subtitle,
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
        Spacer(Modifier.width(metrics.dp(4f)))
        WidgetActionButton(
            label = axylString(R.string.configure_widget, widget.label),
            enabled = widget.available && widget.canConfigure,
            metrics = metrics,
            onClick = onConfigure,
        ) {
            GearGlyph(
                modifier = Modifier.size(metrics.dp(Tuning.WidgetActionGlyphDp)),
                color = axylPrimaryText,
            )
        }
        Spacer(Modifier.width(metrics.dp(4f)))
        WidgetActionButton(
            label = axylString(R.string.move_widget_up, widget.label),
            enabled = index > 0,
            metrics = metrics,
            onClick = onMoveUp,
        ) {
            ChevronUpGlyph(Modifier.size(metrics.dp(Tuning.WidgetActionGlyphDp)), axylPrimaryText)
        }
        Spacer(Modifier.width(metrics.dp(4f)))
        WidgetActionButton(
            label = axylString(R.string.move_widget_down, widget.label),
            enabled = index < lastIndex,
            metrics = metrics,
            onClick = onMoveDown,
        ) {
            ChevronDownGlyph(Modifier.size(metrics.dp(Tuning.WidgetActionGlyphDp)), axylPrimaryText)
        }
        Spacer(Modifier.width(metrics.dp(4f)))
        WidgetActionButton(
            label = axylString(R.string.remove_widget, widget.label),
            enabled = true,
            metrics = metrics,
            onClick = onRemove,
        ) {
            CloseGlyph(Modifier.size(metrics.dp(16f)), Tuning.ContextMenuDestructive)
        }
    }
}

@Composable
private fun WidgetActionButton(
    label: String,
    enabled: Boolean,
    metrics: HomeMetrics,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(metrics.dp(metrics.touchSizeDp(Tuning.WidgetActionButtonSizeDp)))
            .alpha(if (enabled) 1f else 0.3f)
            .clip(CircleShape)
            .background(Tuning.WidgetActionBackground)
            .then(
                if (enabled) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = label,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
