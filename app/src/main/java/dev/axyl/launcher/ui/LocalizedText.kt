package dev.axyl.launcher.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import dev.axyl.launcher.R
import dev.axyl.launcher.data.TemperatureUnit
import dev.axyl.launcher.weather.WeatherMath

/** Localized weather condition description for an Open-Meteo code. */
@Composable
@ReadOnlyComposable
fun weatherDescription(code: Int): String = axylString(
    when (code) {
        0 -> R.string.weather_clear_sky
        1 -> R.string.weather_mainly_clear
        2 -> R.string.weather_partly_cloudy
        3 -> R.string.weather_overcast
        45, 48 -> R.string.weather_fog
        51, 53, 55 -> R.string.weather_drizzle
        56, 57 -> R.string.weather_freezing_drizzle
        61, 63, 65 -> R.string.weather_rain
        66, 67 -> R.string.weather_freezing_rain
        71, 73, 75 -> R.string.weather_snow
        77 -> R.string.weather_snow_grains
        80, 81, 82 -> R.string.weather_rain_showers
        85, 86 -> R.string.weather_snow_showers
        95 -> R.string.weather_thunderstorm
        96, 99 -> R.string.weather_thunderstorm_hail
        else -> R.string.weather_cloudy
    },
)

/** Localized forecast day label ("Today", "Tomorrow" or short weekday). */
@Composable
@ReadOnlyComposable
fun weatherDayLabel(epochDay: Long, todayEpochDay: Long): String = WeatherMath.dayLabel(
    epochDay = epochDay,
    todayEpochDay = todayEpochDay,
    todayLabel = axylString(R.string.today),
    tomorrowLabel = axylString(R.string.tomorrow),
)

/** Localized temperature unit title. */
@Composable
@ReadOnlyComposable
fun temperatureUnitTitle(unit: TemperatureUnit): String = axylString(
    when (unit) {
        TemperatureUnit.Celsius -> R.string.temp_unit_celsius
        TemperatureUnit.Fahrenheit -> R.string.temp_unit_fahrenheit
    },
)

/** Localized title for a Settings shortcut key, falling back to its own label. */
@Composable
@ReadOnlyComposable
fun settingsShortcutTitle(key: String, fallback: String): String {
    val title = when (key) {
        "wifi" -> R.string.shortcut_wifi
        "bluetooth" -> R.string.shortcut_bluetooth
        "battery" -> R.string.shortcut_battery
        "display" -> R.string.shortcut_display
        "sound" -> R.string.shortcut_sound
        "apps" -> R.string.shortcut_apps
        "location" -> R.string.shortcut_location
        "hotspot" -> R.string.shortcut_hotspot
        "lock_screen" -> R.string.shortcut_lock_screen
        "accessibility" -> R.string.shortcut_accessibility
        "about_phone" -> R.string.shortcut_about_phone
        else -> null
    }
    return if (title != null) axylString(title) else fallback
}
