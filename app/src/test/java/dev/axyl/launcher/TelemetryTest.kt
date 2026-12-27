package dev.axyl.launcher

import dev.axyl.launcher.system.SystemStatus
import dev.axyl.launcher.system.SystemStatusMath
import dev.axyl.launcher.weather.WeatherMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class TelemetryTest {
    @Test
    fun `open meteo parses dew point humidity and daily sun times`() {
        val json = """
            {
              "current": {
                "temperature_2m": 18.4,
                "relative_humidity_2m": 61.6,
                "dew_point_2m": 10.2
              },
              "daily": {
                "time": ["2026-03-10", "2026-03-11"],
                "temperature_2m_max": [21.0, 22.0],
                "temperature_2m_min": [10.0, 11.0],
                "sunrise": ["2026-03-10T06:32", "2026-03-11T06:31"],
                "sunset": ["2026-03-10T18:14", "2026-03-11T18:15"]
              }
            }
        """.trimIndent()
        val zone = ZoneOffset.UTC
        val snapshot = WeatherMath.parseOpenMeteo(json, 1_000L, zone)
        assertNotNull(snapshot)
        snapshot!!
        assertEquals(10.2, snapshot.dewPointC!!, 0.0001)
        assertEquals(62, snapshot.humidityPercent)
        assertEquals(2, snapshot.daily.size)
        val today = WeatherMath.today(
            snapshot.daily,
            Instant.parse("2026-03-10T12:00:00Z").toEpochMilli(),
            zone,
        )
        assertNotNull(today)
        val first = snapshot.daily[0]
        assertEquals(first.epochDay, today!!.epochDay)
        assertTrue(first.sunriseMillis!! < first.sunsetMillis!!)
        assertTrue(snapshot.daily[1].sunriseMillis!! < snapshot.daily[1].sunsetMillis!!)
    }

    @Test
    fun `missing telemetry stays null instead of inventing values`() {
        val json = """{"current":{"temperature_2m":12.0},"daily":{"time":["bad"],"temperature_2m_max":[1],"temperature_2m_min":[0],"sunrise":["oops"]}}"""
        val snapshot = WeatherMath.parseOpenMeteo(json, 1_000L, ZoneOffset.UTC)
        assertNotNull(snapshot)
        snapshot!!
        assertNull(snapshot.dewPointC)
        assertNull(snapshot.humidityPercent)
        assertTrue(snapshot.daily.isEmpty())
        val blank = WeatherMath.parseOpenMeteo(
            """{"current":{"temperature_2m":12.0,"dew_point_2m":null,"relative_humidity_2m":"n/a"}}""",
            1_000L,
            ZoneOffset.UTC,
        )
        assertNotNull(blank)
        assertNull(blank!!.dewPointC)
        assertNull(blank.humidityPercent)
    }

    @Test
    fun `system status helpers parse load average and memory without fake data`() {
        assertEquals(0.42f, SystemStatusMath.parseLoadAverage("0.42 0.31 0.28 1/234 5678")!!, 0.0001f)
        assertEquals(0f, SystemStatusMath.parseLoadAverage("0.00 0.01 0.02")!!, 0.0001f)
        assertNull(SystemStatusMath.parseLoadAverage(""))
        assertNull(SystemStatusMath.parseLoadAverage(null))
        assertNull(SystemStatusMath.parseLoadAverage("not-a-number"))
        assertNull(SystemStatusMath.parseLoadAverage("-1.0 0.0 0.0"))
        assertNull(SystemStatusMath.parseLoadAverage("NaN 0 0"))

        assertEquals(38, SystemStatusMath.memoryUsedPercent(totalBytes = 1000L, availableBytes = 620L))
        assertEquals(0, SystemStatusMath.memoryUsedPercent(1000L, 1000L))
        assertEquals(100, SystemStatusMath.memoryUsedPercent(1000L, 0L))
        assertNull(SystemStatusMath.memoryUsedPercent(0L, 0L))
        assertNull(SystemStatusMath.memoryUsedPercent(1000L, -1L))

        assertEquals("0.42", SystemStatusMath.formatLoadAverage(0.42f))
        assertNull(SystemStatusMath.formatLoadAverage(null))
        assertNull(SystemStatusMath.formatLoadAverage(Float.NaN))
        assertEquals("RAM 38%", SystemStatusMath.formatMemory(38))
        assertNull(SystemStatusMath.formatMemory(null))
    }

    @Test
    fun `search capsule label and description reflect real state only`() {
        assertEquals("64%", SystemStatusMath.capsuleLabel(64, true))
        assertEquals("100%", SystemStatusMath.capsuleLabel(150, false))
        assertEquals("ON", SystemStatusMath.capsuleLabel(null, true))
        assertEquals("OFF", SystemStatusMath.capsuleLabel(null, false))
        assertEquals("—", SystemStatusMath.capsuleLabel(null, null))

        val online = SystemStatus(networkOnline = true)
        assertEquals("Search, online, battery 64 percent", SystemStatusMath.capsuleDescription(online, 64))
        assertEquals("Search, online", SystemStatusMath.capsuleDescription(online, null))
        assertEquals("Search, offline", SystemStatusMath.capsuleDescription(SystemStatus(networkOnline = false), null))
        assertEquals("Search, network unknown", SystemStatusMath.capsuleDescription(SystemStatus(), null))
        assertEquals("online", SystemStatusMath.networkDescription(true))
        assertEquals("offline", SystemStatusMath.networkDescription(false))
    }

    @Test
    fun `orbital split and readout tokens keep the hollow dial and subtle plates`() {
        val preferences = dev.axyl.launcher.data.ClockPreferences(
            styleId = dev.axyl.launcher.data.ClockStyleIds.ORBITAL,
            showDate = true,
        )
        assertTrue(preferences.showDate)
        val tokens = dev.axyl.launcher.ui.clock.OrbitalClockStyle.tokens(
            dev.axyl.launcher.ui.clock.ClockTokenInput(
                preferences = preferences,
                viewport = dev.axyl.launcher.ui.clock.ClockViewport.preview(),
                launcherFont = dev.axyl.launcher.ui.Nunito,
                accent = androidx.compose.ui.graphics.Color(0xFFFAB283),
                is24Hour = true,
            ),
        )
        val scrim = tokens.scrim ?: error("Orbital should keep a subtle scrim")
        assertTrue(scrim.alpha <= 0.15f + 0.05f)
        assertEquals("tnum", tokens.fontFeatureSettings)
        assertFalse(tokens.cursorAnimates)
    }
}
