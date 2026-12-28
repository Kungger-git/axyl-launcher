package dev.axyl.launcher.weather

import dev.axyl.launcher.Tuning
import dev.axyl.launcher.data.ClockHourFormat
import dev.axyl.launcher.data.TemperatureUnit
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

/** Latest Open-Meteo reading, always stored in Celsius so unit switches are instant. */
data class WeatherSnapshot(
    val temperatureC: Double,
    val apparentC: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val fetchedAtMillis: Long,
    val hourly: List<HourlyForecast> = emptyList(),
    val daily: List<DailyForecast> = emptyList(),
    val dewPointC: Double? = null,
    val humidityPercent: Int? = null,
)

/** One Open-Meteo hourly point (timezone-local wall time resolved to epoch millis). */
data class HourlyForecast(
    val timeMillis: Long,
    val temperatureC: Double,
    val weatherCode: Int,
    val isDay: Boolean,
)

/** One Open-Meteo daily point; `epochDay` is a local calendar day. */
data class DailyForecast(
    val epochDay: Long,
    val highC: Double,
    val lowC: Double,
    val weatherCode: Int,
    val sunriseMillis: Long? = null,
    val sunsetMillis: Long? = null,
)

data class WeatherUiState(
    val loading: Boolean = false,
    val snapshot: WeatherSnapshot? = null,
    val error: String? = null,
)

enum class WeatherKind {
    Clear,
    Cloudy,
    Fog,
    Rain,
    Snow,
    Storm,
}

/** Pure weather helpers shared by the Home glance, Today sheet, settings and unit tests. */
object WeatherMath {
    fun convert(celsius: Double, unit: TemperatureUnit): Int =
        if (unit == TemperatureUnit.Celsius) {
            celsius.roundToInt()
        } else {
            (celsius * 9.0 / 5.0 + 32.0).roundToInt()
        }

    fun formatTemperature(celsius: Double, unit: TemperatureUnit): String =
        "${convert(celsius, unit)}${unit.symbol}"

    /** Compact form used inside hourly cells and high/low ranges, e.g. "21°". */
    fun formatShortTemperature(celsius: Double, unit: TemperatureUnit): String =
        "${convert(celsius, unit)}°"

    fun formatHighLow(highC: Double, lowC: Double, unit: TemperatureUnit): String =
        "${formatShortTemperature(highC, unit)} / ${formatShortTemperature(lowC, unit)}"

    fun describe(code: Int): String = when (code) {
        0 -> "Clear sky"
        1 -> "Mainly clear"
        2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing rain"
        71, 73, 75 -> "Snow"
        77 -> "Snow grains"
        80, 81, 82 -> "Rain showers"
        85, 86 -> "Snow showers"
        95 -> "Thunderstorm"
        96, 99 -> "Thunderstorm, hail"
        else -> "Cloudy"
    }

    fun kind(code: Int): WeatherKind = when (code) {
        0, 1 -> WeatherKind.Clear
        2, 3 -> WeatherKind.Cloudy
        45, 48 -> WeatherKind.Fog
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> WeatherKind.Rain
        71, 73, 75, 77, 85, 86 -> WeatherKind.Snow
        95, 96, 99 -> WeatherKind.Storm
        else -> WeatherKind.Cloudy
    }

