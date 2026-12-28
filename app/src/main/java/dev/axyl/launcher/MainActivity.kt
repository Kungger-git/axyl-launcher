package dev.axyl.launcher

import android.Manifest
import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.SearchManager
import android.app.admin.DevicePolicyManager
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import android.provider.AlarmClock
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.axyl.launcher.admin.AxylDeviceAdminReceiver
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.apps.AppRepository
import dev.axyl.launcher.apps.DefaultFavorites
import dev.axyl.launcher.apps.IconPackCatalog
import dev.axyl.launcher.apps.IconPackInfo
import dev.axyl.launcher.apps.LauncherIndex
import dev.axyl.launcher.apps.ProfileHandles
import dev.axyl.launcher.calendar.CalendarEvent
import dev.axyl.launcher.calendar.CalendarEvents
import dev.axyl.launcher.clock.ClockTimeSource
import dev.axyl.launcher.data.ClockPreferences
import dev.axyl.launcher.data.LauncherSettings
import dev.axyl.launcher.data.SettingsBackup
import dev.axyl.launcher.data.SettingsRepository
import dev.axyl.launcher.media.MediaHub
import dev.axyl.launcher.media.AxylNotificationListener
import dev.axyl.launcher.notifications.NotificationCenter
import dev.axyl.launcher.ui.HomeActions
import dev.axyl.launcher.ui.HomeItemResolver
import dev.axyl.launcher.ui.HomeScreen
import dev.axyl.launcher.ui.AxylTheme
import dev.axyl.launcher.ui.clock.ClockRuntime
import dev.axyl.launcher.ui.clock.ClockRuntimeSync
import dev.axyl.launcher.ui.clock.LocalClockRuntime
import dev.axyl.launcher.ui.press.PressAnchor
import dev.axyl.launcher.ui.press.PressLaunch
import dev.axyl.launcher.weather.WeatherMath
import dev.axyl.launcher.weather.WeatherRepository
import dev.axyl.launcher.widgets.WidgetHostManager
import dev.axyl.launcher.widgets.WidgetProviderOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The only Activity. It owns the transparent wallpaper window, the launcher repository, the
 * Preferences DataStore-backed settings, the minute clock broadcast and the one-time HOME-role
 * request. Everything visible is Compose.
 */
class MainActivity : ComponentActivity() {
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var clockSource: ClockTimeSource
    private lateinit var appRepository: AppRepository
    private lateinit var roleLauncher: ActivityResultLauncher<Intent>

    private lateinit var widgetHost: WidgetHostManager
    private lateinit var widgetBindLauncher: ActivityResultLauncher<Intent>
    private lateinit var widgetConfigureLauncher: ActivityResultLauncher<Intent>
    private lateinit var widgetReconfigureLauncher: ActivityResultLauncher<Intent>
    private lateinit var deviceAdminLauncher: ActivityResultLauncher<Intent>
    private lateinit var hiddenAppsLauncher: ActivityResultLauncher<Intent>
    private var pendingWidgetId: Int? = null
    private var pendingWidgetComponent: ComponentName? = null
    private var pendingReconfigureId: Int? = null
    private var pendingHiddenAppsOpen: (() -> Unit)? = null

