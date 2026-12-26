package dev.axyl.launcher.data

import dev.axyl.launcher.Tuning
import kotlin.math.roundToInt

/** Clock presets exposed by Clock Style. */
enum class ClockStyle(val storageKey: String, val title: String, val subtitle: String) {
    Classic("classic", "Classic", "Refined regular weight"),
    Bold("bold", "Bold", "Heavy strokes"),
    Light("light", "Light", "Airy thin strokes"),
    Wide("wide", "Wide", "Spaced semi-bold"),
}

/** 12/24-hour clock preference; System follows the device setting. */
enum class ClockHourFormat(val storageKey: String, val title: String) {
    System("system", "System"),
    Hour12("12", "12-hour"),
    Hour24("24", "24-hour"),
}

/** Bundled / platform typefaces offered by the font setting. Nunito is the reference look. */
enum class LauncherFont(val storageKey: String, val title: String) {
    Nunito("nunito", "Nunito"),
    Sans("sans", "Sans"),
    Serif("serif", "Serif"),
    Mono("mono", "Mono"),
}

/** Temperature scale for the Open-Meteo glance on Home. */
enum class TemperatureUnit(val storageKey: String, val title: String, val symbol: String) {
    Celsius("c", "Celsius", "°C"),
    Fahrenheit("f", "Fahrenheit", "°F"),
}

/** Icon mask applied while rendering app icons. System preserves the historical rendering. */
enum class IconShape(val storageKey: String, val title: String) {
    System("system", "System"),
    RoundedSquare("rounded_square", "Rounded square"),
    Squircle("squircle", "Squircle"),
    Circle("circle", "Circle"),
}

/** Pure icon shape/tint fallback rules shared by the renderer, settings and tests. */
object IconRenderRules {
    fun isMasked(shape: IconShape): Boolean = shape != IconShape.System

    fun cornerFraction(shape: IconShape): Float = when (shape) {
        IconShape.System -> Tuning.FavoriteIconCornerFraction
        IconShape.RoundedSquare -> Tuning.IconShapeRoundedCornerFraction
        IconShape.Squircle -> 0.5f
        IconShape.Circle -> 0.5f
    }

    /** Tinted rendering only applies when the chosen drawable exposes an API 33 monochrome layer. */
    fun shouldTint(tintedIcons: Boolean, hasMonochromeLayer: Boolean): Boolean =
        tintedIcons && hasMonochromeLayer
}

/** Pure persistence/validation rules shared by DataStore reads, backups and the UI. */
object CustomizationRules {
    fun clockStyleOrNull(raw: String?): ClockStyle? =
        ClockStyle.entries.firstOrNull { it.storageKey == raw }

    fun clockHourFormatOrNull(raw: String?): ClockHourFormat? =
        ClockHourFormat.entries.firstOrNull { it.storageKey == raw }

    fun launcherFontOrNull(raw: String?): LauncherFont? =
        LauncherFont.entries.firstOrNull { it.storageKey == raw }

    fun temperatureUnitOrNull(raw: String?): TemperatureUnit? =
        TemperatureUnit.entries.firstOrNull { it.storageKey == raw }

    fun iconShapeOrNull(raw: String?): IconShape? =
        IconShape.entries.firstOrNull { it.storageKey == raw }

    fun sanitizeWidgetIds(ids: List<Int>): List<Int> = ids.filter { it > 0 }.distinct()

    fun clampIconSize(value: Float): Float = snap(
        value = finiteOrDefault(value, Tuning.FavoriteIconSizeDp),
        min = Tuning.IconSizeMinDp,
        max = Tuning.IconSizeMaxDp,
        step = Tuning.SliderStepDp,
    )

    fun clampRowSpacing(value: Float): Float = snap(
        value = finiteOrDefault(value, Tuning.FavoriteRowHeightDp),
        min = Tuning.RowSpacingMinDp,
        max = Tuning.RowSpacingMaxDp,
        step = Tuning.SliderRowSpacingStepDp,
    )

    fun clampLabelSize(value: Float): Float = snap(
        value = finiteOrDefault(value, Tuning.FavoriteLabelFontSizeSp),
        min = Tuning.LabelSizeMinSp,
        max = Tuning.LabelSizeMaxSp,
        step = Tuning.SliderStepSp,
    )

    fun clampWaveAmplitude(value: Float): Float = snap(
        value = finiteOrDefault(value, Tuning.WaveAmplitudeMaxDp),
        min = Tuning.WaveAmplitudeMinSettingDp,
        max = Tuning.WaveAmplitudeMaxSettingDp,
        step = Tuning.SliderStepDp,
    )

    fun clampWaveWidth(value: Float): Float = snap(
        value = finiteOrDefault(value, Tuning.WaveSigmaDp),
        min = Tuning.WaveWidthMinDp,
        max = Tuning.WaveWidthMaxDp,
        step = Tuning.SliderStepDp,
    )

    fun sanitizeAccent(argb: Int): Int =
        if ((argb ushr 24) == 0) Tuning.DefaultAccentArgb else argb

    fun sanitize(settings: LauncherSettings): LauncherSettings {
        val hidden = settings.hiddenApps.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val favorites = settings.favorites
            .map { it.trim() }
            .filter { it.isNotEmpty() && it !in hidden }
            .distinct()
        return settings.copy(
            favorites = favorites,
            renameOverrides = settings.renameOverrides
                .mapKeys { (key, _) -> key.trim() }
                .filterKeys { it.isNotEmpty() }
                .mapValues { (_, label) -> SettingsCodec.cleanLabel(label) }
                .filterValues { it.isNotEmpty() },
            hiddenApps = hidden,
            iconSizeDp = clampIconSize(settings.iconSizeDp),
            rowSpacingDp = clampRowSpacing(settings.rowSpacingDp),
            labelSizeSp = clampLabelSize(settings.labelSizeSp),
            accentColorArgb = sanitizeAccent(settings.accentColorArgb),
            waveAmplitudeDp = clampWaveAmplitude(settings.waveAmplitudeDp),
            waveWidthDp = clampWaveWidth(settings.waveWidthDp),
            iconPackPackage = settings.iconPackPackage.trim(),
            pinnedWidgetIds = sanitizeWidgetIds(settings.pinnedWidgetIds),
        )
    }

    private fun finiteOrDefault(value: Float, fallback: Float): Float =
        if (value.isFinite()) value else fallback

    fun snap(value: Float, min: Float, max: Float, step: Float): Float {
        val clamped = value.coerceIn(min, max)
        if (step <= 0f) return clamped
        val steps = ((clamped - min) / step).roundToInt()
        return (min + steps * step).coerceIn(min, max)
    }

    /** Number of discrete intermediate steps between [min] and [max] for accessible range info. */
    fun sliderSteps(min: Float, max: Float, step: Float): Int {
        if (step <= 0f || max <= min) return 0
        val intervals = ((max - min) / step).roundToInt()
        return (intervals - 1).coerceAtLeast(0)
    }

    /** One accessibility step from [value] by [delta] notches, snapped to the slider grid. */
    fun stepValue(value: Float, delta: Int, min: Float, max: Float, step: Float): Float =
        snap(value + delta * step, min, max, step)

    /** Moves [key] by [delta] positions in [order], clamping at both ends. */
    fun moveFavorite(order: List<String>, key: String, delta: Int): List<String> {
        val from = order.indexOf(key)
        if (from < 0) return order
        val to = (from + delta).coerceIn(0, order.lastIndex)
        if (to == from) return order
        val moved = order.toMutableList()
        moved.removeAt(from)
        moved.add(to, key)
        return moved
    }
}
