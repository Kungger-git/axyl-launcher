package dev.axyl.launcher.data

import dev.axyl.launcher.Tuning
import kotlin.math.roundToInt

/** Stable ids understood by the clock style registry. */
object ClockStyleIds {
    const val TERMINAL = "terminal"
    const val STACKED = "stacked"
    const val THIN = "thin"
    const val EDITORIAL = "editorial"
    const val WORD = "word"
    const val PROMPT = "prompt"
    const val ANALOG = "analog"
    const val KAIJU = "kaiju"
    const val ORBITAL = "orbital"
    const val SPLIT = "split"
    const val READOUT = "readout"

    // Pre-registry ids kept readable so upgrades never change an existing Home clock.
    const val CLASSIC = "classic"
    const val BOLD = "bold"
    const val LIGHT = "light"
    const val WIDE = "wide"

    /** Every id persisted by released launcher versions (aliases resolved by the rules below). */
    val all: Set<String> = setOf(
        TERMINAL, STACKED, THIN, EDITORIAL, WORD, PROMPT, ANALOG, KAIJU,
        ORBITAL, SPLIT, READOUT,
        CLASSIC, BOLD, LIGHT, WIDE,
    )
}

/** 12/24-hour clock preference; System follows the device setting. */
enum class ClockHourFormat(val storageKey: String, val title: String) {
    System("system", "Auto"),
    Hour12("12", "12h"),
    Hour24("24", "24h"),
}

/** Horizontal clock alignment. Left follows the launcher's left-handed mirroring. */
enum class ClockAlignment(val storageKey: String, val title: String) {
    Start("left", "Left"),
    Center("center", "Center"),
}

/** Clock-only preferences, persisted beside launcher settings but observed independently. */
data class ClockPreferences(
    val styleId: String = ClockStyleIds.TERMINAL,
    val hourFormat: ClockHourFormat = ClockHourFormat.System,
    val showDate: Boolean = true,
    val sizeScale: Float = 1f,
    val alignment: ClockAlignment = ClockAlignment.Start,
)

object ClockPreferenceRules {
    fun alignmentOrNull(raw: String?): ClockAlignment? =
        ClockAlignment.entries.firstOrNull { it.storageKey == raw }

    fun styleIdOrNull(raw: String?): String? = raw?.trim()?.takeIf { it in ClockStyleIds.all }?.let {
        if (it == ClockStyleIds.CLASSIC) ClockStyleIds.TERMINAL else it
    }

    fun clampSizeScale(value: Float): Float {
        val finite = if (value.isFinite()) value else 1f
        val clamped = finite.coerceIn(Tuning.ClockSizeMinScale, Tuning.ClockSizeMaxScale)
        val steps = ((clamped - Tuning.ClockSizeMinScale) / Tuning.ClockSizeStep).roundToInt()
        val snapped = Tuning.ClockSizeMinScale + steps * Tuning.ClockSizeStep
        return ((snapped * 100f).roundToInt() / 100f)
            .coerceIn(Tuning.ClockSizeMinScale, Tuning.ClockSizeMaxScale)
    }

    fun sanitize(preferences: ClockPreferences): ClockPreferences = preferences.copy(
        styleId = styleIdOrNull(preferences.styleId) ?: ClockStyleIds.TERMINAL,
        sizeScale = clampSizeScale(preferences.sizeScale),
    )
}