    private val homeReset = mutableStateOf(0)
    private val resumeTick = mutableStateOf(0)
    private val widgetRevision = mutableStateOf(0)
    private val permissionRevision = mutableIntStateOf(0)
    private val batteryPercent = mutableStateOf<Int?>(null)
    private val nextAlarmMillis = mutableStateOf<Long?>(null)
    private val hardwareSearchRequest = mutableStateOf<Pair<Int, String>?>(null)
    private var hardwareSearchCounter = 0
    private var homeKeyEntryEligible = false
    private var receiverRegistered = false
    private var packageReceiverRegistered = false
    private var batteryRegistered = false
    private var roleRequested = false

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshClock()
        }
    }

    // Icon packs may be installed or removed while Axyl stays in front; re-query the catalog.
    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            resumeTick.value += 1
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            batteryPercent.value = WeatherMath.batteryPercent(level, scale)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureTransparentWindow()

        settingsRepository = SettingsRepository(applicationContext)
        clockSource = ClockTimeSource(applicationContext)
        appRepository = AppRepository(applicationContext)
        widgetHost = WidgetHostManager(applicationContext)
        roleLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            refreshClock()
        }
        widgetBindLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val id = pendingWidgetId
            if (result.resultCode == RESULT_OK && id != null) {
                continueWidgetAfterBind(id)
            } else {
                cleanupPendingWidget()
            }
        }
        widgetConfigureLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val id = pendingWidgetId
            if (result.resultCode == RESULT_OK && id != null) {
                finalizePendingWidget(id)
            } else {
                cleanupPendingWidget()
            }
        }
        widgetReconfigureLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val id = pendingReconfigureId
            pendingReconfigureId = null
            if (result.resultCode == RESULT_OK && id != null) {
                widgetHost.refresh(id)
                widgetRevision.value += 1
            }
        }
        deviceAdminLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val granted = result.resultCode == RESULT_OK && isDeviceAdminActive()
            lifecycleScope.launch { settingsRepository.setDoubleTapToLock(granted) }
            if (!granted) {
                Toast.makeText(this, getString(R.string.device_admin_not_enabled), Toast.LENGTH_SHORT).show()
            }
        }
        hiddenAppsLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val pending = pendingHiddenAppsOpen
            pendingHiddenAppsOpen = null
            if (result.resultCode == RESULT_OK) {
                pending?.invoke()
            } else {
                Toast.makeText(this, getString(R.string.authentication_cancelled), Toast.LENGTH_SHORT).show()
            }
        }
        refreshClock()

        setContent {
            val clockPreferences = remember { MutableStateFlow(ClockPreferences()) }
            LaunchedEffect(Unit) {
                settingsRepository.clockPreferences.collect { clockPreferences.value = it }
            }
            val clockRuntime = remember { ClockRuntime(clockSource, clockPreferences) }
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
            val sheetSettings = settings ?: LauncherSettings()
            CompositionLocalProvider(LocalClockRuntime provides clockRuntime) {
            ClockRuntimeSync(clockRuntime)
            AxylTheme(textContrast = sheetSettings.textContrast) {
                val context = LocalContext.current
                val rawIndex by appRepository.index.collectAsStateWithLifecycle()
                val iconVersion by appRepository.iconVersion.collectAsStateWithLifecycle()
                val resumeKey by resumeTick
                val permissionRev by permissionRevision
                val widgetRev by widgetRevision
                val battery = batteryPercent.value
                val nextAlarm = nextAlarmMillis.value
                val notificationCounts by NotificationCenter.counts.collectAsStateWithLifecycle()
                val scope = rememberCoroutineScope()

                val locationGranted = remember(permissionRev, resumeKey) { hasLocationPermission() }
                val calendarGranted = remember(permissionRev, resumeKey) {
                    checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
                }
                val mediaAccessGranted = remember(permissionRev, resumeKey) {
                    MediaHub.hasNotificationAccess(context)
                }
                val weatherRepository = remember { WeatherRepository(context) }
                val weatherState = weatherRepository.state
                val activeMedia by MediaHub.state.collectAsStateWithLifecycle()
                var calendarEvents by remember { mutableStateOf(emptyList<CalendarEvent>()) }
                var widgetProviders by remember { mutableStateOf(emptyList<WidgetProviderOption>()) }
                val pinnedWidgets = remember(sheetSettings.pinnedWidgetIds, widgetRev, resumeKey) {
                    sheetSettings.pinnedWidgetIds.map { widgetHost.describe(it) }
                }
                val visibleIndex = remember(rawIndex, settings?.renameOverrides, settings?.hiddenApps) {
                    LauncherIndex.visibleIndex(
                        raw = rawIndex,
                        renameOverrides = settings?.renameOverrides.orEmpty(),
                        hiddenApps = settings?.hiddenApps.orEmpty(),
                    )
                }
                val hiddenApps = remember(rawIndex, settings?.renameOverrides, settings?.hiddenApps) {
                    LauncherIndex.hiddenEntries(
                        raw = rawIndex,
                        renameOverrides = settings?.renameOverrides.orEmpty(),
                        hiddenApps = settings?.hiddenApps.orEmpty(),
                    )
                }
                val homeItems = remember(
                    settings?.favorites,
                    settings?.folders,
                    settings?.hiddenApps,
                    visibleIndex.byKey,
                ) {
                    val current = settings
                    if (current == null) {
                        emptyList()
                    } else {
                        HomeItemResolver.resolve(current, visibleIndex.byKey)
                    }
                }
                val recentApps = remember(visibleIndex.all) {
                    visibleIndex.all
                        .sortedWith(
                            compareByDescending<AppEntry> { it.firstInstallTime }
                                .thenBy { it.sortKey }
                                .thenBy { it.packageName },
                        )
                        .take(Tuning.RecentInstalledCount)
                }

                var iconPacks by remember { mutableStateOf(emptyList<IconPackInfo>()) }
                LaunchedEffect(resumeKey, rawIndex) {
                    iconPacks = withContext(Dispatchers.IO) { IconPackCatalog.list(context) }
                }
                LaunchedEffect(
                    sheetSettings.iconPackPackage,
                    sheetSettings.iconShape,
                    sheetSettings.tintedIcons,
                    sheetSettings.accentColorArgb,
                ) {
                    appRepository.setIconPack(sheetSettings.iconPackPackage)
                    appRepository.setIconAppearance(
                        shape = sheetSettings.iconShape,
                        tinted = sheetSettings.tintedIcons,
                        accent = sheetSettings.accentColorArgb,
                    )
                }
                LaunchedEffect(resumeKey) {
                    appRepository.refreshIfProfilesChanged()
                }

                // Step 5: feature-gated permission launchers, network/calendar refresh loops and
                // media-session/widget-provider observation.
                val locationLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions(),
                ) { result ->
                    permissionRevision.intValue += 1
                    val granted = result[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
                        result[Manifest.permission.ACCESS_FINE_LOCATION] == true
                    if (!granted && sheetSettings.weatherEnabled) {
                        weatherRepository.markPermissionMissing()
                    }
                }
                val calendarLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { _ ->
                    permissionRevision.intValue += 1
                }

                LaunchedEffect(sheetSettings.weatherEnabled, locationGranted, resumeKey) {
                    if (!sheetSettings.weatherEnabled) {
                        weatherRepository.clear()
                    } else if (!locationGranted) {
                        weatherRepository.markPermissionMissing()
                    } else {
                        weatherRepository.refresh(scope, force = false)
                    }
                }
                LaunchedEffect(sheetSettings.weatherEnabled, locationGranted) {
                    if (sheetSettings.weatherEnabled && locationGranted) {
                        while (true) {
                            delay(Tuning.WeatherRefreshIntervalMs)
                            weatherRepository.refresh(scope, force = true)
                        }
                    }
                }
                LaunchedEffect(sheetSettings.calendarShowEvents, calendarGranted, resumeKey) {
                    if (!sheetSettings.calendarShowEvents || !calendarGranted) {
                        calendarEvents = emptyList()
                    } else {
                        while (true) {
                            calendarEvents = withContext(Dispatchers.IO) {
                                CalendarEvents.query(
                                    context = context,
                                    nowMillis = System.currentTimeMillis(),
                                    lookaheadDays = Tuning.CalendarLookaheadDays,
                                    limit = Tuning.TodayEventLimit,
                                )
                            }
                            delay(Tuning.CalendarRefreshIntervalMs)
                        }
                    }
                }
                LaunchedEffect(
                    settings != null,
                    sheetSettings.mediaPlayerEnabled,
                    sheetSettings.showNotificationDots,
                    mediaAccessGranted,
                    resumeKey,
                ) {
                    // Wait for the persisted settings read so the default (dots off) never
                    // clears live counts during startup or Activity recreation.
                    if (settings == null) return@LaunchedEffect
                    if ((sheetSettings.mediaPlayerEnabled || sheetSettings.showNotificationDots) &&
                        mediaAccessGranted
                    ) {
                        MediaHub.attach(context)
                        if (sheetSettings.showNotificationDots) {
                            AxylNotificationListener.reseedActive()
                        } else {
                            NotificationCenter.clear()
                        }
                    } else {
                        MediaHub.detach()
                        NotificationCenter.clear()
                    }
                }
                LaunchedEffect(resumeKey, widgetRev) {
                    widgetProviders = withContext(Dispatchers.IO) { WidgetHostManager.listProviders(context) }
                }

                val exportLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/json"),
                ) { uri ->
                    if (uri != null) {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                try {
                                    val clock = settingsRepository.clockPreferences.first()
                                    val payload = SettingsBackup.encode(sheetSettings, clock)
                                    context.contentResolver.openOutputStream(uri)?.use { out ->
                                        out.write(payload.toByteArray(Charsets.UTF_8))
                                        out.flush()
                                        true
                                    } ?: false
                                } catch (_: Exception) {
                                    false
                                }
                            }
                            Toast.makeText(
                                context,
                                if (ok) context.getString(R.string.settings_exported) else context.getString(R.string.settings_export_failed),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                }
                val importLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument(),
                ) { uri ->
                    if (uri != null) {
                        scope.launch {
                            val decoded = withContext(Dispatchers.IO) {
                                try {
                                    val raw = context.contentResolver.openInputStream(uri)
                                        ?.bufferedReader(Charsets.UTF_8)
                                        ?.use { it.readText() }
                                    raw?.let { SettingsBackup.decode(it) }
                                } catch (_: Exception) {
                                    null
                                }
                            }
                            if (decoded == null) {
                                Toast.makeText(context, context.getString(R.string.settings_import_failed), Toast.LENGTH_SHORT).show()
                            } else {
                                settingsRepository.importSettings(decoded.launcher, decoded.clock)
                                Toast.makeText(context, context.getString(R.string.settings_imported), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }

                val actions = HomeActions(
                    onCalendarShowEventsChange = { enabled ->
                        scope.launch { settingsRepository.setCalendarShowEvents(enabled) }
                        if (enabled &&
                            checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED
                        ) {
                            try {
                                calendarLauncher.launch(Manifest.permission.READ_CALENDAR)
                            } catch (_: Exception) {
                                // The Calendar page keeps an Allow action for retry.
                            }
                        }
                    },
                    onCalendarShowDateChange = { enabled ->
                        scope.launch { settingsRepository.setCalendarShowDate(enabled) }
                    },
                    onRequestCalendarPermission = {
                        try {
                            calendarLauncher.launch(Manifest.permission.READ_CALENDAR)
                        } catch (_: Exception) {
                            Toast.makeText(context, context.getString(R.string.calendar_request_failed), Toast.LENGTH_SHORT).show()
                        }
                    },
                    onWeatherEnabledChange = { enabled ->
                        scope.launch { settingsRepository.setWeatherEnabled(enabled) }
                        if (enabled) {
                            if (hasLocationPermission()) {
                                weatherRepository.refresh(scope, force = true)
                            } else {
                                try {
                                    locationLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                        ),
                                    )
                                } catch (_: Exception) {
                                    // The Weather row keeps an Allow Location action for retry.
                                }
                            }
                        } else {
                            weatherRepository.clear()
                        }
                    },
                    onWeatherUnitChange = { unit ->
                        scope.launch { settingsRepository.setWeatherUnit(unit) }
                    },
                    onRequestLocationPermission = {
                        try {
                            locationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                ),
                            )
                        } catch (_: Exception) {
                            Toast.makeText(context, context.getString(R.string.location_request_failed), Toast.LENGTH_SHORT).show()
                        }
                    },
                    onMediaPlayerEnabledChange = { enabled ->
                        scope.launch { settingsRepository.setMediaPlayerEnabled(enabled) }
                        if (enabled) {
                            if (MediaHub.hasNotificationAccess(context)) {
                                MediaHub.attach(context)
                            } else {
                                openNotificationAccessSettings()
                            }
                        } else if (!sheetSettings.showNotificationDots) {
                            MediaHub.detach()
                            NotificationCenter.clear()
                        }
                    },
                    onRequestNotificationAccess = { openNotificationAccessSettings() },
                    onMediaTogglePlay = { MediaHub.togglePlayPause() },
                    onMediaPrevious = { MediaHub.previous() },
                    onMediaNext = { MediaHub.next() },
                    onBatteryPercentageChange = { enabled ->
                        scope.launch { settingsRepository.setBatteryPercentageEnabled(enabled) }
                    },
                    onAddWidget = { option -> addWidget(option) },
                    onMoveWidget = { id, delta -> moveWidget(id, delta) },
                    onRemoveWidget = { id -> removeWidget(id) },
                    onHomeOrderChange = { keys ->
                        scope.launch { settingsRepository.setFavorites(keys) }
                    },
                    onToggleFavorite = { entry, makeFavorite ->
                        scope.launch {
                            if (makeFavorite) {
                                settingsRepository.addFavorite(entry.key)
                            } else {
                                settingsRepository.removeFavorite(entry.key)
                            }
                        }
                    },
                    onCreateFolderWithApp = { appKey, name ->
                        scope.launch { settingsRepository.createFolderWithApp(appKey, name) }
                    },
                    onAddAppToFolder = { appKey, folderId ->
                        scope.launch { settingsRepository.addAppToFolder(appKey, folderId) }
                    },
                    onRemoveAppFromFolder = { appKey ->
                        scope.launch { settingsRepository.removeAppFromFolder(appKey) }
                    },
                    onRemoveFolder = { folderId ->
                        scope.launch { settingsRepository.removeFolder(folderId) }
                    },
                    onRenameFolder = { folderId, name ->
                        scope.launch { settingsRepository.renameFolder(folderId, name) }
                    },
                    onReorderFolderApps = { folderId, keys ->
                        scope.launch { settingsRepository.reorderFolderApps(folderId, keys) }
                    },
                    onRenameApp = { key, label ->
                        scope.launch { settingsRepository.setRename(key, label) }
                    },
                    onHideApp = { entry ->
                        scope.launch { settingsRepository.hideApp(entry.key) }
                    },
                    onUnhideApp = { key ->
                        scope.launch { settingsRepository.unhideApp(key) }
                    },
                    onClockStyleChange = { styleId ->
                        scope.launch { settingsRepository.setClockStyle(styleId) }
                    },
                    onClockHourFormatChange = { format ->
                        scope.launch { settingsRepository.setClockHourFormat(format) }
                    },
                    onClockSizeChange = { value ->
                        scope.launch { settingsRepository.setClockSizeScale(value) }
                    },
                    onClockAlignmentChange = { alignment ->
                        scope.launch { settingsRepository.setClockAlignment(alignment) }
                    },
                    onIconSizeChange = { value ->
                        scope.launch { settingsRepository.setIconSizeDp(value) }
                    },
                    onRowSpacingChange = { value ->
                        scope.launch { settingsRepository.setRowSpacingDp(value) }
                    },
                    onLabelSizeChange = { value ->
                        scope.launch { settingsRepository.setLabelSizeSp(value) }
                    },
                    onAccentColorChange = { argb ->
                        scope.launch { settingsRepository.setAccentColorArgb(argb) }
                    },
                    onFontChange = { font ->
                        scope.launch { settingsRepository.setFont(font) }
                    },
                    onIconPackChange = { packageName ->
                        scope.launch { settingsRepository.setIconPack(packageName) }
                    },
                    onWaveAmplitudeChange = { value ->
                        scope.launch { settingsRepository.setWaveAmplitudeDp(value) }
                    },
                    onWaveWidthChange = { value ->
                        scope.launch { settingsRepository.setWaveWidthDp(value) }
                    },
                    onHapticsChange = { enabled ->
                        scope.launch { settingsRepository.setHapticsEnabled(enabled) }
                    },
                    onLeftHandedChange = { enabled ->
                        scope.launch { settingsRepository.setLeftHanded(enabled) }
                    },
                    onTextContrastChange = { enabled ->
                        scope.launch { settingsRepository.setTextContrast(enabled) }
                    },
                    onExportSettings = {
                        try {
                            exportLauncher.launch("axyl-settings.json")
                        } catch (_: Exception) {
                            Toast.makeText(context, context.getString(R.string.no_file_picker), Toast.LENGTH_SHORT).show()
                        }
                    },
                    onImportSettings = {
                        try {
                            importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*"))
                        } catch (_: Exception) {
                            Toast.makeText(context, context.getString(R.string.no_file_picker), Toast.LENGTH_SHORT).show()
                        }
                    },
                    onShowNotificationDotsChange = { enabled ->
                        scope.launch { settingsRepository.setShowNotificationDots(enabled) }
                        if (enabled && !MediaHub.hasNotificationAccess(context)) {
                            openNotificationAccessSettings()
                        }
                    },
                    onIconShapeChange = { shape ->
                        scope.launch { settingsRepository.setIconShape(shape) }
                    },
                    onTintedIconsChange = { enabled ->
                        scope.launch { settingsRepository.setTintedIcons(enabled) }
                    },
                    onDoubleTapToLockChange = { enabled ->
                        if (enabled) {
                            if (isDeviceAdminActive()) {
                                scope.launch { settingsRepository.setDoubleTapToLock(true) }
                            } else {
                                requestDeviceAdmin()
                            }
                        } else {
                            scope.launch { settingsRepository.setDoubleTapToLock(false) }
                            disableDeviceAdmin()
                        }
                    },
                    onDoubleTapLock = { performDoubleTapLock() },
                    onLockHiddenAppsChange = { enabled ->
                        if (enabled) {
                            if (isDeviceSecure()) {
                                scope.launch { settingsRepository.setLockHiddenApps(true) }
                            } else {
                                Toast.makeText(context, context.getString(R.string.set_screen_lock_first), Toast.LENGTH_SHORT).show()
                                scope.launch { settingsRepository.setLockHiddenApps(false) }
                            }
                        } else {
                            scope.launch { settingsRepository.setLockHiddenApps(false) }
                        }
                    },
                    onRequestHiddenAppsAccess = { open ->
                        if (!sheetSettings.lockHiddenApps) {
                            open()
                        } else if (!isDeviceSecure()) {
                            Toast.makeText(context, context.getString(R.string.set_screen_lock_first), Toast.LENGTH_SHORT).show()
                        } else {
                            val keyguard = getSystemService(KeyguardManager::class.java)
                            val intent = keyguard?.createConfirmDeviceCredentialIntent(
                                getString(R.string.hidden_apps_confirm_title),
                                getString(R.string.hidden_apps_confirm_body),
                            )
                            if (intent == null) {
                                Toast.makeText(context, context.getString(R.string.set_screen_lock_first), Toast.LENGTH_SHORT).show()
                            } else {
                                pendingHiddenAppsOpen = open
                                try {
                                    hiddenAppsLauncher.launch(intent)
                                } catch (_: Exception) {
                                    pendingHiddenAppsOpen = null
                                    Toast.makeText(context, context.getString(R.string.unlock_request_failed), Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    onConfigureWidget = { id -> configureExistingWidget(id) },
                    onLaunchShortcut = { entry, shortcutId -> launchShortcut(entry, shortcutId) },
                    onOpenAlarms = { openAlarms() },
                    onOpenSetting = { action -> openSetting(action) },
                    onWebSearch = { query -> openWebSearch(query) },
                    onLaunch = ::launchApp,
                    onLaunchWithBounds = ::launchAppFromAnchor,
                    onAppInfo = ::openAppInfo,
                    onUninstall = ::uninstallApp,
                )

                // Seed once, only after both the disk read and the app list have arrived.
                LaunchedEffect(settings?.favoritesSeeded, rawIndex.all) {
                    val current = settings
                    if (current != null && !current.favoritesSeeded && rawIndex.all.isNotEmpty()) {
                        val keys = DefaultFavorites
                            .seedIndices(rawIndex.all.map { it.label })
                            .map { rawIndex.all[it].key }
                        settingsRepository.seedFavorites(keys)
                    }
                }

                LaunchedEffect(settings?.rolePrompted) {
                    val current = settings
                    if (current != null && !current.rolePrompted) {
                        promptForHomeRoleOnce()
                    }
                }

                HomeScreen(
                    homeItems = homeItems,
                    index = visibleIndex,
                    recentApps = recentApps,
                    allApps = visibleIndex.all,
                    hiddenAppList = hiddenApps,
                    iconVersion = iconVersion,
                    iconFor = appRepository::icon,
                    resetSignal = homeReset.value,
                    settings = sheetSettings,
                    iconPacks = iconPacks,
                    calendarEvents = calendarEvents,
                    weatherState = weatherState,
                    batteryPercent = battery,
                    mediaState = if (sheetSettings.mediaPlayerEnabled) activeMedia else null,
                    pinnedWidgets = pinnedWidgets,
                    widgetHost = widgetHost,
                    widgetProviders = widgetProviders,
                    calendarAccessGranted = calendarGranted,
                    weatherLocationGranted = locationGranted,
                    mediaAccessGranted = mediaAccessGranted,
                    notificationCounts = if (sheetSettings.showNotificationDots) notificationCounts else emptyMap(),
                    nextAlarmMillis = nextAlarm,
                    widgetRevision = widgetRev,
                    hardwareSearchRequest = hardwareSearchRequest.value,
                    onHardwareSearchConsumed = { hardwareSearchRequest.value = null },
                    onKeyEntryEligible = { homeKeyEntryEligible = it },
                    actions = actions,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (homeKeyEntryEligible && event.action == android.view.KeyEvent.ACTION_DOWN &&
            !event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed
        ) {
            val code = event.unicodeChar
            if (code != 0) {
                val ch = code.toChar()
                if (!ch.isISOControl()) {
                    hardwareSearchCounter += 1
                    hardwareSearchRequest.value = hardwareSearchCounter to ch.toString()
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun hasLocationPermission(): Boolean =
        checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun openNotificationAccessSettings() {
        val component = MediaHub.listenerComponent(this)
        val detail = Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).apply {
            putExtra(AndroidSettings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component)
        }
        try {
            startActivity(detail)
        } catch (_: Exception) {
            try {
                startActivity(Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, getString(R.string.notification_settings_failed), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun addWidget(option: WidgetProviderOption) {
        val id = widgetHost.allocateId()
        if (id <= 0) {
            Toast.makeText(this, getString(R.string.widget_slot_failed), Toast.LENGTH_SHORT).show()
            return
        }
        pendingWidgetId = id
        pendingWidgetComponent = option.component
        if (widgetHost.bind(id, option.component)) {
            continueWidgetAfterBind(id)
            return
        }
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, option.component)
        }
        try {
            widgetBindLauncher.launch(intent)
        } catch (_: Exception) {
            cleanupPendingWidget()
            Toast.makeText(this, getString(R.string.widget_binding_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun continueWidgetAfterBind(id: Int) {
        val configure = widgetHost.configureIntent(id)
        if (configure != null) {
            try {
                widgetConfigureLauncher.launch(configure)
                return
            } catch (_: Exception) {
                // Fall through and pin the widget without its optional configuration screen.
            }
        }
        finalizePendingWidget(id)
    }

    private fun finalizePendingWidget(id: Int) {
        pendingWidgetId = null
        pendingWidgetComponent = null
        widgetRevision.value += 1
        lifecycleScope.launch { settingsRepository.addPinnedWidget(id) }
    }

    private fun cleanupPendingWidget() {
        pendingWidgetId?.let { widgetHost.deleteId(it) }
        pendingWidgetId = null
        pendingWidgetComponent = null
        widgetRevision.value += 1
    }

    private fun removeWidget(id: Int) {
        widgetHost.deleteId(id)
        widgetRevision.value += 1
        lifecycleScope.launch { settingsRepository.removePinnedWidget(id) }
    }

    private fun moveWidget(id: Int, delta: Int) {
        widgetRevision.value += 1
        lifecycleScope.launch { settingsRepository.movePinnedWidget(id, delta) }
    }

    private fun configureTransparentWindow() {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    }

    private fun refreshClock() {
        if (::clockSource.isInitialized) clockSource.refresh()
        nextAlarmMillis.value = readNextAlarm()
    }

    private fun readNextAlarm(): Long? {
        return try {
            val alarmManager = getSystemService(AlarmManager::class.java)
            alarmManager?.nextAlarmClock?.triggerTime
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveUserFor(entry: AppEntry): UserHandle? {
        val launcherApps = getSystemService(LauncherApps::class.java) ?: return null
        return ProfileHandles.resolve(this, launcherApps, entry.userSerial)
    }

    private fun launchApp(entry: AppEntry) {
        try {
            val launcherApps = getSystemService(LauncherApps::class.java)
            val user = resolveUserFor(entry)
            if (launcherApps == null || user == null) {
                Toast.makeText(this, getString(R.string.open_failed, entry.label), Toast.LENGTH_SHORT).show()
                return
            }
            launcherApps.startMainActivity(
                ComponentName(entry.packageName, entry.className),
                user,
                null,
                null,
            )
        } catch (_: Exception) {
            appRepository.refresh()
            Toast.makeText(this, getString(R.string.open_failed, entry.label), Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Row tap launch with an ActivityOptions clip-reveal (or scale-up) from the row bounds.
     * Falls back to plain options and then to the legacy launch for secondary/cross-profile
     * or OEM-restricted targets so a transition choice can never block opening the app.
     */
    private fun launchAppFromAnchor(entry: AppEntry, anchor: PressAnchor?) {
        val launcherApps = getSystemService(LauncherApps::class.java)
        val user = resolveUserFor(entry)
        if (launcherApps == null || user == null) {
            launchApp(entry)
            return
        }
        val component = ComponentName(entry.packageName, entry.className)
        val sourceBounds = anchor?.let { PressLaunch.toAndroidRect(it.rowBounds) }
        val options = anchor?.let {
            PressLaunch.activityOptions(this, PressLaunch.toAndroidRect(it.rowBounds))?.toBundle()
        }
        try {
            launcherApps.startMainActivity(component, user, sourceBounds, options)
        } catch (_: Exception) {
            try {
                launcherApps.startMainActivity(component, user, sourceBounds, null)
            } catch (_: Exception) {
                try {
                    launcherApps.startMainActivity(component, user, null, null)
                } catch (_: Exception) {
                    appRepository.refresh()
                    Toast.makeText(this, getString(R.string.open_failed, entry.label), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun launchShortcut(entry: AppEntry, shortcutId: String) {
        try {
            val launcherApps = getSystemService(LauncherApps::class.java)
            val user = resolveUserFor(entry)
            if (launcherApps == null || user == null) {
                Toast.makeText(this, getString(R.string.open_shortcut_failed), Toast.LENGTH_SHORT).show()
                return
            }
            launcherApps.startShortcut(entry.packageName, shortcutId, null, null, user)
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.open_shortcut_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun openAlarms() {
        try {
            startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.open_clock_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun openSetting(action: String) {
        try {
            startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.open_setting_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun openWebSearch(query: String) {
        try {
            val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(SearchManager.QUERY, query)
            }
            startActivity(intent)
        } catch (_: Exception) {
            try {
                val uri = Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
                startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                Toast.makeText(this, getString(R.string.open_browser_failed), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun deviceAdminComponent(): ComponentName =
        ComponentName(this, AxylDeviceAdminReceiver::class.java)

    private fun isDeviceAdminActive(): Boolean {
        return try {
            val dpm = getSystemService(DevicePolicyManager::class.java) ?: return false
            dpm.isAdminActive(deviceAdminComponent())
        } catch (_: Exception) {
            false
        }
    }

    private fun requestDeviceAdmin() {
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, deviceAdminComponent())
            putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, getString(R.string.device_admin_explanation))
        }
        try {
            deviceAdminLauncher.launch(intent)
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.device_admin_settings_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun disableDeviceAdmin() {
        try {
            val dpm = getSystemService(DevicePolicyManager::class.java) ?: return
            if (dpm.isAdminActive(deviceAdminComponent())) {
                dpm.removeActiveAdmin(deviceAdminComponent())
            }
        } catch (_: Exception) {
            // Already inactive or policy blocks removal; the toggle still turns off.
        }
    }

    private fun performDoubleTapLock() {
        if (!isDeviceAdminActive()) {
            Toast.makeText(this, getString(R.string.enable_device_admin_to_lock), Toast.LENGTH_SHORT).show()
            requestDeviceAdmin()
            return
        }
        try {
            getSystemService(DevicePolicyManager::class.java)?.lockNow()
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.lock_screen_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun isDeviceSecure(): Boolean {
        return try {
            getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
        } catch (_: Exception) {
            false
        }
    }

    private fun configureExistingWidget(id: Int) {
        val intent = widgetHost.configureIntent(id)
        if (intent == null) {
            Toast.makeText(this, getString(R.string.widget_no_config), Toast.LENGTH_SHORT).show()
            return
        }
        pendingReconfigureId = id
        try {
            widgetReconfigureLauncher.launch(intent)
        } catch (_: Exception) {
            pendingReconfigureId = null
            Toast.makeText(this, getString(R.string.widget_config_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun openAppInfo(entry: AppEntry) {
        // LauncherApps is the launcher-safe path for every profile (including the owner);
        // fall back to the Settings intent for OEM builds that restrict it.
        val launcherApps = getSystemService(LauncherApps::class.java)
        val user = resolveUserFor(entry) ?: if (!entry.isSecondaryProfile) Process.myUserHandle() else null
        if (launcherApps != null && user != null) {
            try {
                launcherApps.startAppDetailsActivity(
                    ComponentName(entry.packageName, entry.className),
                    user,
                    null,
                    null,
                )
                return
            } catch (_: Exception) {
                // Fall through to the system Settings intent.
            }
        }
        try {
            val intent = Intent(
                AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", entry.packageName, null),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.app_info_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun uninstallApp(entry: AppEntry) {
        try {
            val intent = Intent(
                Intent.ACTION_DELETE,
                Uri.fromParts("package", entry.packageName, null),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.uninstaller_failed), Toast.LENGTH_SHORT).show()
        }
    }

    /** Persists "asked" before opening the system dialog, so a decline never triggers a re-ask. */
    private suspend fun promptForHomeRoleOnce() {
        if (roleRequested) return
        roleRequested = true
        settingsRepository.markRolePrompted()

        val roleManager = getSystemService(RoleManager::class.java) ?: return
        if (!roleManager.isRoleAvailable(RoleManager.ROLE_HOME) || roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
            return
        }
        val request = roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME).apply {
            // Android 17's PermissionController reads the caller package from the request.
            putExtra(Intent.EXTRA_PACKAGE_NAME, packageName)
        }
        try {
            roleLauncher.launch(request)
        } catch (_: RuntimeException) {
            // Leaving Axyl as a normal app is a valid outcome; the user can still pick it in Settings.
        }
    }

    override fun onStart() {
        super.onStart()
        clockSource.start()
        widgetHost.start()
        if (!batteryRegistered) {
            registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), Context.RECEIVER_NOT_EXPORTED)
            batteryRegistered = true
        }
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
            }
            registerReceiver(timeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
        }
        if (!packageReceiverRegistered) {
            val packageFilter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            }
            registerReceiver(packageReceiver, packageFilter, Context.RECEIVER_NOT_EXPORTED)
            packageReceiverRegistered = true
        }
    }

    override fun onResume() {
        super.onResume()
        refreshClock()
        resumeTick.value += 1
    }

    override fun onStop() {
        clockSource.stop()
        widgetHost.stop()
        if (batteryRegistered) {
            unregisterReceiver(batteryReceiver)
            batteryRegistered = false
        }
        if (receiverRegistered) {
            unregisterReceiver(timeReceiver)
            receiverRegistered = false
        }
        if (packageReceiverRegistered) {
            unregisterReceiver(packageReceiver)
            packageReceiverRegistered = false
        }
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        refreshClock()
        // The Home button while Axyl is already the default launcher delivers a MAIN intent (or
        // resumes us); returning to favourites keeps the launcher predictable.
        if (intent.action == Intent.ACTION_MAIN) {
            homeReset.value += 1
        }
    }

    override fun onDestroy() {
        appRepository.close()
        super.onDestroy()
    }
}
