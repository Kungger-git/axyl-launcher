package dev.axyl.launcher

import dev.axyl.launcher.alarm.AlarmMath
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.apps.AppIndexer
import dev.axyl.launcher.apps.ShortcutLabels
import dev.axyl.launcher.calendar.CalendarEvent
import dev.axyl.launcher.calendar.CalendarMath
import dev.axyl.launcher.data.ClockHourFormat
import dev.axyl.launcher.data.TemperatureUnit
import dev.axyl.launcher.notifications.NotificationCenter
import dev.axyl.launcher.notifications.NotificationCounter
import dev.axyl.launcher.notifications.NotificationRecord
import dev.axyl.launcher.notifications.NotificationRules
import dev.axyl.launcher.search.Calculator
import dev.axyl.launcher.search.SearchEngine
import dev.axyl.launcher.search.SearchMatcher
import dev.axyl.launcher.search.SearchText
import dev.axyl.launcher.search.SettingsShortcuts
import dev.axyl.launcher.weather.DailyForecast
import dev.axyl.launcher.weather.HourlyForecast
import dev.axyl.launcher.weather.WeatherMath
import dev.axyl.launcher.widgets.WidgetSearch
import dev.axyl.launcher.widgets.WidgetSizing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import java.util.TimeZone

class TierATest {
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")
    private val utcZone: ZoneId = ZoneOffset.UTC

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Long =
        java.time.ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZoneOffset.UTC)
            .toInstant().toEpochMilli()

    private fun entry(label: String, packageName: String, className: String = ".Main"): AppEntry = AppEntry(
        packageName = packageName,
        className = className,
        label = label,
        initial = AppIndexer.initialOf(label),
        sortKey = AppIndexer.sortKey(label),
        firstInstallTime = 0L,
    )

    // ---------------------------------------------------------------- A1 search

    @Test
    fun `search text normalization is case and diacritic insensitive`() {
        assertEquals("cafe notes", SearchText.normalize("  Café   Notes "))
        assertEquals(listOf("cafe", "notes"), SearchText.words(SearchText.normalize("Café Notes")))
        assertEquals("cn", SearchText.initials("cafe notes"))
    }

    @Test
    fun `search ranking orders prefix word prefix substring initials then package`() {
        assertEquals(SearchMatcher.RankPrefix, SearchMatcher.rank("Maps", "com.maps", "map"))
        assertEquals(SearchMatcher.RankWordPrefix, SearchMatcher.rank("Google Maps", "com.google", "map"))
        assertEquals(SearchMatcher.RankSubstring, SearchMatcher.rank("Roadmap", "com.road", "map"))
        assertEquals(SearchMatcher.RankInitials, SearchMatcher.rank("My App", "com.example.myapp", "ma"))
        assertEquals(SearchMatcher.RankPackage, SearchMatcher.rank("Zeta", "com.example.map", "map"))
        assertEquals(SearchMatcher.NoMatch, SearchMatcher.rank("Chrome", "com.android.chrome", "zz"))
        assertEquals(SearchMatcher.RankPrefix, SearchMatcher.rank("Café", "com.cafe", "cafe"))

        val apps = listOf(
            entry("Zeta", "com.example.map"),
            entry("My App Place", "com.example.myapp"),
            entry("Roadmap", "com.road"),
            entry("Google Maps", "com.google"),
            entry("Maps", "com.maps"),
        )
        val ranked = SearchMatcher.search(apps, "map")
        assertEquals(listOf("Maps", "Google Maps", "Roadmap", "My App Place", "Zeta"), ranked.map { it.label })
    }

    @Test
    fun `search matches initials and package and caps visible app results`() {
        assertEquals(SearchMatcher.RankInitials, SearchMatcher.rank("Google Maps", "com.google.maps", "gm"))
        assertEquals(SearchMatcher.RankPackage, SearchMatcher.rank("Alpha", "com.acme.alpha", "acme"))
        val many = (1..12).map { entry("Alpha $it", "com.test.alpha$it", ".Main$it") }
        val results = SearchMatcher.search(many, "alpha")
        assertEquals(Tuning.SearchMaxAppResults, results.size)
        assertEquals(8, results.size)
    }

    @Test
    fun `search engine orders apps calculator settings and web fallback`() {
        val apps = listOf(entry("Wi-Fi", "com.android.wifi"))
        val results = SearchEngine.build("wifi", apps)
        assertEquals(listOf("Wi-Fi"), results.apps.map { it.label })
        assertNull(results.calculator)
        assertEquals("Wi-Fi", results.settings.firstOrNull()?.label)
        assertEquals("wifi", results.webQuery)

        val calc = SearchEngine.build("2+2", apps)
        assertEquals("4", calc.calculator)
        assertTrue(calc.apps.isEmpty())
        assertTrue(calc.settings.isEmpty())
        assertEquals("2+2", calc.webQuery)

        val blank = SearchEngine.build("   ", apps)
        assertTrue(blank.apps.isEmpty())
        assertNull(blank.calculator)
        assertTrue(blank.settings.isEmpty())
        assertNull(blank.webQuery)
    }

    // ---------------------------------------------------------------- A1 calculator

    @Test
    fun `calculator handles precedence parentheses unary and powers`() {
        assertEquals("7", Calculator.evaluate("1+2*3"))
        assertEquals("9", Calculator.evaluate("(1+2)*3"))
        assertEquals("2.5", Calculator.evaluate("10/4"))
        assertEquals("1", Calculator.evaluate("5%2"))
        assertEquals("512", Calculator.evaluate("2^3^2"))
        assertEquals("-4", Calculator.evaluate("-2^2"))
        assertEquals("0.25", Calculator.evaluate("2^-2"))
        assertEquals("14", Calculator.evaluate("2 + 3 * 4"))
        assertEquals("12", Calculator.evaluate("--6*2"))
    }

    @Test
    fun `calculator formats decimals cleanly and avoids absurd exponents`() {
        assertEquals("0.3", Calculator.evaluate("0.1+0.2"))
        assertEquals("42", Calculator.evaluate("40+2"))
        assertEquals("0", Calculator.evaluate("0*-0"))
        assertEquals("1E20", Calculator.format(1e20))
        assertEquals("1E-10", Calculator.format(1e-10))
        assertNotNull(Calculator.format(123456789.0))
    }

    @Test
    fun `calculator rejects invalid input division by zero and non arithmetic`() {
        assertNull(Calculator.evaluate(""))
        assertNull(Calculator.evaluate("abc"))
        assertNull(Calculator.evaluate("1/0"))
        assertNull(Calculator.evaluate("2%0"))
        assertNull(Calculator.evaluate("1+"))
        assertNull(Calculator.evaluate("(1+2"))
        assertNull(Calculator.evaluate("1..2"))
        assertNull(Calculator.evaluate("5"))
        assertNull(Calculator.evaluate("2^1024"))
    }

    @Test
    fun `settings shortcuts filter by labels and keywords`() {
        assertEquals("Wi-Fi", SettingsShortcuts.filter("wifi").first().label)
        assertEquals("Battery", SettingsShortcuts.filter("bat").first().label)
        assertEquals("Lock screen", SettingsShortcuts.filter("lock").first().label)
        assertEquals("Bluetooth", SettingsShortcuts.filter("blue").first().label)
        assertEquals("Accessibility", SettingsShortcuts.filter("access").first().label)
        assertEquals("About phone", SettingsShortcuts.filter("software").first().label)
        assertTrue(SettingsShortcuts.filter("zzzz").isEmpty())
        assertTrue(SettingsShortcuts.filter("  ").isEmpty())
        assertTrue(SettingsShortcuts.all.size in 10..11)
    }

    // ---------------------------------------------------------------- A2 notifications

    @Test
    fun `notification counts exclude group summaries and ongoing events and dedupe keys`() {
        val records = listOf(
            NotificationRecord("k1", "pkg.a", 0),
            NotificationRecord("k1", "pkg.a", 0),
            NotificationRecord("k2", "pkg.a", NotificationRules.FLAG_ONGOING_EVENT),
            NotificationRecord("k3", "pkg.a", NotificationRules.FLAG_GROUP_SUMMARY),
            NotificationRecord("k4", "pkg.b", 0),
            NotificationRecord("k5", "pkg.b", 0x10),
            NotificationRecord("k6", "pkg.b", NotificationRules.FLAG_ONGOING_EVENT or 0x10),
            NotificationRecord("", "pkg.b", 0),
            NotificationRecord("k7", "", 0),
        )
        assertEquals(mapOf("pkg.a" to 1, "pkg.b" to 2), NotificationRules.counts(records))
        assertFalse(NotificationRules.isCounted(records[2]))
        assertFalse(NotificationRules.isCounted(records[3]))
        assertTrue(NotificationRules.isCounted(records[0]))
    }

    @Test
    fun `notification counter updates and formats badge counts`() {
        val counter = NotificationCounter()
        counter.put(NotificationRecord("k1", "pkg.a", 0))
        counter.put(NotificationRecord("k2", "pkg.a", 0))
        counter.put(NotificationRecord("k3", "pkg.b", 0))
        assertEquals(mapOf("pkg.a" to 2, "pkg.b" to 1), counter.counts())
        counter.remove("k2")
        assertEquals(mapOf("pkg.a" to 1, "pkg.b" to 1), counter.counts())
        counter.replaceAll(listOf(NotificationRecord("k4", "pkg.c", 0)))
        assertEquals(mapOf("pkg.c" to 1), counter.counts())
        counter.clear()
        assertTrue(counter.counts().isEmpty())
        NotificationCenter.clear()
        assertTrue(NotificationCenter.counts.value.isEmpty())

        assertNull(NotificationRules.formatCount(0))
        assertEquals("1", NotificationRules.formatCount(1))
        assertEquals("99", NotificationRules.formatCount(99))
        assertEquals("99+", NotificationRules.formatCount(100))
    }

    // ---------------------------------------------------------------- A3 shortcuts

    @Test
    fun `shortcut labels prefer short then long then neutral fallback`() {
        assertEquals("New note", ShortcutLabels.label(" New note ", "Create note"))
        assertEquals("Create note", ShortcutLabels.label("   ", " Create note "))
        assertEquals("Create note", ShortcutLabels.label(null, "Create note"))
        assertEquals("Shortcut", ShortcutLabels.label(null, null))
        assertEquals("Shortcut", ShortcutLabels.label("", "  "))
    }

    // ---------------------------------------------------------------- A4 weather

    @Test
    fun `open meteo parse extends hourly and daily blocks`() {
        val json = """
            {
              "current": {"temperature_2m": 20.4, "apparent_temperature": 21.0, "weather_code": 2, "is_day": 1},
              "hourly": {
                "time": ["2026-03-10T09:00", "2026-03-10T10:00", "bad", "2026-03-10T11:00"],
                "temperature_2m": [19.0, 20.0, 99.0, 21.0],
                "weather_code": [1, 2, 3, 61],
                "is_day": [1, 1, 1, 1]
              },
              "daily": {
                "time": ["2026-03-10", "2026-03-11", "2026-03-12"],
                "temperature_2m_max": [22.0, 23.0, 19.0],
                "temperature_2m_min": [12.0, 13.0, 11.0],
                "weather_code": [2, 3, 61]
              }
            }
        """.trimIndent()
        val snapshot = WeatherMath.parseOpenMeteo(json, millis(2026, 3, 10, 9, 30), utcZone)
        assertNotNull(snapshot)
        snapshot!!
        assertEquals(20.4, snapshot.temperatureC, 0.0001)
        assertEquals(2, snapshot.weatherCode)
        assertTrue(snapshot.isDay)
        assertEquals(3, snapshot.hourly.size)
        assertEquals(millis(2026, 3, 10, 9), snapshot.hourly[0].timeMillis)
        assertEquals(20.0, snapshot.hourly[1].temperatureC, 0.0001)
        assertEquals(3, snapshot.daily.size)
        assertEquals(22.0, snapshot.daily[0].highC, 0.0001)
        assertEquals(61, snapshot.daily[2].weatherCode)
    }

    @Test
    fun `open meteo parse degrades gracefully when hourly or daily arrays are missing`() {
        val base = """{"current":{"temperature_2m":18.0,"weather_code":0,"is_day":0}}"""
        val snapshot = WeatherMath.parseOpenMeteo(base, millis(2026, 3, 10, 9, 0), utcZone)
        assertNotNull(snapshot)
        assertEquals(18.0, snapshot!!.temperatureC, 0.0001)
        assertFalse(snapshot.isDay)
        assertTrue(snapshot.hourly.isEmpty())
        assertTrue(snapshot.daily.isEmpty())

        val malformed = """{"current":{"temperature_2m":18.0},"hourly":{"time":"oops"},"daily":{"time":["bad"],"temperature_2m_max":[1],"temperature_2m_min":[0]}}"""
        val partial = WeatherMath.parseOpenMeteo(malformed, millis(2026, 3, 10, 9, 0), utcZone)
        assertNotNull(partial)
        assertTrue(partial!!.hourly.isEmpty())
        assertTrue(partial.daily.isEmpty())
        assertNull(WeatherMath.parseOpenMeteo("not json", 0L, utcZone))
        assertNull(WeatherMath.parseOpenMeteo("""{"current":{}}""", 0L, utcZone))
    }

    @Test
    fun `weather hourly selection day labels and unit formatting`() {
        val now = millis(2026, 3, 10, 10, 25)
        val hourly = listOf(
            HourlyForecast(millis(2026, 3, 10, 8), 10.0, 0, true),
            HourlyForecast(millis(2026, 3, 10, 9), 11.0, 0, true),
            HourlyForecast(millis(2026, 3, 10, 10), 12.0, 1, true),
            HourlyForecast(millis(2026, 3, 10, 11), 13.0, 1, true),
            HourlyForecast(millis(2026, 3, 17, 11), 99.0, 1, true),
        )
        val hours = WeatherMath.upcomingHours(hourly, now, count = 3, zone = utcZone)
        assertEquals(listOf(12.0, 13.0, 99.0), hours.map { it.temperatureC })

        val daily = listOf(
            DailyForecast(millis(2026, 3, 9) / 86_400_000L, 5.0, 1.0, 0),
            DailyForecast(millis(2026, 3, 10) / 86_400_000L, 22.0, 12.0, 2),
            DailyForecast(millis(2026, 3, 11) / 86_400_000L, 23.0, 13.0, 3),
            DailyForecast(millis(2026, 3, 12) / 86_400_000L, 19.0, 11.0, 61),
        )
        val days = WeatherMath.nextDays(daily, now, count = 2, zone = utcZone)
        assertEquals(listOf(22.0, 23.0), days.map { it.highC })
        assertEquals("Today", WeatherMath.dayLabel(days[0].epochDay, days[0].epochDay))
        assertEquals("Tomorrow", WeatherMath.dayLabel(days[1].epochDay, days[0].epochDay))
        assertEquals("Thu", WeatherMath.dayLabel(days[1].epochDay + 1, days[0].epochDay))

        assertEquals("22° / 12°", WeatherMath.formatHighLow(22.0, 12.0, TemperatureUnit.Celsius))
        assertEquals("72° / 54°", WeatherMath.formatHighLow(22.0, 12.0, TemperatureUnit.Fahrenheit))
        assertEquals("12°", WeatherMath.formatShortTemperature(12.0, TemperatureUnit.Celsius))
        assertEquals("10:00", WeatherMath.hourLabel(millis(2026, 3, 10, 10), ClockHourFormat.Hour24, false, utcZone))
        assertEquals("10 AM", WeatherMath.hourLabel(millis(2026, 3, 10, 10), ClockHourFormat.Hour12, true, utcZone))
        assertEquals("12 AM", WeatherMath.hourLabel(millis(2026, 3, 10, 0), ClockHourFormat.Hour12, true, utcZone))
        assertEquals("12 PM", WeatherMath.hourLabel(millis(2026, 3, 10, 12), ClockHourFormat.Hour12, true, utcZone))
        assertEquals("14:00", WeatherMath.hourLabel(millis(2026, 3, 10, 14), ClockHourFormat.System, true, utcZone))
    }

    // ---------------------------------------------------------------- A4 agenda and alarm

    private fun event(
        id: Long,
        title: String,
        begin: Long,
        end: Long,
        allDay: Boolean = false,
        location: String? = null,
    ) = CalendarEvent(id, title, begin, end, allDay, location, null)

    @Test
    fun `agenda filters past events sorts and caps at twenty`() {
        val now = millis(2026, 3, 10, 10, 0)
        val events = ArrayList<CalendarEvent>()
        events += event(999, "Past", millis(2026, 3, 10, 8), millis(2026, 3, 10, 9))
        for (i in 1..25) {
            val begin = millis(2026, 3, 10, 11) + i * 60_000L
            events += event(i.toLong(), "Event $i", begin, begin + 30 * 60_000L)
        }
        events.shuffle()
        val upcoming = CalendarMath.upcoming(events, now, Tuning.TodayEventLimit)
        assertEquals(20, upcoming.size)
        assertEquals("Event 1", upcoming.first().title)
        assertTrue(upcoming.none { it.title == "Past" })

        val groups = CalendarMath.groupByDay(events, now, Tuning.TodayEventLimit, utc, Locale.US)
        assertEquals(1, groups.size)
        assertEquals("Today", groups[0].header)
        assertEquals(20, groups[0].events.size)
    }

    @Test
    fun `agenda groups events across days with today tomorrow and date headers`() {
        val now = millis(2026, 3, 10, 10, 0)
        val events = listOf(
            event(1, "Today A", millis(2026, 3, 10, 16), millis(2026, 3, 10, 17)),
            event(2, "Tomorrow A", millis(2026, 3, 11, 9), millis(2026, 3, 11, 10), location = "Room 2"),
            event(3, "Later", millis(2026, 3, 12, 14), millis(2026, 3, 12, 15)),
            event(4, "All day", millis(2026, 3, 11, 0), millis(2026, 3, 12, 0), allDay = true),
        )
        val groups = CalendarMath.groupByDay(events, now, Tuning.TodayEventLimit, utc, Locale.US)
        assertEquals(listOf("Today", "Tomorrow", "Thu, Mar 12"), groups.map { it.header })
        assertEquals(listOf("Today A"), groups[0].events.map { it.title })
        assertEquals(listOf("All day", "Tomorrow A"), groups[1].events.map { it.title })
        assertEquals("All day", CalendarMath.timeOfDay(millis(2026, 3, 11), true, ClockHourFormat.Hour24, true, utc))
        assertEquals("09:00", CalendarMath.timeOfDay(millis(2026, 3, 11, 9), false, ClockHourFormat.Hour24, false, utc))
        assertEquals("9:00", CalendarMath.timeOfDay(millis(2026, 3, 11, 9), false, ClockHourFormat.Hour12, true, utc))
        assertEquals("Tomorrow", CalendarMath.dayHeader(
            java.time.LocalDate.of(2026, 3, 11).toEpochDay(),
            java.time.LocalDate.of(2026, 3, 10).toEpochDay(),
        ))
    }

    @Test
    fun `next alarm formats 12 and 24 hour with relative day hints`() {
        val now = millis(2026, 3, 10, 20, 0) // Tuesday
        val today = AlarmMath.format(millis(2026, 3, 10, 22, 5), now, ClockHourFormat.Hour24, false, utc, Locale.US)
        assertEquals("22:05", today.time)
        assertNull(today.dayHint)
        val today12 = AlarmMath.format(millis(2026, 3, 10, 22, 5), now, ClockHourFormat.Hour12, true, utc, Locale.US)
        assertEquals("10:05", today12.time)
        assertNull(today12.dayHint)
        val system24 = AlarmMath.format(millis(2026, 3, 10, 7, 30), now, ClockHourFormat.System, true, utc, Locale.US)
        assertEquals("07:30", system24.time)

        val tomorrow = AlarmMath.format(millis(2026, 3, 11, 6, 45), now, ClockHourFormat.Hour24, true, utc, Locale.US)
        assertEquals("06:45", tomorrow.time)
        assertEquals("Tomorrow", tomorrow.dayHint)
        val weekday = AlarmMath.format(millis(2026, 3, 13, 6, 45), now, ClockHourFormat.Hour24, true, utc, Locale.US)
        assertEquals("Fri", weekday.dayHint)
        val later = AlarmMath.format(millis(2026, 3, 20, 6, 45), now, ClockHourFormat.Hour24, true, utc, Locale.US)
        assertEquals("Mar 20", later.dayHint)
    }

    // ---------------------------------------------------------------- A5 widgets

    @Test
    fun `widget search matches label package span and size strings`() {
        fun matches(label: String, pkg: String, w: Int, h: Int, query: String): Boolean {
            val span = "${((w + 30) / 70).coerceAtLeast(1)}x${((h + 30) / 70).coerceAtLeast(1)}"
            return WidgetSearch.matches(label, pkg, w, h, span, query)
        }
        assertTrue(matches("Analog clock", "com.android.deskclock", 110, 110, "clock"))
        assertTrue(matches("Analog clock", "com.android.deskclock", 110, 110, "deskclock"))
        assertTrue(matches("Analog clock", "com.android.deskclock", 110, 110, "2x2"))
        assertTrue(matches("Analog clock", "com.android.deskclock", 110, 110, "110x110"))
        assertTrue(matches("Analog clock", "com.android.deskclock", 110, 110, "110×110"))
        assertTrue(matches("Analog clock", "com.android.deskclock", 110, 110, "   "))
        assertFalse(matches("Analog clock", "com.android.deskclock", 110, 110, "weather"))
    }

    @Test
    fun `widget sizing chooses compact slots only for small square providers and clamps host height`() {
        assertTrue(WidgetSizing.isCompact(110, 110))
        assertTrue(WidgetSizing.isCompact(40, 40))
        assertFalse(WidgetSizing.isCompact(250, 80))
        assertFalse(WidgetSizing.isCompact(80, 180))
        assertEquals(Tuning.WidgetMinHostHeightDp.toFloat(), WidgetSizing.hostHeightDp(20), 0f)
        assertEquals(Tuning.WidgetMaxHostHeightDp.toFloat(), WidgetSizing.hostHeightDp(600), 0f)
        assertEquals(180f, WidgetSizing.hostHeightDp(180), 0f)
    }
}
