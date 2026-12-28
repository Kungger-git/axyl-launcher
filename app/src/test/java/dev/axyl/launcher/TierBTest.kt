package dev.axyl.launcher

import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.apps.AppKeys
import dev.axyl.launcher.apps.DecodedAppKey
import dev.axyl.launcher.apps.ProfileHandles
import dev.axyl.launcher.calendar.CalendarEvent
import dev.axyl.launcher.calendar.CalendarMath
import dev.axyl.launcher.data.CustomizationRules
import dev.axyl.launcher.data.IconRenderRules
import dev.axyl.launcher.data.IconShape
import dev.axyl.launcher.data.ClockHourFormat
import dev.axyl.launcher.data.ClockPreferences
import dev.axyl.launcher.data.ClockStyleIds
import dev.axyl.launcher.data.LauncherSettings
import dev.axyl.launcher.data.SettingsBackup
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

class TierBTest {
    // ---------------------------------------------------------------- B7 icon shapes and tinting

    @Test
    fun `icon shape storage keys are stable and round trip`() {
        IconShape.entries.forEach { shape ->
            assertEquals(shape, CustomizationRules.iconShapeOrNull(shape.storageKey))
        }
        assertEquals(IconShape.System, IconShape.entries.first())
        assertEquals("system", IconShape.System.storageKey)
        assertEquals("rounded_square", IconShape.RoundedSquare.storageKey)
        assertEquals("squircle", IconShape.Squircle.storageKey)
        assertEquals("circle", IconShape.Circle.storageKey)
        assertNull(CustomizationRules.iconShapeOrNull("hexagon"))
        assertNull(CustomizationRules.iconShapeOrNull(null))
    }

    @Test
    fun `icon render rules keep system natural and mask other shapes`() {
        assertFalse(IconRenderRules.isMasked(IconShape.System))
        IconShape.entries.filter { it != IconShape.System }.forEach { shape ->
            assertTrue(IconRenderRules.isMasked(shape))
            assertTrue(IconRenderRules.cornerFraction(shape) > 0f)
        }
        assertEquals(Tuning.FavoriteIconCornerFraction, IconRenderRules.cornerFraction(IconShape.System), 0f)
        assertEquals(Tuning.IconShapeRoundedCornerFraction, IconRenderRules.cornerFraction(IconShape.RoundedSquare), 0f)
        assertEquals(0.5f, IconRenderRules.cornerFraction(IconShape.Circle), 0f)
        assertEquals(0.5f, IconRenderRules.cornerFraction(IconShape.Squircle), 0f)
    }

    @Test
    fun `tinted icons require both the setting and a monochrome layer`() {
        assertFalse(IconRenderRules.shouldTint(false, true))
        assertTrue(IconRenderRules.shouldTint(true, true))
        assertFalse(IconRenderRules.shouldTint(true, false))
        assertFalse(IconRenderRules.shouldTint(false, false))
    }

    // ---------------------------------------------------------------- B8 profile keys

    @Test
    fun `owner profile keys keep the exact historical package and class format`() {
        assertEquals("com.example.app/.MainActivity", AppKeys.encode("com.example.app", ".MainActivity", 0L))
        assertEquals(
            DecodedAppKey("com.example.app", ".MainActivity", 0L),
            AppKeys.decode("com.example.app/.MainActivity"),
        )
        assertEquals(0L, AppKeys.userSerial("com.example.app/.MainActivity"))
    }

    @Test
    fun `secondary profile keys are distinct stable and round trip the user serial`() {
        val owner = AppEntry("com.example.app", ".Main", "App", "A", "app", 0L)
        val work = AppEntry("com.example.app", ".Main", "App", "A", "app", 0L, userSerial = 10L, profileLabel = "Work")
        assertEquals("com.example.app/.Main", owner.key)
        assertEquals("com.example.app/.Main#u=10", work.key)
        assertNotEquals(owner.key, work.key)
        assertFalse(owner.isSecondaryProfile)
        assertTrue(work.isSecondaryProfile)
        assertEquals(
            DecodedAppKey("com.example.app", ".Main", 10L),
            AppKeys.decode(work.key),
        )
        assertEquals(10L, AppKeys.userSerial(work.key))
        assertEquals(work.key, AppKeys.encode("com.example.app", ".Main", 10L))
        assertEquals("Work", ProfileHandles.labelFor(10L))
        assertNull(ProfileHandles.labelFor(0L))
    }

    @Test
    fun `invalid app keys decode to null`() {
        assertNull(AppKeys.decode(""))
        assertNull(AppKeys.decode("no-slash"))
        assertNull(AppKeys.decode("/.Main"))
        assertNull(AppKeys.decode("pkg/"))
        assertNull(AppKeys.decode("pkg/.Main#u="))
        assertNull(AppKeys.decode("pkg/.Main#u=abc"))
        assertNull(AppKeys.decode("pkg/.Main#u=0"))
        assertNull(AppKeys.decode("pkg/.Main#u=-3"))
        assertEquals(0L, AppKeys.userSerial("garbage"))
    }

    // ---------------------------------------------------------------- backups

