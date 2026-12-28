package dev.axyl.launcher

import dev.axyl.launcher.data.ClockHourFormat
import dev.axyl.launcher.data.ClockPreferenceRules
import dev.axyl.launcher.data.ClockPreferences
import dev.axyl.launcher.data.ClockStyleIds
import dev.axyl.launcher.data.CustomizationRules
import dev.axyl.launcher.data.LauncherFont
import dev.axyl.launcher.data.LauncherSettings
import dev.axyl.launcher.data.SettingsCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomizationTest {
    @Test
    fun `list codec trims, deduplicates and round trips`() {
        val keys = listOf("pkg.a/.Main", "pkg.b/.Other", "pkg.a/.Main")
        val encoded = SettingsCodec.encodeList(keys)
        assertEquals(listOf("pkg.a/.Main", "pkg.b/.Other"), SettingsCodec.decodeList(encoded))
        assertEquals(emptyList<String>(), SettingsCodec.decodeList(null))
        assertEquals(listOf("a", "b c"), SettingsCodec.decodeList(" a \n\n b c \n a "))
    }

    @Test
    fun `map codec survives separators and unicode in labels`() {
        val map = mapOf(
            "pkg.a/.Main" to "A=B / Café",
            "pkg.b/.Main" to "日本語",
            "pkg.c/.Main" to "line one\nline two",
        )
        val decoded = SettingsCodec.decodeMap(SettingsCodec.encodeMap(map))
        assertEquals(map, decoded)
        assertTrue(SettingsCodec.decodeMap("broken-line\n=no-key").isEmpty())
    }

    @Test
    fun `set codec round trips package keys`() {
        val set = setOf("pkg.a/.Main", "pkg.b/.Other")
        assertEquals(set, SettingsCodec.decodeSet(SettingsCodec.encodeSet(set)))
        assertTrue(SettingsCodec.decodeSet(null).isEmpty())
        assertTrue(SettingsCodec.decodeSet("!!!not-base64!!!").isEmpty())
    }

    @Test
    fun `enum storage keys resolve and reject unknown values`() {
        ClockHourFormat.entries.forEach { assertEquals(it, CustomizationRules.clockHourFormatOrNull(it.storageKey)) }
        LauncherFont.entries.forEach { assertEquals(it, CustomizationRules.launcherFontOrNull(it.storageKey)) }
        assertEquals(ClockStyleIds.TERMINAL, ClockPreferenceRules.styleIdOrNull(ClockStyleIds.CLASSIC))
        assertEquals(ClockStyleIds.EDITORIAL, ClockPreferenceRules.styleIdOrNull(" editorial "))
        assertNull(ClockPreferenceRules.styleIdOrNull("   "))
        assertNull(CustomizationRules.clockHourFormatOrNull(""))
        assertNull(CustomizationRules.launcherFontOrNull(null))
    }

    @Test
    fun `sliders clamp, snap and reject non finite input`() {
        assertEquals(Tuning.IconSizeMinDp, CustomizationRules.clampIconSize(-10f), 0f)
        assertEquals(Tuning.IconSizeMaxDp, CustomizationRules.clampIconSize(100f), 0f)
        assertEquals(38f, CustomizationRules.clampIconSize(Float.NaN), 0f)
        assertEquals(40f, CustomizationRules.clampIconSize(40.4f), 0f)
        assertEquals(39f, CustomizationRules.clampIconSize(38.6f), 0f)

        assertEquals(Tuning.FavoriteRowHeightDp, CustomizationRules.clampRowSpacing(Float.POSITIVE_INFINITY), 0f)
        assertEquals(50.1f, CustomizationRules.clampRowSpacing(50.14f), 0.0001f)
        assertEquals(Tuning.RowSpacingMaxDp, CustomizationRules.clampRowSpacing(500f), 0f)

        assertEquals(13.5f, CustomizationRules.clampLabelSize(13.3f), 0f)
        assertEquals(Tuning.LabelSizeMaxSp, CustomizationRules.clampLabelSize(99f), 0f)
        assertEquals(Tuning.WaveAmplitudeMinSettingDp, CustomizationRules.clampWaveAmplitude(1f), 0f)
        assertEquals(Tuning.WaveAmplitudeMaxSettingDp, CustomizationRules.clampWaveAmplitude(999f), 0f)
        assertEquals(Tuning.WaveWidthMinDp, CustomizationRules.clampWaveWidth(1f), 0f)
        assertEquals(Tuning.WaveWidthMaxDp, CustomizationRules.clampWaveWidth(999f), 0f)
        assertEquals(Tuning.WaveSigmaDp, CustomizationRules.clampWaveWidth(Float.NaN), 0f)
    }

    @Test
    fun `accent requires an opaque colour and sanitize cleans collections`() {
        assertEquals(Tuning.DefaultAccentArgb, CustomizationRules.sanitizeAccent(0x004F6FCF))
        assertEquals(0xFF2FA8A0.toInt(), CustomizationRules.sanitizeAccent(0xFF2FA8A0.toInt()))

        val dirty = LauncherSettings(
            favorites = listOf(" pkg.a ", "pkg.hidden", "pkg.a", ""),
            hiddenApps = setOf("pkg.hidden", " "),
            renameOverrides = mapOf(" pkg.a " to "  My\tApp\n", "pkg.b" to "   ", " " to "X"),
            iconSizeDp = 100f,
            rowSpacingDp = 1f,
            labelSizeSp = 100f,
            accentColorArgb = 0x00000000,
            waveAmplitudeDp = 999f,
            waveWidthDp = 1f,
            iconPackPackage = "  com.pack  ",
        )
        val clean = CustomizationRules.sanitize(dirty)
        assertEquals(listOf("pkg.a"), clean.favorites)
        assertEquals(setOf("pkg.hidden"), clean.hiddenApps)
        assertEquals(mapOf("pkg.a" to "My App"), clean.renameOverrides)
        assertEquals(Tuning.IconSizeMaxDp, clean.iconSizeDp, 0f)
        assertEquals(Tuning.RowSpacingMinDp, clean.rowSpacingDp, 0f)
        assertEquals(Tuning.LabelSizeMaxSp, clean.labelSizeSp, 0f)
        assertEquals(Tuning.DefaultAccentArgb, clean.accentColorArgb)
        assertEquals(Tuning.WaveAmplitudeMaxSettingDp, clean.waveAmplitudeDp, 0f)
        assertEquals(Tuning.WaveWidthMinDp, clean.waveWidthDp, 0f)
        assertEquals("com.pack", clean.iconPackPackage)
    }

    @Test
    fun `slider accessibility steps and increments stay on the snapped grid`() {
        assertEquals(15, CustomizationRules.sliderSteps(Tuning.IconSizeMinDp, Tuning.IconSizeMaxDp, Tuning.SliderStepDp))
        assertEquals(0, CustomizationRules.sliderSteps(10f, 10f, 1f))
        assertEquals(0, CustomizationRules.sliderSteps(10f, 20f, 0f))
        assertEquals(39f, CustomizationRules.stepValue(38f, 1, 30f, 46f, 1f), 0.0001f)
        assertEquals(46f, CustomizationRules.stepValue(46f, 1, 30f, 46f, 1f), 0.0001f)
        assertEquals(30f, CustomizationRules.stepValue(30f, -1, 30f, 46f, 1f), 0.0001f)
        assertEquals(
            CustomizationRules.snap(12.8f, 10f, 14f, 0.5f),
            CustomizationRules.stepValue(12.5f, 1, 10f, 14f, 0.5f),
            0.0001f,
        )
    }

    @Test
    fun `favorite reorder moves one slot clamps and ignores missing keys`() {
        val order = listOf("a", "b", "c", "d")
        assertEquals(listOf("a", "c", "b", "d"), CustomizationRules.moveFavorite(order, "c", -1))
        assertEquals(listOf("a", "b", "d", "c"), CustomizationRules.moveFavorite(order, "c", 1))
        assertEquals(order, CustomizationRules.moveFavorite(order, "a", -1))
        assertEquals(order, CustomizationRules.moveFavorite(order, "d", 1))
        assertEquals(order, CustomizationRules.moveFavorite(order, "missing", 1))
        assertEquals(order, CustomizationRules.moveFavorite(order, "b", 0))
        assertEquals(listOf("a", "d", "b", "c"), CustomizationRules.moveFavorite(order, "d", -2))
    }

    @Test
    fun `defaults match step 3 measurements`() {
        val defaults = LauncherSettings()
        assertEquals(Tuning.FavoriteIconSizeDp, defaults.iconSizeDp, 0f)
        assertEquals(Tuning.FavoriteRowHeightDp, defaults.rowSpacingDp, 0f)
        assertEquals(Tuning.FavoriteLabelFontSizeSp, defaults.labelSizeSp, 0f)
        assertEquals(Tuning.WaveSigmaDp, defaults.waveWidthDp, 0f)
        assertEquals(Tuning.WaveAmplitudeMaxDp, defaults.waveAmplitudeDp, 0f)
        assertEquals(Tuning.DefaultAccentArgb, defaults.accentColorArgb)
        val clockDefaults = ClockPreferences()
        assertEquals(ClockStyleIds.TERMINAL, clockDefaults.styleId)
        assertEquals(ClockHourFormat.System, clockDefaults.hourFormat)
        assertEquals(LauncherFont.Nunito, defaults.font)
        assertTrue(defaults.hapticsEnabled)
        assertEquals(false, defaults.leftHanded)
        assertEquals(false, defaults.textContrast)
    }
}
