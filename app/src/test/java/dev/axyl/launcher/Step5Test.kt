package dev.axyl.launcher

import dev.axyl.launcher.calendar.CalendarEvent
import dev.axyl.launcher.calendar.CalendarMath
import dev.axyl.launcher.data.ClockHourFormat
import dev.axyl.launcher.data.CustomizationRules
import dev.axyl.launcher.data.TemperatureUnit
import dev.axyl.launcher.weather.WeatherKind
import dev.axyl.launcher.weather.WeatherMath
import dev.axyl.launcher.widgets.WidgetOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

class Step5Test {
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Long =
        java.time.ZonedDateTime.of(year, month, day, hour, minute, 0, 0, java.time.ZoneOffset.UTC)
            .toInstant().toEpochMilli()

    @Test
    fun `temperature unit resolves and sanitizes widget ids`() {
        assertEquals(TemperatureUnit.Celsius, CustomizationRules.temperatureUnitOrNull("c"))
        assertEquals(TemperatureUnit.Fahrenheit, CustomizationRules.temperatureUnitOrNull("f"))
        assertNull(CustomizationRules.temperatureUnitOrNull("k"))
        assertNull(CustomizationRules.temperatureUnitOrNull(null))

        assertEquals(listOf(4, 9, 2), CustomizationRules.sanitizeWidgetIds(listOf(4, -1, 0, 9, 4, 2)))
        assertEquals(emptyList<Int>(), CustomizationRules.sanitizeWidgetIds(listOf(-5, 0)))
    }

    @Test
    fun `weather conversion rounds sensibly in both units`() {
        assertEquals(21, WeatherMath.convert(20.6, TemperatureUnit.Celsius))
        assertEquals(69, WeatherMath.convert(20.6, TemperatureUnit.Fahrenheit))
        assertEquals(0, WeatherMath.convert(-0.4, TemperatureUnit.Celsius))
        assertEquals(32, WeatherMath.convert(0.0, TemperatureUnit.Fahrenheit))
        assertEquals(212, WeatherMath.convert(100.0, TemperatureUnit.Fahrenheit))

        assertEquals("21°C", WeatherMath.formatTemperature(20.6, TemperatureUnit.Celsius))
        assertEquals("69°F", WeatherMath.formatTemperature(20.6, TemperatureUnit.Fahrenheit))
    }

    @Test
    fun `wmo weather codes map to labels and glyph kinds`() {
        assertEquals("Clear sky", WeatherMath.describe(0))
        assertEquals("Partly cloudy", WeatherMath.describe(2))
        assertEquals("Fog", WeatherMath.describe(48))
        assertEquals("Rain showers", WeatherMath.describe(81))
        assertEquals("Snow", WeatherMath.describe(73))
        assertEquals("Thunderstorm, hail", WeatherMath.describe(99))
        assertEquals("Cloudy", WeatherMath.describe(1234))

        assertEquals(WeatherKind.Clear, WeatherMath.kind(1))
        assertEquals(WeatherKind.Cloudy, WeatherMath.kind(3))
        assertEquals(WeatherKind.Fog, WeatherMath.kind(45))
        assertEquals(WeatherKind.Rain, WeatherMath.kind(65))
        assertEquals(WeatherKind.Rain, WeatherMath.kind(80))
        assertEquals(WeatherKind.Snow, WeatherMath.kind(85))
        assertEquals(WeatherKind.Storm, WeatherMath.kind(96))
    }

    @Test
    fun `battery percent converts level and scale with bounds`() {
        assertEquals(84, WeatherMath.batteryPercent(84, 100))
        assertEquals(50, WeatherMath.batteryPercent(1, 2))
        assertEquals(67, WeatherMath.batteryPercent(2, 3))
        assertEquals(100, WeatherMath.batteryPercent(120, 100))
        assertEquals(0, WeatherMath.batteryPercent(0, 100))
        assertNull(WeatherMath.batteryPercent(-1, 100))
        assertNull(WeatherMath.batteryPercent(50, 0))
    }

