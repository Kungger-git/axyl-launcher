package dev.axyl.launcher.ui.clock

import dev.axyl.launcher.R
import dev.axyl.launcher.ui.axylString

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.alarm.AlarmMath
import dev.axyl.launcher.clock.ClockTimeState
import dev.axyl.launcher.data.ClockAlignment
import dev.axyl.launcher.data.ClockHourFormat
import dev.axyl.launcher.data.ClockStyleIds
import dev.axyl.launcher.system.SystemStatusMath
import dev.axyl.launcher.ui.PromptMono
import dev.axyl.launcher.weather.WeatherMath

/** Terminal-style lock/home readout: tabular monospace clock with a dim status sub-row. */
object ReadoutClockStyle : ClockStyle {
    override val id: String = ClockStyleIds.READOUT
    override val displayName: String = "CLI readout"
    override val subtitle: String = "Monospace clock + status strip"
    override val usesSystemTelemetry: Boolean = true

    override fun tokens(input: ClockTokenInput): ClockTokens {
        val s = input.preferences.sizeScale
        val timeSize = 42f * s
        val metaSize = 10.5f * s
        val shadow = ClockTextShadow(
            offsetXDp = 0f,
            offsetYDp = 2f,
            blurDp = 8f,
            color = Color.Black.copy(alpha = 0.55f),
        )
        val date = if (input.preferences.showDate) {
            ClockDateTokens(
                fontFamily = PromptMono,
                fontWeight = FontWeight.Normal,
                fontSizeSp = metaSize,
                letterSpacingSp = 0.65f * s,
                lineHeightSp = metaSize * 1.35f,
                alpha = 0.86f,
                uppercase = true,
                insetDp = 0f,
                gapDp = 5f * s,
                textShadow = shadow,
            )
        } else {
            null
        }
        return ClockTokens(
            fontFamily = PromptMono,
            fontWeight = FontWeight.Normal,
            fontSizeSp = timeSize,
            letterSpacingSp = 0.5f * s,
            lineHeightSp = 48f * s,
            color = Tuning.TextPrimary,
            alpha = 0.98f,
            textShadow = shadow,
            spacingDp = 5f * s,
            alignment = input.preferences.alignment,
            accent = input.accent,
            mirrored = input.viewport.mirrored,
            date = date,
            scrim = ClockScrim(alpha = 0.14f, paddingDp = 14f),
            fontFeatureSettings = "tnum",
            cursorAnimates = false,
            sizeScale = s,
            telemetry = input.telemetry,
        )
    }

    @Composable
    override fun Render(time: ClockTimeState, tokens: ClockTokens) {
        val timeStyle = rememberClockTextStyle(tokens)
        val s = tokens.sizeScale
        val metaStyle = rememberClockTextStyle(
            tokens = tokens,
            fontFamily = PromptMono,
            fontWeight = FontWeight.Normal,
            fontSizeSp = 10.5f * s,
            letterSpacingSp = 0.65f * s,
            lineHeightSp = 14f * s,
            alpha = 1f,
            color = Tuning.TelemetrySage.copy(alpha = 0.88f),
            shadowSpec = tokens.date?.textShadow ?: tokens.textShadow,
        )
        val alignment = when {
            tokens.alignment == ClockAlignment.Center -> Alignment.CenterHorizontally
            tokens.mirrored -> Alignment.End
            else -> Alignment.Start
        }
        val telemetry = tokens.telemetry
        val dateText = tokens.date?.displayText(time)
        val temperature = telemetry.temperatureC?.let {
            WeatherMath.formatShortTemperature(it, telemetry.temperatureUnit)
        }
        val load = SystemStatusMath.formatLoadAverage(telemetry.loadAverage)?.let {
            axylString(R.string.readout_load, it)
        }
        val memory = telemetry.memoryUsedPercent?.let {
            axylString(R.string.readout_memory, it.coerceIn(0, 100))
        }
        val alarm = telemetry.nextAlarmMillis?.let { trigger ->
            val hourFormat = if (time.is24Hour) ClockHourFormat.Hour24 else ClockHourFormat.Hour12
            val formatted = AlarmMath.format(
                triggerMillis = trigger,
                nowMillis = time.nowMillis,
                hourFormat = hourFormat,
                system24Hour = time.is24Hour,
            )
            axylString(R.string.readout_alarm, formatted.time)
        }
        val battery = telemetry.batteryPercent?.let { axylString(R.string.readout_battery, it) }
        val primary = listOfNotNull(dateText, temperature).joinToString(" | ")
        val secondary = listOfNotNull(load ?: memory, alarm, battery).joinToString(" | ")

        ClockStyledContent(tokens) {
            Column(horizontalAlignment = alignment) {
                val clockDescription = axylString(R.string.clock_time_accessibility, axylString(R.string.clock_style_name_terminal), time.timeText)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .semantics { contentDescription = clockDescription }
                        .clockTimeInteraction(),
                ) {
                    Text(
                        text = time.paddedHour,
                        style = timeStyle,
                        color = tokens.color.copy(alpha = tokens.color.alpha * tokens.alpha),
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = ":",
                        style = timeStyle,
                        color = tokens.color.copy(alpha = 0.42f * tokens.alpha),
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = time.paddedMinute,
                        style = timeStyle,
                        color = tokens.color.copy(alpha = tokens.color.alpha * tokens.alpha),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (primary.isNotEmpty() || secondary.isNotEmpty()) {
                    Spacer(Modifier.height((2f * s).dp))
                    Column(
                        horizontalAlignment = alignment,
                        modifier = Modifier.clockDateInteraction(),
                    ) {
                        if (primary.isNotEmpty()) {
                            Text(
                                text = primary,
                                style = metaStyle,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        if (primary.isNotEmpty() && secondary.isNotEmpty()) {
                            Spacer(Modifier.height((1f * s).dp))
                        }
                        if (secondary.isNotEmpty()) {
                            Text(
                                text = secondary,
                                style = metaStyle,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}
