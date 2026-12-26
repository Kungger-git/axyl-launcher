package dev.axyl.launcher.alarm

import dev.axyl.launcher.data.ClockHourFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.TimeZone

/** Formatted next-alarm time plus an optional relative day hint (null when it fires today). */
data class AlarmText(
    val time: String,
    val dayHint: String?,
)

/** Pure next-alarm formatting respecting the device 12/24-hour display choice. */
object AlarmMath {
    fun format(
        triggerMillis: Long,
        nowMillis: Long,
        hourFormat: ClockHourFormat,
        system24Hour: Boolean,
        zone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.US,
    ): AlarmText {
        val use24 = when (hourFormat) {
            ClockHourFormat.Hour24 -> true
            ClockHourFormat.Hour12 -> false
            ClockHourFormat.System -> system24Hour
        }
        val zoneId: ZoneId = zone.toZoneId()
        val trigger = Instant.ofEpochMilli(triggerMillis).atZone(zoneId)
        val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val displayHour = if (use24) trigger.hour else ((trigger.hour + 11) % 12) + 1
        val time = String.format(Locale.US, if (use24) "%02d:%02d" else "%d:%02d", displayHour, trigger.minute)
        val dayDiff = ChronoUnit.DAYS.between(now.toLocalDate(), trigger.toLocalDate())
        val hint = when {
            dayDiff <= 0L -> null
            dayDiff == 1L -> "Tomorrow"
            dayDiff in 2L..7L -> trigger.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
            else -> "${trigger.month.getDisplayName(TextStyle.SHORT, locale)} ${trigger.dayOfMonth}"
        }
        return AlarmText(time = time, dayHint = hint)
    }
}