    @Test
    fun `calendar time labels handle today tomorrow weekday and date`() {
        val now = millis(2026, 3, 10, 10, 0) // Tuesday

        assertEquals("14:30", CalendarMath.timeLabel(millis(2026, 3, 10, 14, 30), false, ClockHourFormat.Hour24, false, now, utc, Locale.US))
        assertEquals("2:30", CalendarMath.timeLabel(millis(2026, 3, 10, 14, 30), false, ClockHourFormat.Hour12, true, now, utc, Locale.US))
        assertEquals("14:05", CalendarMath.timeLabel(millis(2026, 3, 10, 14, 5), false, ClockHourFormat.System, true, now, utc, Locale.US))
        assertEquals("2:05", CalendarMath.timeLabel(millis(2026, 3, 10, 14, 5), false, ClockHourFormat.System, false, now, utc, Locale.US))
        assertEquals("00:05", CalendarMath.timeLabel(millis(2026, 3, 10, 0, 5), false, ClockHourFormat.Hour24, false, now, utc, Locale.US))
        assertEquals("12:05", CalendarMath.timeLabel(millis(2026, 3, 10, 0, 5), false, ClockHourFormat.Hour12, false, now, utc, Locale.US))
        assertEquals("All day", CalendarMath.timeLabel(millis(2026, 3, 10, 0, 0), true, ClockHourFormat.Hour24, true, now, utc, Locale.US))
        assertEquals("Tomorrow 09:05", CalendarMath.timeLabel(millis(2026, 3, 11, 9, 5), false, ClockHourFormat.Hour24, true, now, utc, Locale.US))
        assertEquals("Thu 09:05", CalendarMath.timeLabel(millis(2026, 3, 12, 9, 5), false, ClockHourFormat.Hour24, true, now, utc, Locale.US))
        assertEquals("Mar 20 09:05", CalendarMath.timeLabel(millis(2026, 3, 20, 9, 5), false, ClockHourFormat.Hour24, true, now, utc, Locale.US))
    }

    @Test
    fun `calendar labels work across a year boundary`() {
        val newYearNow = millis(2026, 12, 31, 20, 0)
        assertEquals("Sat 08:00", CalendarMath.timeLabel(millis(2027, 1, 2, 8, 0), false, ClockHourFormat.Hour24, true, newYearNow, utc, Locale.US))
        assertEquals("Tomorrow 09:15", CalendarMath.timeLabel(millis(2027, 1, 1, 9, 15), false, ClockHourFormat.Hour24, true, newYearNow, utc, Locale.US))
    }

    @Test
    fun `calendar event line joins time and title`() {
        val now = millis(2026, 3, 10, 10, 0)
        val event = CalendarEvent(
            id = 1,
            title = "Design review",
            beginMillis = millis(2026, 3, 10, 16, 0),
            endMillis = millis(2026, 3, 10, 17, 0),
            allDay = false,
            location = "Room 2",
            color = 0xFF4F6FCF.toInt(),
        )
        assertEquals(
            "16:00 · Design review",
            CalendarMath.line(event, ClockHourFormat.Hour24, true, now, utc, Locale.US),
        )
    }

    @Test
    fun `widget order moves clamps and ignores unknown ids`() {
        val ids = listOf(3, 5, 8)
        assertEquals(listOf(5, 3, 8), WidgetOrder.move(ids, 3, 1))
        assertEquals(listOf(3, 8, 5), WidgetOrder.move(ids, 5, 1))
        assertEquals(ids, WidgetOrder.move(ids, 3, -1))
        assertEquals(ids, WidgetOrder.move(ids, 8, 1))
        assertEquals(ids, WidgetOrder.move(ids, 99, 1))
        assertEquals(listOf(8, 3, 5), WidgetOrder.move(ids, 8, -5))
        assertEquals(emptyList<Int>(), WidgetOrder.move(emptyList(), 1, 1))
    }
}
