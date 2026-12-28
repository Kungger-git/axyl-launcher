package dev.axyl.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.axyl.launcher.R
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.alarm.AlarmMath
import dev.axyl.launcher.calendar.CalendarEvent
import dev.axyl.launcher.calendar.CalendarMath
import dev.axyl.launcher.data.LauncherSettings
import dev.axyl.launcher.ui.clock.LocalClockRuntime
import dev.axyl.launcher.weather.DailyForecast
import dev.axyl.launcher.weather.HourlyForecast
import dev.axyl.launcher.weather.WeatherMath
import dev.axyl.launcher.weather.WeatherSnapshot
import dev.axyl.launcher.weather.WeatherUiState
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * "Today" sheet opened by tapping the date or the Home glance. A rounded card pinned under the
 * status bar over a 70% scrim, with a pinned Today/Done header and a scrollable agenda, weather
 * and next-alarm summary. Opens and closes using the Tuning durations.
 */
@Composable
fun TodaySheet(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    weatherState: WeatherUiState,
    weatherLocationGranted: Boolean,
    calendarEvents: List<CalendarEvent>,
    calendarAccessGranted: Boolean,
    nextAlarmMillis: Long?,
    actions: HomeActions,
    onDismiss: () -> Unit,
) {
    val runtime = LocalClockRuntime.current
    val time by runtime.timeSource.state.collectAsStateWithLifecycle()
    AxylModalDialog(
        paneTitle = axylString(R.string.today),
        onDismissRequest = onDismiss,
        dismissOnBackPress = false,
    ) {
        TodaySheetContent(
            metrics = metrics,
            settings = settings,
            weatherState = weatherState,
            weatherLocationGranted = weatherLocationGranted,
            calendarEvents = calendarEvents,
            calendarAccessGranted = calendarAccessGranted,
            nextAlarmMillis = nextAlarmMillis,
            nowMillis = time.nowMillis,
            system24Hour = time.is24Hour,
            actions = actions,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun TodaySheetContent(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    weatherState: WeatherUiState,
    weatherLocationGranted: Boolean,
    calendarEvents: List<CalendarEvent>,
    calendarAccessGranted: Boolean,
    nextAlarmMillis: Long?,
    nowMillis: Long,
    system24Hour: Boolean,
    actions: HomeActions,
    onDismiss: () -> Unit,
) {
    val accent = Color(settings.accentColorArgb)
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val slidePx = with(density) { metrics.dp(Tuning.TodaySheetTopDp + 18f).toPx() }

    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(Tuning.TodaySheetCloseMs, easing = Tuning.SheetCloseEasing),
            )
            onDismiss()
        }
    }

    BackHandler { close() }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(Tuning.TodaySheetOpenMs, easing = Tuning.SheetOpenEasing),
        )
    }

    val landscapeBounds = if (metrics.landscape) {
        LandscapeLayout.todayBounds(metrics.landscapeGeometry)
    } else {
        null
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value }
                .background(Tuning.SheetScrim)
                .pointerInput(Unit) { detectTapGestures { close() } },
        )
        val panelModifier = if (landscapeBounds != null) {
            Modifier
                .align(Alignment.TopStart)
                .offset(x = metrics.dp(landscapeBounds.left), y = metrics.dp(landscapeBounds.top))
                .width(metrics.dp(landscapeBounds.width))
                .height(metrics.dp(landscapeBounds.height))
        } else {
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxSize()
                .padding(top = metrics.dp(Tuning.TodaySheetTopDp))
        }
        Column(
            modifier = panelModifier
                .graphicsLayer {
                    translationY = -(1f - progress.value) * slidePx
                    alpha = 0.35f + 0.65f * progress.value
                }
                .clip(
                    RoundedCornerShape(
                        topStart = metrics.dp(Tuning.SheetTopCornerDp),
                        topEnd = metrics.dp(Tuning.SheetTopCornerDp),
                    ),
                )
                .background(Tuning.SheetBackground),
        ) {
            TodayHeader(metrics = metrics, onDone = { close() })

            if (metrics.landscape) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = metrics.dp(Tuning.TodaySideMarginDp)),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        nextAlarmMillis?.let { trigger ->
                            NextAlarmCard(
                                triggerMillis = trigger,
                                nowMillis = nowMillis,
                                settings = settings,
                                system24Hour = system24Hour,
                                metrics = metrics,
                                accent = accent,
                            )
                            Spacer(Modifier.height(metrics.dp(Tuning.TodaySectionGapDp)))
                        }
                        TodaySectionTitle(axylString(R.string.weather_section), metrics)
                        WeatherTodaySection(
                            settings = settings,
                            weatherState = weatherState,
                            locationGranted = weatherLocationGranted,
                            nowMillis = nowMillis,
                            system24Hour = system24Hour,
                            metrics = metrics,
                            accent = accent,
                            actions = actions,
                        )
                        Spacer(Modifier.height(metrics.dp(24f)))
                    }
                    Spacer(Modifier.width(metrics.dp(14f)))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        TodaySectionTitle(axylString(R.string.upcoming_section), metrics)
                        CalendarTodaySection(
                            settings = settings,
                            events = calendarEvents,
                            accessGranted = calendarAccessGranted,
                            nowMillis = nowMillis,
                            system24Hour = system24Hour,
                            metrics = metrics,
                            accent = accent,
                            actions = actions,
                        )
                        Spacer(Modifier.height(metrics.dp(24f)))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = metrics.dp(Tuning.TodaySideMarginDp)),
                ) {
                    nextAlarmMillis?.let { trigger ->
                        NextAlarmCard(
                            triggerMillis = trigger,
                            nowMillis = nowMillis,
                            settings = settings,
                            system24Hour = system24Hour,
                            metrics = metrics,
                            accent = accent,
                        )
                        Spacer(Modifier.height(metrics.dp(Tuning.TodaySectionGapDp)))
                    }

                    TodaySectionTitle(axylString(R.string.weather_section), metrics)
                    WeatherTodaySection(
                        settings = settings,
                        weatherState = weatherState,
                        locationGranted = weatherLocationGranted,
                        nowMillis = nowMillis,
                        system24Hour = system24Hour,
                        metrics = metrics,
                        accent = accent,
                        actions = actions,
                    )

                    Spacer(Modifier.height(metrics.dp(Tuning.TodaySectionGapDp)))
                    TodaySectionTitle(axylString(R.string.upcoming_section), metrics)
                    CalendarTodaySection(
                        settings = settings,
                        events = calendarEvents,
                        accessGranted = calendarAccessGranted,
                        nowMillis = nowMillis,
                        system24Hour = system24Hour,
                        metrics = metrics,
                        accent = accent,
                        actions = actions,
                    )
                    Spacer(Modifier.height(metrics.dp(36f)))
                }
            }
        }
    }
}

