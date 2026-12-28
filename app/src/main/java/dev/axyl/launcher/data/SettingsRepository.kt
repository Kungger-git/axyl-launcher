package dev.axyl.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.axyl.launcher.Tuning
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.UUID

data class LauncherSettings(
    /** Ordered Home slots: app keys and folder tokens. Persistence keeps this key for migration. */
    val favorites: List<String> = emptyList(),
    val folders: List<AppFolder> = emptyList(),
    val favoritesSeeded: Boolean = false,
    val rolePrompted: Boolean = false,
    val calendarShowEvents: Boolean = true,
    val weatherEnabled: Boolean = false,
    val weatherUnit: TemperatureUnit = TemperatureUnit.Celsius,
    val mediaPlayerEnabled: Boolean = false,
    val batteryPercentageEnabled: Boolean = false,
    // Step 4: customization and app management.
    val renameOverrides: Map<String, String> = emptyMap(),
    val hiddenApps: Set<String> = emptySet(),
    val iconSizeDp: Float = Tuning.FavoriteIconSizeDp,
    val rowSpacingDp: Float = Tuning.FavoriteRowHeightDp,
    val labelSizeSp: Float = Tuning.FavoriteLabelFontSizeSp,
    val accentColorArgb: Int = Tuning.DefaultAccentArgb,
    val font: LauncherFont = LauncherFont.Nunito,
    val iconPackPackage: String = "",
    val waveAmplitudeDp: Float = Tuning.WaveAmplitudeMaxDp,
    val waveWidthDp: Float = Tuning.WaveSigmaDp,
    val hapticsEnabled: Boolean = true,
    val leftHanded: Boolean = false,
    val textContrast: Boolean = false,
    // Step 5: AppWidgetHost ids pinned to Axyl's widget page (device-local, never imported).
    val pinnedWidgetIds: List<Int> = emptyList(),
    // Tier A/B: notification dots, icon appearance and privacy gestures.
    val showNotificationDots: Boolean = false,
    val iconShape: IconShape = IconShape.System,
    val tintedIcons: Boolean = false,
    val doubleTapToLock: Boolean = false,
    val lockHiddenApps: Boolean = false,
)

private val Context.axylDataStore: DataStore<Preferences> by preferencesDataStore(name = "axyl_settings")

/** Preferences DataStore is the single source of truth for everything that persists. */
class SettingsRepository(context: Context) {
    private val dataStore = context.applicationContext.axylDataStore

    private object Keys {
        val favorites = stringPreferencesKey("favorites")
        val folders = stringPreferencesKey("folders")
        val favoritesSeeded = booleanPreferencesKey("favorites_seeded")
        val rolePrompted = booleanPreferencesKey("role_prompted")
        val calendarShowEvents = booleanPreferencesKey("calendar_show_events")
        val calendarShowDate = booleanPreferencesKey("calendar_show_date")
        val weatherEnabled = booleanPreferencesKey("weather_enabled")
        val weatherUnit = stringPreferencesKey("weather_unit")
        val mediaPlayerEnabled = booleanPreferencesKey("media_player_enabled")
        val batteryPercentageEnabled = booleanPreferencesKey("battery_percentage_enabled")

        val renames = stringPreferencesKey("renames")
        val hiddenApps = stringPreferencesKey("hidden_apps")
        val clockStyle = stringPreferencesKey("clock_style")
        val clockHourFormat = stringPreferencesKey("clock_hour_format")
        val clockSizeScale = floatPreferencesKey("clock_size_scale")
        val clockAlignment = stringPreferencesKey("clock_alignment")
        val iconSizeDp = floatPreferencesKey("icon_size_dp")
        val rowSpacingDp = floatPreferencesKey("row_spacing_dp")
        val labelSizeSp = floatPreferencesKey("label_size_sp")
        val accentColorArgb = intPreferencesKey("accent_color_argb")
        val font = stringPreferencesKey("font")
        val iconPackPackage = stringPreferencesKey("icon_pack_package")
        val waveAmplitudeDp = floatPreferencesKey("wave_amplitude_dp")
        val waveWidthDp = floatPreferencesKey("wave_width_dp")
        val hapticsEnabled = booleanPreferencesKey("haptics_enabled")
        val leftHanded = booleanPreferencesKey("left_handed")
        val textContrast = booleanPreferencesKey("text_contrast")
        val pinnedWidgets = stringPreferencesKey("pinned_widgets")
        val showNotificationDots = booleanPreferencesKey("show_notification_dots")
        val iconShape = stringPreferencesKey("icon_shape")
        val tintedIcons = booleanPreferencesKey("tinted_icons")
        val doubleTapToLock = booleanPreferencesKey("double_tap_to_lock")
        val lockHiddenApps = booleanPreferencesKey("lock_hidden_apps")
    }