    @Test
    fun `backup round trips new tier settings and excludes device local widget ids`() {
        val original = LauncherSettings(
            favorites = listOf("com.a/.Main", "com.b/.Main#u=10"),
            favoritesSeeded = true,
            rolePrompted = true,
            calendarShowEvents = false,
            weatherEnabled = true,
            mediaPlayerEnabled = true,
            showNotificationDots = true,
            iconShape = IconShape.Squircle,
            tintedIcons = true,
            doubleTapToLock = true,
            lockHiddenApps = true,
            textContrast = true,
            pinnedWidgetIds = listOf(11, 22),
            renameOverrides = mapOf("com.b/.Main#u=10" to "Work Chat"),
            hiddenApps = setOf("com.c/.Main"),
        )
        val clock = ClockPreferences(
            styleId = ClockStyleIds.EDITORIAL,
            hourFormat = ClockHourFormat.Hour12,
            showDate = false,
            sizeScale = 1.1f,
            alignment = dev.axyl.launcher.data.ClockAlignment.Center,
        )
        val encoded = SettingsBackup.encode(original, clock)
        assertFalse(encoded.contains("pinnedWidgetIds"))
        assertFalse(encoded.contains("22"))
        val decoded = SettingsBackup.decode(encoded)
        assertNotNull(decoded)
        decoded!!
        val launcher = decoded.launcher
        assertEquals(original.favorites, launcher.favorites)
        assertEquals(false, launcher.calendarShowEvents)
        assertEquals(true, launcher.weatherEnabled)
        assertEquals(true, launcher.mediaPlayerEnabled)
        assertEquals(true, launcher.showNotificationDots)
        assertEquals(IconShape.Squircle, launcher.iconShape)
        assertEquals(true, launcher.tintedIcons)
        assertEquals(true, launcher.doubleTapToLock)
        assertEquals(true, launcher.lockHiddenApps)
        assertEquals(true, launcher.textContrast)
        assertEquals(original.renameOverrides, launcher.renameOverrides)
        assertEquals(original.hiddenApps, launcher.hiddenApps)
        assertTrue(launcher.pinnedWidgetIds.isEmpty())
        assertTrue(launcher.favoritesSeeded)
        assertTrue(launcher.rolePrompted)
        assertEquals(ClockStyleIds.EDITORIAL, decoded.clock.styleId)
        assertEquals(ClockHourFormat.Hour12, decoded.clock.hourFormat)
        assertEquals(false, decoded.clock.showDate)
        assertEquals(1.1f, decoded.clock.sizeScale, 0f)
        assertEquals(dev.axyl.launcher.data.ClockAlignment.Center, decoded.clock.alignment)
    }

    @Test
    fun `older backups missing new fields decode with safe defaults`() {
        val legacy = """
            {
              "version": 1,
              "favorites": ["com.android.chrome/.Main"],
              "calendarShowEvents": true,
              "weatherEnabled": false,
              "mediaPlayerEnabled": false,
              "iconSizeDp": 50.0,
              "leftHanded": false
            }
        """.trimIndent()
        val decoded = SettingsBackup.decode(legacy)
        assertNotNull(decoded)
        decoded!!
        assertEquals(false, decoded.launcher.showNotificationDots)
        assertEquals(IconShape.System, decoded.launcher.iconShape)
        assertEquals(false, decoded.launcher.tintedIcons)
        assertEquals(false, decoded.launcher.doubleTapToLock)
        assertEquals(false, decoded.launcher.lockHiddenApps)
        assertEquals(listOf("com.android.chrome/.Main"), decoded.launcher.favorites)
        assertEquals(ClockStyleIds.TERMINAL, decoded.clock.styleId)
        assertEquals(ClockHourFormat.System, decoded.clock.hourFormat)
        assertEquals(true, decoded.clock.showDate)
    }

    @Test
    fun `invalid new field values sanitize to defaults and malformed backups return null`() {
        val json = JSONObject()
            .put("version", 1)
            .put("iconShape", "triangle")
            .put("tintedIcons", "not-a-bool")
            .put("showNotificationDots", true)
            .put("doubleTapToLock", true)
            .put("lockHiddenApps", true)
            .put("clockStyle", "classic")
            .put("clockSizeScale", 99.0)
        val decoded = SettingsBackup.decode(json.toString())
        assertNotNull(decoded)
        decoded!!
        assertEquals(IconShape.System, decoded.launcher.iconShape)
        assertEquals(false, decoded.launcher.tintedIcons)
        assertEquals(true, decoded.launcher.showNotificationDots)
        assertEquals(true, decoded.launcher.doubleTapToLock)
        assertEquals(true, decoded.launcher.lockHiddenApps)
        assertEquals(ClockStyleIds.TERMINAL, decoded.clock.styleId)
        assertEquals(Tuning.ClockSizeMaxScale, decoded.clock.sizeScale, 0f)

        assertNull(SettingsBackup.decode("not json"))
        assertNull(SettingsBackup.decode(""))
        assertNull(SettingsBackup.decode("""{"version":99,"favorites":[]}"""))
    }

    // ---------------------------------------------------------------- agenda timezone handling

    @Test
    fun `all day events stored at utc midnight group under their calendar day`() {
        val la = TimeZone.getTimeZone("America/Los_Angeles")
        val now = java.time.ZonedDateTime.of(2026, 3, 10, 13, 0, 0, 0, java.time.ZoneOffset.UTC)
            .toInstant().toEpochMilli() // Mar 10 06:00 in Los Angeles
        val allDay = CalendarEvent(
            id = 1L,
            title = "All day tomorrow",
            beginMillis = java.time.LocalDate.of(2026, 3, 11)
                .atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
            endMillis = java.time.LocalDate.of(2026, 3, 12)
                .atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
            allDay = true,
            location = null,
            color = null,
        )
        val groups = CalendarMath.groupByDay(listOf(allDay), now, 20, la, Locale.US)
        assertEquals(1, groups.size)
        assertEquals("Tomorrow", groups[0].header)
        assertEquals("All day", CalendarMath.timeOfDay(allDay.beginMillis, true, dev.axyl.launcher.data.ClockHourFormat.Hour24, true, la))
    }
}
