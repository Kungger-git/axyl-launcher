package dev.axyl.launcher.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.data.TemperatureUnit
import dev.axyl.launcher.system.SystemStatus
import dev.axyl.launcher.system.rememberSystemStatus
import dev.axyl.launcher.ui.clock.ClockInteractions
import dev.axyl.launcher.ui.clock.ClockStyleRegistry
import dev.axyl.launcher.ui.clock.ClockTelemetry
import dev.axyl.launcher.ui.clock.ClockTokenInput
import dev.axyl.launcher.ui.clock.LocalClockColumnMaxWidthDp
import dev.axyl.launcher.ui.clock.LocalClockInteractions
import dev.axyl.launcher.ui.clock.LocalClockRuntime
import dev.axyl.launcher.ui.clock.LocalClockViewport
import dev.axyl.launcher.ui.clock.clockSlot
import dev.axyl.launcher.ui.press.rememberReducedMotion
import dev.axyl.launcher.weather.WeatherUiState

/**
 * Home clock host. It reserves one fixed slot and reads time/clock preferences here, so a
 * minute tick or clock setting only invalidates this subtree. Style changes crossfade inside
 * the same slot; Favorites, the rail, the widget page and the rest of Home stay put.
 */
@Composable
fun ClockHost(
    metrics: HomeMetrics,
    accent: Color,
    hapticsEnabled: Boolean,
    hidden: Boolean,
    onOpenAlarms: () -> Unit,
    onOpenToday: () -> Unit,
    onOpenClockPicker: () -> Unit,
    weatherState: WeatherUiState = WeatherUiState(),
    batteryPercent: Int? = null,
    nextAlarmMillis: Long? = null,
    weatherUnit: TemperatureUnit = TemperatureUnit.Celsius,
    columnMaxWidthDp: Float? = null,
    modifier: Modifier = Modifier,
) {
    val runtime = LocalClockRuntime.current
    val time by runtime.timeSource.state.collectAsStateWithLifecycle()
    val preferences by runtime.preferences.collectAsStateWithLifecycle()
    val slot = remember(metrics) { clockSlot(metrics) }
    val viewport = remember(slot) { slot.viewport }
    val baseDensity = LocalDensity.current
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()
    val style = remember(preferences.styleId) { ClockStyleRegistry.resolve(preferences.styleId) }
    // Poll system load/memory only while a telemetry-consuming clock style is active.
    val systemStatus = if (style.usesSystemTelemetry) {
        val status by rememberSystemStatus()
        status
    } else {
        SystemStatus()
    }
    val longPress = {
        if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onOpenClockPicker()
    }
    val interactions = remember(hapticsEnabled, onOpenAlarms, onOpenToday, onOpenClockPicker) {
        ClockInteractions(
            onTimeClick = onOpenAlarms,
            onDateClick = onOpenToday,
            onLongPress = longPress,
        )
    }
    val scaledDensity = remember(baseDensity, metrics.scale) {
        Density(baseDensity.density * metrics.scale, baseDensity.fontScale)
    }
    val snapshot = weatherState.snapshot
    val todayIndex = remember(time.nowMillis, time.zone, snapshot?.daily) {
        val todayEpochDay = java.time.Instant.ofEpochMilli(time.nowMillis)
            .atZone(time.zone).toLocalDate().toEpochDay()
        snapshot?.daily?.indexOfFirst { it.epochDay == todayEpochDay } ?: -1
    }
    val telemetry = remember(
        snapshot,
        todayIndex,
        batteryPercent,
        nextAlarmMillis,
        weatherUnit,
        systemStatus,
    ) {
        val today = snapshot?.daily?.getOrNull(todayIndex)
        ClockTelemetry(
            batteryPercent = batteryPercent,
            temperatureC = snapshot?.temperatureC,
            dewPointC = snapshot?.dewPointC,
            temperatureUnit = weatherUnit,
            sunriseMillis = today?.sunriseMillis,
            sunsetMillis = today?.sunsetMillis,
            nextAlarmMillis = nextAlarmMillis,
            loadAverage = systemStatus.loadAverage,
            memoryUsedPercent = systemStatus.memoryUsedPercent,
            networkOnline = systemStatus.networkOnline,
        )
    }

    Box(modifier) {
        Box(
            modifier = Modifier
                .offset(x = metrics.dp(slot.leftDp), y = metrics.dp(slot.topDp))
                .size(width = metrics.dp(slot.widthDp), height = metrics.dp(slot.heightDp))
                .graphicsLayer { alpha = if (hidden) 0f else 1f },
        ) {
            CompositionLocalProvider(
                LocalDensity provides scaledDensity,
                LocalClockViewport provides viewport,
                LocalClockColumnMaxWidthDp provides columnMaxWidthDp,
                LocalClockInteractions provides if (hidden) null else interactions,
            ) {
                Crossfade(
                    targetState = style.id,
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else Tuning.ClockStyleCrossfadeMs,
                    ),
                    label = "clockStyle",
                ) { styleId ->
                    val targetStyle = remember(styleId) { ClockStyleRegistry.resolve(styleId) }
                    val input = ClockTokenInput(
                        preferences = preferences,
                        viewport = viewport,
                        launcherFont = metrics.fontFamily,
                        accent = accent,
                        is24Hour = time.is24Hour,
                        telemetry = telemetry,
                    )
                    val tokens = remember(targetStyle, input, hidden) {
                        targetStyle.tokens(input).let { base ->
                            if (hidden) base.copy(cursorAnimates = false) else base
                        }
                    }
                    targetStyle.Render(time, tokens)
                }
            }
        }
    }
}
