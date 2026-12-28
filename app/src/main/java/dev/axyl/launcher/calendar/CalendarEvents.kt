package dev.axyl.launcher.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import dev.axyl.launcher.data.ClockHourFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.TimeZone

data class AgendaGroup(
    val epochDay: Long,
    val header: String,
    val events: List<CalendarEvent>,
)

data class CalendarEvent(
    val id: Long,
    val title: String,
    val beginMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val location: String?,
    val color: Int?,
)

/** Pure event formatting helpers (unit tested on the JVM). */
object CalendarMath {
    fun timeLabel(
        beginMillis: Long,
        allDay: Boolean,
        hourFormat: ClockHourFormat,
        system24Hour: Boolean,
        nowMillis: Long,
        zone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.US,
        allDayLabel: String = "All day",
        tomorrowLabel: String = "Tomorrow",
    ): String {
        if (allDay) return allDayLabel
        val use24 = when (hourFormat) {
            ClockHourFormat.Hour24 -> true
            ClockHourFormat.Hour12 -> false
            ClockHourFormat.System -> system24Hour
        }
        val zoneId = zone.toZoneId()
        val begin = Instant.ofEpochMilli(beginMillis).atZone(zoneId)
        val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val displayHour = if (use24) begin.hour else ((begin.hour + 11) % 12) + 1
        val clock = String.format(Locale.US, if (use24) "%02d:%02d" else "%d:%02d", displayHour, begin.minute)
        val dayDiff = ChronoUnit.DAYS.between(now.toLocalDate(), begin.toLocalDate())
        return when {
            dayDiff == 0L -> clock
            dayDiff == 1L -> "$tomorrowLabel $clock"
            dayDiff in 2L..7L -> "${begin.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)} $clock"
            else -> "${begin.month.getDisplayName(TextStyle.SHORT, locale)} ${begin.dayOfMonth} $clock"
        }
    }

    fun line(
        event: CalendarEvent,
        hourFormat: ClockHourFormat,
        system24Hour: Boolean,
        nowMillis: Long,
        zone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.US,
        allDayLabel: String = "All day",
        tomorrowLabel: String = "Tomorrow",
    ): String = "${timeLabel(event.beginMillis, event.allDay, hourFormat, system24Hour, nowMillis, zone, locale, allDayLabel, tomorrowLabel)} · ${event.title}"

    /** "All day" or the bare clock time used under a Today day header. */
    fun timeOfDay(
        beginMillis: Long,
        allDay: Boolean,
        hourFormat: ClockHourFormat,
        system24Hour: Boolean,
        zone: TimeZone = TimeZone.getDefault(),
        allDayLabel: String = "All day",
    ): String {
        if (allDay) return allDayLabel
        val use24 = when (hourFormat) {
            ClockHourFormat.Hour24 -> true
            ClockHourFormat.Hour12 -> false
            ClockHourFormat.System -> system24Hour
        }
        val begin = Instant.ofEpochMilli(beginMillis).atZone(zone.toZoneId())
        val displayHour = if (use24) begin.hour else ((begin.hour + 11) % 12) + 1
        return String.format(Locale.US, if (use24) "%02d:%02d" else "%d:%02d", displayHour, begin.minute)
    }

    /** Day header for the Today agenda: "Today", "Tomorrow" or "Thu, Mar 12". */
    fun dayHeader(
        epochDay: Long,
        todayEpochDay: Long,
        locale: Locale = Locale.US,
        todayLabel: String = "Today",
        tomorrowLabel: String = "Tomorrow",
    ): String {
        val date = LocalDate.ofEpochDay(epochDay)
        return when (epochDay - todayEpochDay) {
            0L -> todayLabel
            1L -> tomorrowLabel
            else -> {
                val weekday = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
                val month = date.month.getDisplayName(TextStyle.SHORT, locale)
                "$weekday, $month ${date.dayOfMonth}"
            }
        }
    }

    /** Keeps upcoming events (not yet ended), sorts by start time and applies the 20-event cap. */
    fun upcoming(
        events: List<CalendarEvent>,
        nowMillis: Long,
        limit: Int = dev.axyl.launcher.Tuning.TodayEventLimit,
    ): List<CalendarEvent> {
        if (limit <= 0) return emptyList()
        return events.asSequence()
            .filter { it.allDay || it.endMillis >= nowMillis }
            .sortedWith(compareBy<CalendarEvent> { it.beginMillis }.thenBy { it.id })
            .take(limit)
            .toList()
    }

    /** Groups upcoming events by local calendar day, preserving chronological order. */
    fun groupByDay(
        events: List<CalendarEvent>,
        nowMillis: Long,
        limit: Int = dev.axyl.launcher.Tuning.TodayEventLimit,
        zone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.US,
        todayLabel: String = "Today",
        tomorrowLabel: String = "Tomorrow",
    ): List<AgendaGroup> {
        val zoneId = zone.toZoneId()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate().toEpochDay()
        val upcoming = upcoming(events, nowMillis, limit)
        val grouped = LinkedHashMap<Long, MutableList<CalendarEvent>>()
        for (event in upcoming) {
            // CalendarContract stores all-day events at UTC midnight, so use UTC for their day.
            val eventZone = if (event.allDay) ZoneOffset.UTC else zoneId
            val day = Instant.ofEpochMilli(event.beginMillis).atZone(eventZone).toLocalDate().toEpochDay()
            grouped.getOrPut(day) { ArrayList() }.add(event)
        }
        return grouped.map { (day, list) ->
            AgendaGroup(
                epochDay = day,
                header = dayHeader(day, today, locale, todayLabel, tomorrowLabel),
                events = list,
            )
        }
    }

    /** Epoch day of "today" in a zone, for weather forecast day labels. */
    fun todayEpochDay(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().toEpochDay()
}

object CalendarEvents {
    suspend fun query(context: Context, nowMillis: Long, lookaheadDays: Int, limit: Int): List<CalendarEvent> {
        if (context.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        val endMillis = nowMillis + lookaheadDays.toLong() * 24L * 60L * 60L * 1000L
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, nowMillis)
        ContentUris.appendId(builder, endMillis)
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.CALENDAR_COLOR,
        )
        val selection = "${CalendarContract.Instances.VISIBLE} = 1"
        val sort = "${CalendarContract.Instances.BEGIN} ASC"
        val result = ArrayList<CalendarEvent>()
        try {
            context.contentResolver.query(builder.build(), projection, selection, null, sort)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                val locationIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)
                val colorIdx = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_COLOR)
                while (cursor.moveToNext() && result.size < limit) {
                    val title = cursor.getString(titleIdx)?.trim().orEmpty().ifEmpty { "(No title)" }
                    result += CalendarEvent(
                        id = cursor.getLong(idIdx),
                        title = title,
                        beginMillis = cursor.getLong(beginIdx),
                        endMillis = cursor.getLong(endIdx),
                        allDay = cursor.getInt(allDayIdx) != 0,
                        location = if (locationIdx >= 0 && !cursor.isNull(locationIdx)) cursor.getString(locationIdx) else null,
                        color = if (colorIdx >= 0 && !cursor.isNull(colorIdx)) cursor.getInt(colorIdx) else null,
                    )
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return result
    }
}
