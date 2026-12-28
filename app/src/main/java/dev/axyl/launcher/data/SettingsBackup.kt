package dev.axyl.launcher.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Versioned JSON backup used by Home Screen Settings -> Export/Import. Unknown or older/missing
 * fields fall back to defaults; malformed input returns null and leaves live settings untouched.
 */
object SettingsBackup {
    const val VERSION = 2

    data class Restored(val launcher: LauncherSettings, val clock: ClockPreferences)

    fun encode(settings: LauncherSettings, clock: ClockPreferences = ClockPreferences()): String {
        val root = JSONObject()
        root.put("version", VERSION)
        root.put("favorites", JSONArray(settings.favorites))
        root.put("folders", FolderCodec.toJsonArray(settings.folders))
        root.put("calendarShowEvents", settings.calendarShowEvents)
        root.put("calendarShowDate", clock.showDate)
        root.put("weatherEnabled", settings.weatherEnabled)
        root.put("weatherUnit", settings.weatherUnit.storageKey)
        root.put("mediaPlayerEnabled", settings.mediaPlayerEnabled)
        root.put("batteryPercentageEnabled", settings.batteryPercentageEnabled)

        val renames = JSONObject()
        for ((key, label) in settings.renameOverrides) renames.put(key, label)
        root.put("renames", renames)
        root.put("hiddenApps", JSONArray(settings.hiddenApps.toList().sorted()))

        root.put("clockStyle", clock.styleId)
        root.put("clockHourFormat", clock.hourFormat.storageKey)
        root.put("clockSizeScale", clock.sizeScale.toDouble())
        root.put("clockAlignment", clock.alignment.storageKey)
        root.put("iconSizeDp", settings.iconSizeDp.toDouble())
        root.put("rowSpacingDp", settings.rowSpacingDp.toDouble())
        root.put("labelSizeSp", settings.labelSizeSp.toDouble())
        root.put("accentColorArgb", settings.accentColorArgb)
        root.put("font", settings.font.storageKey)
        root.put("iconPackPackage", settings.iconPackPackage)
        root.put("waveAmplitudeDp", settings.waveAmplitudeDp.toDouble())
        root.put("waveWidthDp", settings.waveWidthDp.toDouble())
        root.put("hapticsEnabled", settings.hapticsEnabled)
        root.put("leftHanded", settings.leftHanded)
        root.put("textContrast", settings.textContrast)
        root.put("showNotificationDots", settings.showNotificationDots)
        root.put("iconShape", settings.iconShape.storageKey)
        root.put("tintedIcons", settings.tintedIcons)
        root.put("doubleTapToLock", settings.doubleTapToLock)
        root.put("lockHiddenApps", settings.lockHiddenApps)
        return root.toString(2)
    }

    fun decode(raw: String): Restored? {
        return try {
            val root = JSONObject(raw)
            if (root.optInt("version", VERSION) > VERSION) return null
            val d = LauncherSettings()

            val favorites = root.optJSONArray("favorites")?.let { array ->
                buildList {
                    for (i in 0 until array.length()) {
                        val key = array.optString(i, "").trim()
                        if (key.isNotEmpty()) add(key)
                    }
                }
            } ?: d.favorites

            val folders = root.optJSONArray("folders")?.let { FolderCodec.fromJsonArray(it) } ?: d.folders

            val renames = root.optJSONObject("renames")?.let { obj ->
                buildMap {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val label = obj.optString(key, "")
                        if (key.isNotBlank() && label.isNotBlank()) put(key, label)
                    }
                }
            } ?: d.renameOverrides

            val hidden = root.optJSONArray("hiddenApps")?.let { array ->
                buildSet {
                    for (i in 0 until array.length()) {
                        val key = array.optString(i, "").trim()
                        if (key.isNotEmpty()) add(key)
                    }
                }
            } ?: d.hiddenApps

            fun bool(key: String, fallback: Boolean): Boolean =
                if (root.has(key)) root.optBoolean(key, fallback) else fallback

            fun string(key: String, fallback: String): String =
                if (root.has(key) && !root.isNull(key)) root.optString(key, fallback) else fallback

            fun float(key: String, fallback: Float): Float =
                if (root.has(key)) root.optDouble(key, fallback.toDouble()).toFloat() else fallback

            val decoded = LauncherSettings(
                favorites = favorites,
                folders = folders,
                favoritesSeeded = true,
                rolePrompted = true,
                calendarShowEvents = bool("calendarShowEvents", d.calendarShowEvents),
                weatherEnabled = bool("weatherEnabled", d.weatherEnabled),
                weatherUnit = CustomizationRules.temperatureUnitOrNull(string("weatherUnit", "")) ?: d.weatherUnit,
                mediaPlayerEnabled = bool("mediaPlayerEnabled", d.mediaPlayerEnabled),
                batteryPercentageEnabled = bool("batteryPercentageEnabled", d.batteryPercentageEnabled),
                renameOverrides = renames,
                hiddenApps = hidden,
                iconSizeDp = float("iconSizeDp", d.iconSizeDp),
                rowSpacingDp = float("rowSpacingDp", d.rowSpacingDp),
                labelSizeSp = float("labelSizeSp", d.labelSizeSp),
                accentColorArgb = if (root.has("accentColorArgb")) root.optInt("accentColorArgb", d.accentColorArgb) else d.accentColorArgb,
                font = CustomizationRules.launcherFontOrNull(string("font", "")) ?: d.font,
                iconPackPackage = string("iconPackPackage", d.iconPackPackage),
                waveAmplitudeDp = float("waveAmplitudeDp", d.waveAmplitudeDp),
                waveWidthDp = float("waveWidthDp", d.waveWidthDp),
                hapticsEnabled = bool("hapticsEnabled", d.hapticsEnabled),
                leftHanded = bool("leftHanded", d.leftHanded),
                textContrast = bool("textContrast", d.textContrast),
                showNotificationDots = bool("showNotificationDots", d.showNotificationDots),
                iconShape = CustomizationRules.iconShapeOrNull(string("iconShape", "")) ?: d.iconShape,
                tintedIcons = bool("tintedIcons", d.tintedIcons),
                doubleTapToLock = bool("doubleTapToLock", d.doubleTapToLock),
                lockHiddenApps = bool("lockHiddenApps", d.lockHiddenApps),
            )
            val defaults = ClockPreferences()
            val clock = ClockPreferenceRules.sanitize(
                ClockPreferences(
                    styleId = ClockPreferenceRules.styleIdOrNull(string("clockStyle", "")) ?: defaults.styleId,
                    hourFormat = CustomizationRules.clockHourFormatOrNull(string("clockHourFormat", "")) ?: defaults.hourFormat,
                    showDate = bool("calendarShowDate", defaults.showDate),
                    sizeScale = float("clockSizeScale", defaults.sizeScale),
                    alignment = ClockPreferenceRules.alignmentOrNull(string("clockAlignment", "")) ?: defaults.alignment,
                ),
            )
            Restored(CustomizationRules.sanitize(decoded), clock)
        } catch (_: Exception) {
            null
        }
    }
}
