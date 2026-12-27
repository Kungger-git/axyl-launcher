package dev.axyl.launcher.clock

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Immutable wall-clock snapshot shared by the Home clock and every picker preview.
 * The clock updates once per minute; styles never own a timer.
 */
data class ClockTimeState(
    val nowMillis: Long,
    val zone: ZoneId,
    val locale: Locale,
    val is24Hour: Boolean,
) {
    val dateTime: ZonedDateTime = Instant.ofEpochMilli(nowMillis).atZone(zone)
    val year: Int = dateTime.year
    val month: Int = dateTime.monthValue
    val day: Int = dateTime.dayOfMonth
    val hour: Int = dateTime.hour
    val minute: Int = dateTime.minute
    val second: Int = dateTime.second

    /** 1..12 in 12-hour mode, 0..23 in 24-hour mode. */
    val displayHour: Int = if (is24Hour) hour else hour % 12

    val minuteOfDay: Int = hour * 60 + minute

    val timeText: String = if (is24Hour) {
        "%02d:%02d".format(Locale.ROOT, hour, minute)
    } else {
        "%d:%02d".format(Locale.ROOT, if (displayHour == 0) 12 else displayHour, minute)
    }

    val dateText: String = dateTime.format(DateTimeFormatter.ofPattern("EEE, MMM d", locale))
    val isoDate: String = dateTime.format(DateTimeFormatter.ISO_LOCAL_DATE)

    /** Used when a style needs a strictly square 2-digit hour, e.g. stacked poster layouts. */
    val paddedHour: String = "%02d".format(
        Locale.ROOT,
        if (is24Hour) hour else if (displayHour == 0) 12 else displayHour,
    )
    val paddedMinute: String = "%02d".format(Locale.ROOT, minute)
}

/**
 * Splits a [ClockTimeState] into English word-clock parts:
 * `six / twenty nine`, and `six / o'clock` exactly on the hour.
 */
data class ClockWords(val hour: String, val minute: String)

object ClockWordFormatter {
    private val ones = arrayOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
        "seventeen", "eighteen", "nineteen",
    )
    private val tens = arrayOf("", "", "twenty", "thirty", "forty", "fifty")

    fun words(time: ClockTimeState): ClockWords {
        val hourValue = if (time.is24Hour) time.hour else time.displayHour.let { if (it == 0) 12 else it }
        return ClockWords(
            hour = underSixty(hourValue),
            minute = minuteWords(time.minute),
        )
    }

    private fun minuteWords(minute: Int): String {
        if (minute == 0) return "o'clock"
        if (minute < 10) return "oh ${ones[minute]}"
        return underSixty(minute)
    }

    private fun underSixty(value: Int): String {
        if (value < 20) return ones[value.coerceIn(0, 19)]
        val ten = tens[(value / 10).coerceIn(2, 5)]
        val one = value % 10
        return if (one == 0) ten else "$ten ${ones[one]}"
    }
}