    private val preferences: Flow<Preferences> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }

    /** Null until the first disk read finishes, so first-run seeding can never race a saved list. */
    val settings: Flow<LauncherSettings?> = preferences
        .map { prefs ->
            val defaults = LauncherSettings()
            CustomizationRules.sanitize(
                LauncherSettings(
                    favorites = SettingsCodec.decodeList(prefs[Keys.favorites]),
                    folders = FolderCodec.decode(prefs[Keys.folders]),
                    favoritesSeeded = prefs[Keys.favoritesSeeded] ?: false,
                    rolePrompted = prefs[Keys.rolePrompted] ?: false,
                    calendarShowEvents = prefs[Keys.calendarShowEvents] ?: true,
                    weatherEnabled = prefs[Keys.weatherEnabled] ?: false,
                    weatherUnit = CustomizationRules.temperatureUnitOrNull(prefs[Keys.weatherUnit]) ?: defaults.weatherUnit,
                    mediaPlayerEnabled = prefs[Keys.mediaPlayerEnabled] ?: false,
                    batteryPercentageEnabled = prefs[Keys.batteryPercentageEnabled] ?: false,
                    renameOverrides = SettingsCodec.decodeMap(prefs[Keys.renames]),
                    hiddenApps = SettingsCodec.decodeSet(prefs[Keys.hiddenApps]),
                    iconSizeDp = prefs[Keys.iconSizeDp] ?: defaults.iconSizeDp,
                    rowSpacingDp = prefs[Keys.rowSpacingDp] ?: defaults.rowSpacingDp,
                    labelSizeSp = prefs[Keys.labelSizeSp] ?: defaults.labelSizeSp,
                    accentColorArgb = prefs[Keys.accentColorArgb] ?: defaults.accentColorArgb,
                    font = CustomizationRules.launcherFontOrNull(prefs[Keys.font]) ?: defaults.font,
                    iconPackPackage = prefs[Keys.iconPackPackage] ?: defaults.iconPackPackage,
                    waveAmplitudeDp = prefs[Keys.waveAmplitudeDp] ?: defaults.waveAmplitudeDp,
                    waveWidthDp = prefs[Keys.waveWidthDp] ?: defaults.waveWidthDp,
                    hapticsEnabled = prefs[Keys.hapticsEnabled] ?: defaults.hapticsEnabled,
                    leftHanded = prefs[Keys.leftHanded] ?: defaults.leftHanded,
                    textContrast = prefs[Keys.textContrast] ?: defaults.textContrast,
                    pinnedWidgetIds = SettingsCodec.decodeList(prefs[Keys.pinnedWidgets])
                        .mapNotNull { it.toIntOrNull() },
                    showNotificationDots = prefs[Keys.showNotificationDots] ?: defaults.showNotificationDots,
                    iconShape = CustomizationRules.iconShapeOrNull(prefs[Keys.iconShape]) ?: defaults.iconShape,
                    tintedIcons = prefs[Keys.tintedIcons] ?: defaults.tintedIcons,
                    doubleTapToLock = prefs[Keys.doubleTapToLock] ?: defaults.doubleTapToLock,
                    lockHiddenApps = prefs[Keys.lockHiddenApps] ?: defaults.lockHiddenApps,
                ),
            )
        }
        .distinctUntilChanged()

    /** Clock-only state. Updating a clock option never emits on [settings]. */
    val clockPreferences: Flow<ClockPreferences> = preferences
        .map { prefs ->
            val defaults = ClockPreferences()
            ClockPreferenceRules.sanitize(
                ClockPreferences(
                    styleId = ClockPreferenceRules.styleIdOrNull(prefs[Keys.clockStyle]) ?: defaults.styleId,
                    hourFormat = CustomizationRules.clockHourFormatOrNull(prefs[Keys.clockHourFormat]) ?: defaults.hourFormat,
                    showDate = prefs[Keys.calendarShowDate] ?: defaults.showDate,
                    sizeScale = prefs[Keys.clockSizeScale] ?: defaults.sizeScale,
                    alignment = ClockPreferenceRules.alignmentOrNull(prefs[Keys.clockAlignment]) ?: defaults.alignment,
                ),
            )
        }
        .distinctUntilChanged()

    // ------------------------------------------------------------ Home folders and favorites

    private fun readLayout(
        prefs: Preferences,
        hidden: Set<String> = SettingsCodec.decodeSet(prefs[Keys.hiddenApps]),
    ): HomeLayout = HomeLayoutRules.sanitize(
        HomeLayoutRules.fromStored(
            slots = SettingsCodec.decodeList(prefs[Keys.favorites]),
            folders = FolderCodec.decode(prefs[Keys.folders]),
        ),
        hiddenApps = hidden,
    )

    private fun MutablePreferences.writeLayout(layout: HomeLayout) {
        this[Keys.favorites] = SettingsCodec.encodeList(HomeLayoutRules.toStored(layout))
        this[Keys.folders] = FolderCodec.encode(layout.folders)
    }

    private suspend fun updateLayout(transform: (HomeLayout) -> HomeLayout) {
        dataStore.edit { prefs ->
            val hidden = SettingsCodec.decodeSet(prefs[Keys.hiddenApps])
            val next = HomeLayoutRules.sanitize(transform(readLayout(prefs, hidden)), hidden)
            prefs.writeLayout(next)
            prefs[Keys.favoritesSeeded] = true
        }
    }

    suspend fun seedFavorites(keys: List<String>) {
        dataStore.edit { prefs ->
            if (prefs[Keys.favoritesSeeded] != true) {
                prefs[Keys.favorites] = SettingsCodec.encodeList(keys)
                prefs[Keys.folders] = FolderCodec.encode(emptyList())
                prefs[Keys.favoritesSeeded] = true
            }
        }
    }

    suspend fun markRolePrompted() {
        dataStore.edit { prefs -> prefs[Keys.rolePrompted] = true }
    }

    suspend fun setCalendarShowEvents(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.calendarShowEvents] = enabled }
    }

    suspend fun setCalendarShowDate(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.calendarShowDate] = enabled }
    }

    suspend fun setWeatherEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.weatherEnabled] = enabled }
    }

    suspend fun setWeatherUnit(unit: TemperatureUnit) {
        dataStore.edit { prefs -> prefs[Keys.weatherUnit] = unit.storageKey }
    }

    suspend fun setMediaPlayerEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.mediaPlayerEnabled] = enabled }
    }

    suspend fun setBatteryPercentageEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.batteryPercentageEnabled] = enabled }
    }

    // ------------------------------------------------------------ step 4 customization

    suspend fun setFavorites(keys: List<String>) {
        updateLayout { layout -> HomeLayoutRules.reorderTopLevel(layout, keys) }
    }

    suspend fun addFavorite(key: String) {
        if (key.isBlank()) return
        updateLayout { layout -> HomeLayoutRules.addAppToHome(layout, key) }
    }

    suspend fun removeFavorite(key: String) {
        if (key.isBlank()) return
        updateLayout { layout -> HomeLayoutRules.removeAppFromHome(layout, key) }
    }

    suspend fun createFolderWithApp(
        appKey: String,
        name: String,
        folderId: String = UUID.randomUUID().toString(),
    ) {
        updateLayout { layout -> HomeLayoutRules.addAppToNewFolder(layout, appKey, folderId, name) }
    }

    suspend fun addAppToFolder(appKey: String, folderId: String) {
        updateLayout { layout -> HomeLayoutRules.addAppToFolder(layout, appKey, folderId) }
    }

    suspend fun removeAppFromFolder(appKey: String) {
        updateLayout { layout -> HomeLayoutRules.removeAppFromFolder(layout, appKey) }
    }

    suspend fun removeFolder(folderId: String) {
        updateLayout { layout -> HomeLayoutRules.removeFolder(layout, folderId) }
    }

    suspend fun renameFolder(folderId: String, name: String) {
        updateLayout { layout -> HomeLayoutRules.renameFolder(layout, folderId, name) }
    }

    suspend fun reorderFolderApps(folderId: String, orderedKeys: List<String>) {
        updateLayout { layout -> HomeLayoutRules.reorderFolderApps(layout, folderId, orderedKeys) }
    }

    suspend fun setRename(key: String, label: String?) {
        if (key.isBlank()) return
        val cleaned = label?.let { SettingsCodec.cleanLabel(it) }.orEmpty()
        dataStore.edit { prefs ->
            val current = SettingsCodec.decodeMap(prefs[Keys.renames]).toMutableMap()
            if (cleaned.isEmpty()) current.remove(key) else current[key] = cleaned
            prefs[Keys.renames] = SettingsCodec.encodeMap(current)
        }
    }

    suspend fun hideApp(key: String) {
        if (key.isBlank()) return
        dataStore.edit { prefs ->
            val hidden = SettingsCodec.decodeSet(prefs[Keys.hiddenApps]).toMutableSet()
            hidden += key
            prefs[Keys.hiddenApps] = SettingsCodec.encodeSet(hidden)
            val layout = HomeLayoutRules.removeAppFromHome(readLayout(prefs, hidden), key)
            prefs.writeLayout(HomeLayoutRules.sanitize(layout, hidden))
        }
    }

    suspend fun unhideApp(key: String) {
        dataStore.edit { prefs ->
            val hidden = SettingsCodec.decodeSet(prefs[Keys.hiddenApps])
            if (key in hidden) prefs[Keys.hiddenApps] = SettingsCodec.encodeSet(hidden - key)
        }
    }

    suspend fun setHiddenApps(keys: Set<String>) {
        dataStore.edit { prefs ->
            prefs[Keys.hiddenApps] = SettingsCodec.encodeSet(keys)
            val layout = HomeLayoutRules.sanitize(readLayout(prefs, keys), keys)
            prefs.writeLayout(layout)
        }
    }

    suspend fun setClockStyle(styleId: String) {
        val clean = ClockPreferenceRules.styleIdOrNull(styleId) ?: return
        dataStore.edit { prefs -> prefs[Keys.clockStyle] = clean }
    }

    suspend fun setClockHourFormat(format: ClockHourFormat) {
        dataStore.edit { prefs -> prefs[Keys.clockHourFormat] = format.storageKey }
    }

    suspend fun setClockSizeScale(value: Float) {
        val v = ClockPreferenceRules.clampSizeScale(value)
        dataStore.edit { prefs -> prefs[Keys.clockSizeScale] = v }
    }

    suspend fun setClockAlignment(alignment: ClockAlignment) {
        dataStore.edit { prefs -> prefs[Keys.clockAlignment] = alignment.storageKey }
    }

    suspend fun setIconSizeDp(value: Float) {
        val v = CustomizationRules.clampIconSize(value)
        dataStore.edit { prefs -> prefs[Keys.iconSizeDp] = v }
    }

    suspend fun setRowSpacingDp(value: Float) {
        val v = CustomizationRules.clampRowSpacing(value)
        dataStore.edit { prefs -> prefs[Keys.rowSpacingDp] = v }
    }

    suspend fun setLabelSizeSp(value: Float) {
        val v = CustomizationRules.clampLabelSize(value)
        dataStore.edit { prefs -> prefs[Keys.labelSizeSp] = v }
    }

    suspend fun setAccentColorArgb(value: Int) {
        val v = CustomizationRules.sanitizeAccent(value)
        dataStore.edit { prefs -> prefs[Keys.accentColorArgb] = v }
    }

    suspend fun setFont(font: LauncherFont) {
        dataStore.edit { prefs -> prefs[Keys.font] = font.storageKey }
    }

    suspend fun setIconPack(packageName: String) {
        dataStore.edit { prefs -> prefs[Keys.iconPackPackage] = packageName.trim() }
    }

    suspend fun setWaveAmplitudeDp(value: Float) {
        val v = CustomizationRules.clampWaveAmplitude(value)
        dataStore.edit { prefs -> prefs[Keys.waveAmplitudeDp] = v }
    }

    suspend fun setWaveWidthDp(value: Float) {
        val v = CustomizationRules.clampWaveWidth(value)
        dataStore.edit { prefs -> prefs[Keys.waveWidthDp] = v }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.hapticsEnabled] = enabled }
    }

    suspend fun setLeftHanded(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.leftHanded] = enabled }
    }

    suspend fun setTextContrast(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.textContrast] = enabled }
    }

    suspend fun setShowNotificationDots(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.showNotificationDots] = enabled }
    }

    suspend fun setIconShape(shape: IconShape) {
        dataStore.edit { prefs -> prefs[Keys.iconShape] = shape.storageKey }
    }

    suspend fun setTintedIcons(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.tintedIcons] = enabled }
    }

    suspend fun setDoubleTapToLock(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.doubleTapToLock] = enabled }
    }

    suspend fun setLockHiddenApps(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[Keys.lockHiddenApps] = enabled }
    }

    // ------------------------------------------------------------- step 5 app widgets

    suspend fun setPinnedWidgetIds(ids: List<Int>) {
        val clean = CustomizationRules.sanitizeWidgetIds(ids)
        dataStore.edit { prefs ->
            prefs[Keys.pinnedWidgets] = SettingsCodec.encodeList(clean.map { it.toString() })
        }
    }

    suspend fun addPinnedWidget(id: Int) {
        if (id <= 0) return
        dataStore.edit { prefs ->
            val current = SettingsCodec.decodeList(prefs[Keys.pinnedWidgets]).mapNotNull { it.toIntOrNull() }
            if (id !in current) {
                prefs[Keys.pinnedWidgets] = SettingsCodec.encodeList((current + id).map { it.toString() })
            }
        }
    }

    suspend fun removePinnedWidget(id: Int) {
        dataStore.edit { prefs ->
            val current = SettingsCodec.decodeList(prefs[Keys.pinnedWidgets]).mapNotNull { it.toIntOrNull() }
            if (id in current) {
                prefs[Keys.pinnedWidgets] = SettingsCodec.encodeList((current - id).map { it.toString() })
            }
        }
    }

    suspend fun movePinnedWidget(id: Int, delta: Int) {
        dataStore.edit { prefs ->
            val current = SettingsCodec.decodeList(prefs[Keys.pinnedWidgets]).mapNotNull { it.toIntOrNull() }
            val from = current.indexOf(id)
            if (from < 0) return@edit
            val to = (from + delta).coerceIn(0, current.lastIndex)
            if (to == from) return@edit
            val moved = current.toMutableList()
            moved.removeAt(from)
            moved.add(to, id)
            prefs[Keys.pinnedWidgets] = SettingsCodec.encodeList(moved.map { it.toString() })
        }
    }

    /** Applies a decoded backup atomically, preserving the HOME-role bookkeeping flags. */
    suspend fun importSettings(imported: LauncherSettings, clock: ClockPreferences = ClockPreferences()) {
        val s = CustomizationRules.sanitize(imported)
        val c = ClockPreferenceRules.sanitize(clock)
        dataStore.edit { prefs ->
            prefs[Keys.favorites] = SettingsCodec.encodeList(s.favorites)
            prefs[Keys.folders] = FolderCodec.encode(s.folders)
            prefs[Keys.favoritesSeeded] = true
            prefs[Keys.rolePrompted] = true
            prefs[Keys.calendarShowEvents] = s.calendarShowEvents
            prefs[Keys.calendarShowDate] = c.showDate
            prefs[Keys.weatherEnabled] = s.weatherEnabled
            prefs[Keys.weatherUnit] = s.weatherUnit.storageKey
            prefs[Keys.mediaPlayerEnabled] = s.mediaPlayerEnabled
            prefs[Keys.batteryPercentageEnabled] = s.batteryPercentageEnabled
            prefs[Keys.renames] = SettingsCodec.encodeMap(s.renameOverrides)
            prefs[Keys.hiddenApps] = SettingsCodec.encodeSet(s.hiddenApps)
            prefs[Keys.clockStyle] = c.styleId
            prefs[Keys.clockHourFormat] = c.hourFormat.storageKey
            prefs[Keys.clockSizeScale] = c.sizeScale
            prefs[Keys.clockAlignment] = c.alignment.storageKey
            prefs[Keys.iconSizeDp] = s.iconSizeDp
            prefs[Keys.rowSpacingDp] = s.rowSpacingDp
            prefs[Keys.labelSizeSp] = s.labelSizeSp
            prefs[Keys.accentColorArgb] = s.accentColorArgb
            prefs[Keys.font] = s.font.storageKey
            prefs[Keys.iconPackPackage] = s.iconPackPackage
            prefs[Keys.waveAmplitudeDp] = s.waveAmplitudeDp
            prefs[Keys.waveWidthDp] = s.waveWidthDp
            prefs[Keys.hapticsEnabled] = s.hapticsEnabled
            prefs[Keys.leftHanded] = s.leftHanded
            prefs[Keys.textContrast] = s.textContrast
            prefs[Keys.showNotificationDots] = s.showNotificationDots
            prefs[Keys.iconShape] = s.iconShape.storageKey
            prefs[Keys.tintedIcons] = s.tintedIcons
            prefs[Keys.doubleTapToLock] = s.doubleTapToLock
            prefs[Keys.lockHiddenApps] = s.lockHiddenApps
        }
    }
}