    /**
     * Parses the Open-Meteo current block and, when present, the hourly and 7-day blocks.
     * Missing or malformed hourly/daily arrays degrade gracefully to empty lists; the current
     * reading is unchanged from Step 5.
     */
    fun parseOpenMeteo(
        json: String,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): WeatherSnapshot? {
        return try {
            val root = JSONObject(json)
            val current = root.optJSONObject("current") ?: return null
            if (!current.has("temperature_2m")) return null
            val temp = current.getDouble("temperature_2m")
            if (!temp.isFinite()) return null
            WeatherSnapshot(
                temperatureC = temp,
                apparentC = current.optDouble("apparent_temperature", temp),
                weatherCode = current.optInt("weather_code", 0),
                isDay = current.optInt("is_day", 1) != 0,
                fetchedAtMillis = nowMillis,
                hourly = parseHourly(root.optJSONObject("hourly"), zone),
                daily = parseDaily(root.optJSONObject("daily"), zone),
                dewPointC = current.optDouble("dew_point_2m").takeIf { it.isFinite() },
                humidityPercent = current.optDouble("relative_humidity_2m")
                    .takeIf { it.isFinite() }
                    ?.roundToInt()
                    ?.coerceIn(0, 100),
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseHourly(obj: JSONObject?, zone: ZoneId): List<HourlyForecast> {
        if (obj == null) return emptyList()
        return try {
            val times = obj.optJSONArray("time") ?: return emptyList()
            val temps = obj.optJSONArray("temperature_2m") ?: return emptyList()
            val codes = obj.optJSONArray("weather_code")
            val isDay = obj.optJSONArray("is_day")
            val count = minOf(times.length(), temps.length())
            val result = ArrayList<HourlyForecast>(count)
            for (i in 0 until count) {
                val timeText = times.optString(i, "")
                val temp = temps.optDouble(i, Double.NaN)
                if (timeText.isBlank() || !temp.isFinite()) continue
                val local = try {
                    LocalDateTime.parse(timeText, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                } catch (_: Exception) {
                    continue
                }
                val code = codes?.optInt(i, 0) ?: 0
                val dayFlag = isDay?.let { arr ->
                    if (i < arr.length()) arr.optInt(i, 1) != 0 else null
                } ?: (local.hour in 6..18)
                result += HourlyForecast(
                    timeMillis = local.atZone(zone).toInstant().toEpochMilli(),
                    temperatureC = temp,
                    weatherCode = code,
                    isDay = dayFlag,
                )
            }
            result.sortedBy { it.timeMillis }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseDaily(obj: JSONObject?, zone: ZoneId): List<DailyForecast> {
        if (obj == null) return emptyList()
        return try {
            val times = obj.optJSONArray("time") ?: return emptyList()
            val highs = obj.optJSONArray("temperature_2m_max") ?: return emptyList()
            val lows = obj.optJSONArray("temperature_2m_min") ?: return emptyList()
            val codes = obj.optJSONArray("weather_code")
            val sunrises = obj.optJSONArray("sunrise")
            val sunsets = obj.optJSONArray("sunset")
            val count = minOf(times.length(), highs.length(), lows.length())
            val result = ArrayList<DailyForecast>(count)
            for (i in 0 until count) {
                val dateText = times.optString(i, "")
                val high = highs.optDouble(i, Double.NaN)
                val low = lows.optDouble(i, Double.NaN)
                if (dateText.isBlank() || !high.isFinite() || !low.isFinite()) continue
                val date = try {
                    LocalDate.parse(dateText, DateTimeFormatter.ISO_LOCAL_DATE)
                } catch (_: Exception) {
                    continue
                }
                result += DailyForecast(
                    epochDay = date.toEpochDay(),
                    highC = high,
                    lowC = low,
                    weatherCode = codes?.optInt(i, 0) ?: 0,
                    sunriseMillis = parseLocalMillis(sunrises, i, zone),
                    sunsetMillis = parseLocalMillis(sunsets, i, zone),
                )
            }
            result.sortedBy { it.epochDay }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseLocalMillis(array: org.json.JSONArray?, index: Int, zone: ZoneId): Long? {
        if (array == null || index >= array.length()) return null
        val text = array.optString(index, "")
        if (text.isBlank()) return null
        return try {
            LocalDateTime.parse(text, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }

    /** Today's daily forecast in the device timezone, or null when unavailable. */
    fun today(
        daily: List<DailyForecast>,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): DailyForecast? {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().toEpochDay()
        return daily.firstOrNull { it.epochDay == today }
    }

    /**
     * Picks the current hour and the following `count - 1` hours from an hourly series.
     * Only points at or after the start of the current hour are returned.
     */
    fun upcomingHours(
        hourly: List<HourlyForecast>,
        nowMillis: Long,
        count: Int = Tuning.TodayHourlyCount,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<HourlyForecast> {
        if (count <= 0) return emptyList()
        val nowHour = Instant.ofEpochMilli(nowMillis).atZone(zone).truncatedTo(ChronoUnit.HOURS)
            .toInstant().toEpochMilli()
        return hourly.asSequence()
            .filter { it.timeMillis >= nowHour }
            .sortedBy { it.timeMillis }
            .take(count)
            .toList()
    }

    /** Up to `count` forecast days starting from the local day containing `nowMillis`. */
    fun nextDays(
        daily: List<DailyForecast>,
        nowMillis: Long,
        count: Int = Tuning.TodayForecastDays,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<DailyForecast> {
        if (count <= 0) return emptyList()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().toEpochDay()
        return daily.asSequence()
            .filter { it.epochDay >= today }
            .sortedBy { it.epochDay }
            .take(count)
            .toList()
    }

    /** "Today", "Tomorrow" or a short weekday name for a forecast day. */
    fun dayLabel(
        epochDay: Long,
        todayEpochDay: Long,
        locale: Locale = Locale.US,
        todayLabel: String = "Today",
        tomorrowLabel: String = "Tomorrow",
    ): String {
        val diff = epochDay - todayEpochDay
        return when (diff) {
            0L -> todayLabel
            1L -> tomorrowLabel
            else -> LocalDate.ofEpochDay(epochDay).dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
        }
    }

    /** Hour label for an hourly cell, e.g. "14:00" in 24 h mode or "2 PM" in 12 h mode. */
    fun hourLabel(
        timeMillis: Long,
        hourFormat: ClockHourFormat,
        system24Hour: Boolean,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.US,
    ): String {
        val use24 = when (hourFormat) {
            ClockHourFormat.Hour24 -> true
            ClockHourFormat.Hour12 -> false
            ClockHourFormat.System -> system24Hour
        }
        val time = Instant.ofEpochMilli(timeMillis).atZone(zone)
        return if (use24) {
            String.format(Locale.US, "%02d:00", time.hour)
        } else {
            val hour = when {
                time.hour == 0 -> 12
                time.hour > 12 -> time.hour - 12
                else -> time.hour
            }
            val suffix = if (time.hour < 12) "AM" else "PM"
            "$hour $suffix"
        }
    }

    /** Parses an Open-Meteo "HH:mm" or ISO local datetime into epoch millis (test helper). */
    fun parseLocalTime(text: String, zone: ZoneId = ZoneOffset.UTC): Long =
        LocalDateTime.parse(text, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    fun batteryPercent(level: Int, scale: Int): Int? {
        if (scale <= 0 || level < 0) return null
        return (level * 100f / scale).roundToInt().coerceIn(0, 100)
    }
}
