package dev.axyl.launcher

import android.content.Context
import android.text.format.DateFormat
import dev.axyl.launcher.data.ClockHourFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class ClockText(val time: String, val date: String)

/** Time (two digits in 24 h mode, no AM/PM suffix in 12 h mode) and locale-aware date. */
object ClockFormatter {
    fun now(context: Context, hourFormat: ClockHourFormat = ClockHourFormat.System): ClockText = format(
        nowMillis = System.currentTimeMillis(),
        is24Hour = is24Hour(context, hourFormat),
        locale = Locale.getDefault(),
        zone = TimeZone.getDefault(),
    )

    fun is24Hour(context: Context, hourFormat: ClockHourFormat): Boolean = when (hourFormat) {
        ClockHourFormat.System -> DateFormat.is24HourFormat(context)
        ClockHourFormat.Hour12 -> false
        ClockHourFormat.Hour24 -> true
    }

    fun format(
        nowMillis: Long,
        is24Hour: Boolean,
        locale: Locale,
        zone: TimeZone,
        hourFormat: ClockHourFormat = if (is24Hour) ClockHourFormat.Hour24 else ClockHourFormat.Hour12,
    ): ClockText {
        val instant = Date(nowMillis)
        val use24 = when (hourFormat) {
            ClockHourFormat.System -> is24Hour
            ClockHourFormat.Hour12 -> false
            ClockHourFormat.Hour24 -> true
        }
        val timePattern = if (use24) "HH:mm" else "h:mm"
        val time = SimpleDateFormat(timePattern, locale).apply { timeZone = zone }.format(instant)
        val date = SimpleDateFormat("EEE, MMM d", locale).apply { timeZone = zone }.format(instant)
        return ClockText(time = time, date = date)
    }
}