@Composable
private fun TodayHeader(metrics: HomeMetrics, onDone: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(metrics.dp(Tuning.TodayHeaderHeightDp))
            .padding(horizontal = metrics.dp(Tuning.TodaySideMarginDp)),
    ) {
        if (!metrics.mirrored) {
            Text(
                text = axylString(R.string.today),
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetTitleFontSizeSp,
                    weight = FontWeight.Bold,
                    color = axylPrimaryText,
                    lineHeightSp = Tuning.SheetTitleLineHeightSp,
                ),
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            TodayDoneButton(metrics = metrics, onClick = onDone)
        } else {
            TodayDoneButton(metrics = metrics, onClick = onDone)
            Spacer(Modifier.weight(1f))
            Text(
                text = axylString(R.string.today),
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetTitleFontSizeSp,
                    weight = FontWeight.Bold,
                    color = axylPrimaryText,
                    lineHeightSp = Tuning.SheetTitleLineHeightSp,
                ),
                maxLines = 1,
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun TodayDoneButton(metrics: HomeMetrics, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .height(metrics.dp(metrics.touchSizeDp(Tuning.TodayDoneButtonHeightDp)))
            .clip(RoundedCornerShape(metrics.dp(Tuning.TodayDoneCornerDp)))
            .background(Tuning.SheetChipIdle)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = axylString(R.string.done),
                onClick = onClick,
            )
            .padding(horizontal = metrics.dp(Tuning.TodayDoneButtonPaddingDp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = axylString(R.string.done),
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.SheetChipFontSizeSp,
                weight = FontWeight.SemiBold,
                color = axylPrimaryText,
                lineHeightSp = Tuning.SheetChipFontSizeSp * 1.2f,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun TodaySectionTitle(text: String, metrics: HomeMetrics) {
    Text(
        text = text,
        style = customTextStyle(
            metrics = metrics,
            fontSizeSp = Tuning.TodaySectionTitleFontSizeSp,
            weight = FontWeight.SemiBold,
            color = axylSecondaryText,
        ),
        modifier = Modifier.padding(
            start = metrics.dp(4f),
            bottom = metrics.dp(8f),
        ),
    )
}

@Composable
private fun NextAlarmCard(
    triggerMillis: Long,
    nowMillis: Long,
    settings: LauncherSettings,
    system24Hour: Boolean,
    metrics: HomeMetrics,
    accent: Color,
) {
    val clockPreferences by LocalClockRuntime.current.preferences.collectAsStateWithLifecycle()
    val alarm = AlarmMath.format(
        triggerMillis = triggerMillis,
        nowMillis = nowMillis,
        hourFormat = clockPreferences.hourFormat,
        system24Hour = system24Hour,
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(metrics.dp(Tuning.TodayCardCornerDp)))
            .background(Tuning.SheetCard)
            .padding(
                horizontal = metrics.dp(16f),
                vertical = metrics.dp(12f),
            ),
    ) {
        if (metrics.mirrored) {
            Spacer(Modifier.weight(1f))
            AlarmCardText(alarm.time, alarm.dayHint, metrics, TextAlign.End)
            Spacer(Modifier.width(metrics.dp(12f)))
            AlarmGlyph(
                modifier = Modifier.size(metrics.dp(Tuning.SheetIconSizeDp)),
                color = accent,
            )
        } else {
            AlarmGlyph(
                modifier = Modifier.size(metrics.dp(Tuning.SheetIconSizeDp)),
                color = accent,
            )
            Spacer(Modifier.width(metrics.dp(12f)))
            AlarmCardText(alarm.time, alarm.dayHint, metrics, TextAlign.Start)
        }
    }
}

@Composable
private fun RowScope.AlarmCardText(time: String, hint: String?, metrics: HomeMetrics, align: TextAlign) {
    Column(Modifier.weight(1f)) {
        Text(
            text = axylString(R.string.next_alarm, time),
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.TodayBodyFontSizeSp,
                weight = FontWeight.SemiBold,
                color = axylPrimaryText,
                lineHeightSp = Tuning.TodayBodyLineHeightSp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = align,
            modifier = Modifier.fillMaxWidth(),
        )
        if (hint != null) {
            Text(
                text = hint,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.TodaySubtitleFontSizeSp,
                    weight = FontWeight.Normal,
                    color = axylSecondaryText,
                    lineHeightSp = Tuning.TodaySubtitleLineHeightSp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = align,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun WeatherTodaySection(
    settings: LauncherSettings,
    weatherState: WeatherUiState,
    locationGranted: Boolean,
    nowMillis: Long,
    system24Hour: Boolean,
    metrics: HomeMetrics,
    accent: Color,
    actions: HomeActions,
) {
    if (!settings.weatherEnabled) {
        SettingsEmptyCard(
            title = axylString(R.string.weather_off_title),
            body = axylString(R.string.weather_off_body),
            metrics = metrics,
        )
        return
    }
    if (!locationGranted) {
        SettingsAccessCard(
            title = axylString(R.string.location_access_needed),
            body = axylString(R.string.location_access_today_body),
            buttonLabel = axylString(R.string.allow_location),
            metrics = metrics,
            accent = accent,
            onClick = actions.onRequestLocationPermission,
        )
        return
    }
    val snapshot = weatherState.snapshot
    if (snapshot == null) {
        if (weatherState.loading) {
            SettingsEmptyCard(
                title = axylString(R.string.weather_loading_title),
                body = axylString(R.string.weather_loading_body),
                metrics = metrics,
            )
        } else {
            SettingsEmptyCard(
                title = axylString(R.string.weather_unavailable_title),
                body = weatherState.error?.takeIf { it.isNotBlank() }
                    ?: axylString(R.string.weather_unavailable_body),
                metrics = metrics,
            )
        }
        return
    }

    val today = WeatherMath.nextDays(snapshot.daily, nowMillis, 1).firstOrNull()
    WeatherCurrentCard(
        snapshot = snapshot,
        today = today,
        settings = settings,
        metrics = metrics,
        accent = accent,
    )

    val hours = WeatherMath.upcomingHours(snapshot.hourly, nowMillis, Tuning.TodayHourlyCount)
    if (hours.isNotEmpty()) {
        Spacer(Modifier.height(metrics.dp(12f)))
        TodaySectionTitle(axylString(R.string.hourly_section), metrics)
        HourlyStrip(
            hours = hours,
            settings = settings,
            system24Hour = system24Hour,
            metrics = metrics,
        )
    }

    val days = WeatherMath.nextDays(snapshot.daily, nowMillis, Tuning.TodayForecastDays)
    if (days.isNotEmpty()) {
        Spacer(Modifier.height(metrics.dp(12f)))
        TodaySectionTitle(axylString(R.string.forecast_section, Tuning.TodayForecastDays), metrics)
        val todayEpoch = CalendarMath.todayEpochDay(nowMillis)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(metrics.dp(Tuning.TodayCardCornerDp)))
                .background(Tuning.SheetCard)
                .padding(horizontal = metrics.dp(16f), vertical = metrics.dp(6f)),
        ) {
            days.forEach { day ->
                DailyForecastRow(
                    day = day,
                    todayEpochDay = todayEpoch,
                    settings = settings,
                    metrics = metrics,
                )
            }
        }
    }
}

@Composable
private fun WeatherCurrentCard(
    snapshot: WeatherSnapshot,
    today: DailyForecast?,
    settings: LauncherSettings,
    metrics: HomeMetrics,
    accent: Color,
) {
    val unit = settings.weatherUnit
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(metrics.dp(Tuning.TodayCardCornerDp)))
            .background(Tuning.SheetCard)
            .padding(horizontal = metrics.dp(16f), vertical = metrics.dp(14f)),
    ) {
        if (metrics.mirrored) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                WeatherCondition(describe = weatherDescription(snapshot.weatherCode), today = today, unit = unit, metrics = metrics)
            }
            Spacer(Modifier.width(metrics.dp(12f)))
            WeatherCurrentTemperature(snapshot, settings, metrics, accent)
            Spacer(Modifier.width(metrics.dp(12f)))
            WeatherMiniGlyph(
                kind = WeatherMath.kind(snapshot.weatherCode),
                isDay = snapshot.isDay,
                modifier = Modifier.size(metrics.dp(Tuning.TodayCurrentGlyphDp)),
                color = axylPrimaryText,
            )
        } else {
            WeatherMiniGlyph(
                kind = WeatherMath.kind(snapshot.weatherCode),
                isDay = snapshot.isDay,
                modifier = Modifier.size(metrics.dp(Tuning.TodayCurrentGlyphDp)),
                color = axylPrimaryText,
            )
            Spacer(Modifier.width(metrics.dp(12f)))
            WeatherCurrentTemperature(snapshot, settings, metrics, accent)
            Spacer(Modifier.width(metrics.dp(12f)))
            Column(Modifier.weight(1f)) {
                WeatherCondition(describe = weatherDescription(snapshot.weatherCode), today = today, unit = unit, metrics = metrics)
            }
        }
    }
}

@Composable
private fun WeatherCurrentTemperature(
    snapshot: WeatherSnapshot,
    settings: LauncherSettings,
    metrics: HomeMetrics,
    accent: Color,
) {
    Text(
        text = WeatherMath.formatTemperature(snapshot.temperatureC, settings.weatherUnit),
        style = customTextStyle(
            metrics = metrics,
            fontSizeSp = Tuning.TodayCurrentTempFontSizeSp,
            weight = FontWeight.SemiBold,
            color = accent,
        ),
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
private fun WeatherCondition(
    describe: String,
    today: DailyForecast?,
    unit: dev.axyl.launcher.data.TemperatureUnit,
    metrics: HomeMetrics,
) {
    Text(
        text = describe,
        style = customTextStyle(
            metrics = metrics,
            fontSizeSp = Tuning.TodayConditionFontSizeSp,
            weight = FontWeight.SemiBold,
            color = axylPrimaryText,
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    if (today != null) {
        Text(
            text = WeatherMath.formatHighLow(today.highC, today.lowC, unit),
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.TodayHighLowFontSizeSp,
                weight = FontWeight.Normal,
                color = axylSecondaryText,
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun HourlyStrip(
    hours: List<HourlyForecast>,
    settings: LauncherSettings,
    system24Hour: Boolean,
    metrics: HomeMetrics,
) {
    val clockPreferences by LocalClockRuntime.current.preferences.collectAsStateWithLifecycle()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(metrics.dp(Tuning.TodayCardCornerDp)))
            .background(Tuning.SheetCard)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = metrics.dp(8f), vertical = metrics.dp(10f)),
        horizontalArrangement = Arrangement.spacedBy(metrics.dp(Tuning.TodayHourlyGapDp)),
    ) {
        hours.forEach { hour ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(metrics.dp(Tuning.TodayHourlyCellWidthDp)),
            ) {
                Text(
                    text = WeatherMath.hourLabel(
                        timeMillis = hour.timeMillis,
                        hourFormat = clockPreferences.hourFormat,
                        system24Hour = system24Hour,
                    ),
                    style = customTextStyle(
                        metrics = metrics,
                        fontSizeSp = Tuning.TodayHourlyFontSizeSp,
                        weight = FontWeight.Medium,
                        color = axylSecondaryText,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(Modifier.height(metrics.dp(4f)))
                WeatherMiniGlyph(
                    kind = WeatherMath.kind(hour.weatherCode),
                    isDay = hour.isDay,
                    modifier = Modifier.size(metrics.dp(Tuning.TodayHourlyGlyphDp)),
                    color = axylPrimaryText,
                )
                Spacer(Modifier.height(metrics.dp(4f)))
                Text(
                    text = WeatherMath.formatShortTemperature(hour.temperatureC, settings.weatherUnit),
                    style = customTextStyle(
                        metrics = metrics,
                        fontSizeSp = Tuning.TodayHourlyFontSizeSp,
                        weight = FontWeight.SemiBold,
                        color = axylPrimaryText,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun DailyForecastRow(
    day: DailyForecast,
    todayEpochDay: Long,
    settings: LauncherSettings,
    metrics: HomeMetrics,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(metrics.dp(Tuning.TodayDailyRowHeightDp)),
    ) {
        if (metrics.mirrored) {
            Text(
                text = WeatherMath.formatShortTemperature(day.lowC, settings.weatherUnit),
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.TodayBodyFontSizeSp,
                    weight = FontWeight.Normal,
                    color = axylSecondaryText,
                ),
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.width(metrics.dp(8f)))
            Text(
                text = WeatherMath.formatShortTemperature(day.highC, settings.weatherUnit),
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.TodayBodyFontSizeSp,
                    weight = FontWeight.SemiBold,
                    color = axylPrimaryText,
                ),
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.weight(1f))
            WeatherMiniGlyph(
                kind = WeatherMath.kind(day.weatherCode),
                isDay = true,
                modifier = Modifier.size(metrics.dp(Tuning.TodayDailyIconDp)),
                color = axylPrimaryText,
            )
            Spacer(Modifier.width(metrics.dp(10f)))
            Text(
                text = weatherDayLabel(day.epochDay, todayEpochDay),
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.TodayBodyFontSizeSp,
                    weight = FontWeight.Medium,
                    color = axylPrimaryText,
                ),
                maxLines = 1,
                textAlign = TextAlign.End,
                modifier = Modifier.width(metrics.dp(82f)),
            )
        } else {
            Text(
                text = weatherDayLabel(day.epochDay, todayEpochDay),
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.TodayBodyFontSizeSp,
                    weight = FontWeight.Medium,
                    color = axylPrimaryText,
                ),
                maxLines = 1,
                modifier = Modifier.width(metrics.dp(82f)),
            )
            WeatherMiniGlyph(
                kind = WeatherMath.kind(day.weatherCode),
                isDay = true,
                modifier = Modifier.size(metrics.dp(Tuning.TodayDailyIconDp)),
                color = axylPrimaryText,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = WeatherMath.formatShortTemperature(day.highC, settings.weatherUnit),
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.TodayBodyFontSizeSp,
                    weight = FontWeight.SemiBold,
                    color = axylPrimaryText,
                ),
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.width(metrics.dp(8f)))
            Text(
                text = WeatherMath.formatShortTemperature(day.lowC, settings.weatherUnit),
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.TodayBodyFontSizeSp,
                    weight = FontWeight.Normal,
                    color = axylSecondaryText,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun CalendarTodaySection(
    settings: LauncherSettings,
    events: List<CalendarEvent>,
    accessGranted: Boolean,
    nowMillis: Long,
    system24Hour: Boolean,
    metrics: HomeMetrics,
    accent: Color,
    actions: HomeActions,
) {
    if (!settings.calendarShowEvents) {
        SettingsEmptyCard(
            title = axylString(R.string.events_off_title),
            body = axylString(R.string.events_off_body),
            metrics = metrics,
        )
        return
    }
    if (!accessGranted) {
        SettingsAccessCard(
            title = axylString(R.string.calendar_access_needed),
            body = axylString(R.string.calendar_access_today_body),
            buttonLabel = axylString(R.string.allow_calendar),
            metrics = metrics,
            accent = accent,
            onClick = actions.onRequestCalendarPermission,
        )
        return
    }
    val todayLabel = axylString(R.string.today)
    val tomorrowLabel = axylString(R.string.tomorrow)
    val groups = remember(events, nowMillis, todayLabel, tomorrowLabel) {
        CalendarMath.groupByDay(
            events = events,
            nowMillis = nowMillis,
            limit = Tuning.TodayEventLimit,
            todayLabel = todayLabel,
            tomorrowLabel = tomorrowLabel,
        )
    }
    if (groups.isEmpty()) {
        SettingsEmptyCard(
            title = axylString(R.string.no_upcoming_events),
            body = axylString(R.string.upcoming_events_body),
            metrics = metrics,
        )
        return
    }
    groups.forEachIndexed { groupIndex, group ->
        if (groupIndex > 0) Spacer(Modifier.height(metrics.dp(10f)))
        Text(
            text = group.header,
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.TodayDayHeaderFontSizeSp,
                weight = FontWeight.SemiBold,
                color = axylSecondaryText,
            ),
            textAlign = if (metrics.mirrored) TextAlign.End else TextAlign.Start,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    top = metrics.dp(Tuning.TodayDayHeaderTopDp),
                    bottom = metrics.dp(Tuning.TodayDayHeaderBottomDp),
                    start = metrics.dp(4f),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(metrics.dp(Tuning.TodayCardCornerDp)))
                .background(Tuning.SheetCard)
                .padding(vertical = metrics.dp(4f)),
        ) {
            group.events.forEach { event ->
                AgendaEventRow(
                    event = event,
                    settings = settings,
                    system24Hour = system24Hour,
                    metrics = metrics,
                    accent = accent,
                )
            }
        }
    }
}

@Composable
private fun AgendaEventRow(
    event: CalendarEvent,
    settings: LauncherSettings,
    system24Hour: Boolean,
    metrics: HomeMetrics,
    accent: Color,
) {
    val clockPreferences by LocalClockRuntime.current.preferences.collectAsStateWithLifecycle()
    val dotColor = event.color?.let { Color(it.toLong() or 0xFF000000L) } ?: accent
    val time = CalendarMath.timeOfDay(
        beginMillis = event.beginMillis,
        allDay = event.allDay,
        hourFormat = clockPreferences.hourFormat,
        system24Hour = system24Hour,
        allDayLabel = axylString(R.string.all_day),
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = metrics.dp(14f), vertical = metrics.dp(8f)),
    ) {
        if (metrics.mirrored) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    style = customTextStyle(
                        metrics = metrics,
                        fontSizeSp = Tuning.TodayBodyFontSizeSp,
                        weight = FontWeight.SemiBold,
                        color = axylPrimaryText,
                        lineHeightSp = Tuning.TodayBodyLineHeightSp,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!event.location.isNullOrBlank()) {
                    Text(
                        text = event.location,
                        style = customTextStyle(
                            metrics = metrics,
                            fontSizeSp = Tuning.TodaySubtitleFontSizeSp,
                            weight = FontWeight.Normal,
                            color = axylSecondaryText,
                            lineHeightSp = Tuning.TodaySubtitleLineHeightSp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.width(metrics.dp(10f)))
            Text(
                text = time,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.TodaySubtitleFontSizeSp,
                    weight = FontWeight.Medium,
                    color = axylSecondaryText,
                ),
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.End,
            )
            Spacer(Modifier.width(metrics.dp(8f)))
            Box(
                modifier = Modifier
                    .size(metrics.dp(Tuning.TodayEventDotDp))
                    .clip(CircleShape)
                    .background(dotColor),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(metrics.dp(Tuning.TodayEventDotDp))
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(Modifier.width(metrics.dp(8f)))
            Text(
                text = time,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.TodaySubtitleFontSizeSp,
                    weight = FontWeight.Medium,
                    color = axylSecondaryText,
                ),
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.width(metrics.dp(10f)))
            Column(Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    style = customTextStyle(
                        metrics = metrics,
                        fontSizeSp = Tuning.TodayBodyFontSizeSp,
                        weight = FontWeight.SemiBold,
                        color = axylPrimaryText,
                        lineHeightSp = Tuning.TodayBodyLineHeightSp,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!event.location.isNullOrBlank()) {
                    Text(
                        text = event.location,
                        style = customTextStyle(
                            metrics = metrics,
                            fontSizeSp = Tuning.TodaySubtitleFontSizeSp,
                            weight = FontWeight.Normal,
                            color = axylSecondaryText,
                            lineHeightSp = Tuning.TodaySubtitleLineHeightSp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
