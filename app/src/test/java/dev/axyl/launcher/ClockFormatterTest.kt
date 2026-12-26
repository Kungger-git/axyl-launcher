package dev.axyl.launcher

import dev.axyl.launcher.data.ClockHourFormat
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

class ClockFormatterTest {
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        GregorianCalendar(utc, Locale.US).apply {
            clear()
            set(year, month, day, hour, minute, 0)
        }.timeInMillis

    @Test
    fun `24 hour clock keeps leading zero and US date matches reference`() {
        val text = ClockFormatter.format(
            nowMillis = millis(2026, Calendar.DECEMBER, 26, 7, 5),
            is24Hour = true,
            locale = Locale.US,
            zone = utc,
        )
        assertEquals("07:05", text.time)
        assertEquals("Sat, Dec 26", text.date)
    }

    @Test
    fun `12 hour clock omits leading zero and AM PM suffix`() {
        val afternoon = ClockFormatter.format(
            nowMillis = millis(2026, Calendar.DECEMBER, 26, 12, 56),
            is24Hour = false,
            locale = Locale.US,
            zone = utc,
        )
        assertEquals("12:56", afternoon.time)
        assertEquals("Sat, Dec 26", afternoon.date)

        val evening = ClockFormatter.format(
            nowMillis = millis(2026, Calendar.DECEMBER, 26, 19, 7),
            is24Hour = false,
            locale = Locale.US,
            zone = utc,
        )
        assertEquals("7:07", evening.time)
    }

    @Test
    fun `midnight is 12 05 in 12 hour mode and 00 05 in 24 hour mode`() {
        val instant = millis(2026, Calendar.DECEMBER, 27, 0, 5)
        assertEquals("12:05", ClockFormatter.format(instant, false, Locale.US, utc).time)
        assertEquals("00:05", ClockFormatter.format(instant, true, Locale.US, utc).time)
    }

    @Test
    fun `explicit 12 or 24 hour override wins over the system flag`() {
        val morning = millis(2026, Calendar.DECEMBER, 26, 7, 5)
        val evening = millis(2026, Calendar.DECEMBER, 26, 19, 7)
        assertEquals("7:05", ClockFormatter.format(morning, true, Locale.US, utc, ClockHourFormat.Hour12).time)
        assertEquals("07:05", ClockFormatter.format(morning, false, Locale.US, utc, ClockHourFormat.Hour24).time)
        assertEquals("7:07", ClockFormatter.format(evening, true, Locale.US, utc, ClockHourFormat.Hour12).time)
        assertEquals("19:07", ClockFormatter.format(evening, false, Locale.US, utc, ClockHourFormat.Hour24).time)
        assertEquals("07:05", ClockFormatter.format(morning, true, Locale.US, utc, ClockHourFormat.System).time)
        assertEquals("7:05", ClockFormatter.format(morning, false, Locale.US, utc, ClockHourFormat.System).time)
    }

    @Test
    fun `date follows the supplied time zone`() {
        val instant = millis(2026, Calendar.DECEMBER, 26, 20, 0)
        val india = TimeZone.getTimeZone("GMT+05:30")
        val text = ClockFormatter.format(instant, true, Locale.US, india)
        assertEquals("01:30", text.time)
        assertEquals("Sun, Dec 27", text.date)
    }
}
