package dev.axyl.launcher.ui

import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.data.ClockAlignment
import dev.axyl.launcher.data.ClockHourFormat
import dev.axyl.launcher.data.IconShape
import dev.axyl.launcher.data.LauncherFont
import dev.axyl.launcher.data.TemperatureUnit
import dev.axyl.launcher.ui.press.PressAnchor
import dev.axyl.launcher.widgets.WidgetProviderOption

/** All state-changing callbacks the launcher UI can invoke. Owned by MainActivity. */
data class HomeActions(
    val onCalendarShowEventsChange: (Boolean) -> Unit,
    val onCalendarShowDateChange: (Boolean) -> Unit,
    val onRequestCalendarPermission: () -> Unit,
    val onWeatherEnabledChange: (Boolean) -> Unit,
    val onWeatherUnitChange: (TemperatureUnit) -> Unit,
    val onRequestLocationPermission: () -> Unit,
    val onMediaPlayerEnabledChange: (Boolean) -> Unit,
    val onRequestNotificationAccess: () -> Unit,
    val onMediaTogglePlay: () -> Unit,
    val onMediaPrevious: () -> Unit,
    val onMediaNext: () -> Unit,
    val onBatteryPercentageChange: (Boolean) -> Unit,
    // Tier A/B: notification dots, icon appearance, privacy gestures, search and Today.
    val onShowNotificationDotsChange: (Boolean) -> Unit,
    val onIconShapeChange: (IconShape) -> Unit,
    val onTintedIconsChange: (Boolean) -> Unit,
    val onDoubleTapToLockChange: (Boolean) -> Unit,
    val onDoubleTapLock: () -> Unit,
    val onLockHiddenAppsChange: (Boolean) -> Unit,
    val onRequestHiddenAppsAccess: (() -> Unit) -> Unit,
    val onConfigureWidget: (Int) -> Unit,
    val onLaunchShortcut: (AppEntry, String) -> Unit,
    val onOpenAlarms: () -> Unit,
    val onOpenSetting: (String) -> Unit,
    val onWebSearch: (String) -> Unit,
    // Step 5 custom widgets.
    val onAddWidget: (WidgetProviderOption) -> Unit,
    val onMoveWidget: (Int, Int) -> Unit,
    val onRemoveWidget: (Int) -> Unit,
    // Home order, folders and app menu.
    val onHomeOrderChange: (List<String>) -> Unit,
    val onToggleFavorite: (AppEntry, Boolean) -> Unit,
    val onCreateFolderWithApp: (String, String) -> Unit,
    val onAddAppToFolder: (String, String) -> Unit,
    val onRemoveAppFromFolder: (String) -> Unit,
    val onRemoveFolder: (String) -> Unit,
    val onRenameFolder: (String, String) -> Unit,
    val onReorderFolderApps: (String, List<String>) -> Unit,
    val onRenameApp: (String, String?) -> Unit,
    val onHideApp: (AppEntry) -> Unit,
    val onUnhideApp: (String) -> Unit,
    // Clock.
    val onClockStyleChange: (String) -> Unit,
    val onClockHourFormatChange: (ClockHourFormat) -> Unit,
    val onClockSizeChange: (Float) -> Unit,
    val onClockAlignmentChange: (ClockAlignment) -> Unit,
    // Home Screen Settings.
    val onIconSizeChange: (Float) -> Unit,
    val onRowSpacingChange: (Float) -> Unit,
    val onLabelSizeChange: (Float) -> Unit,
    val onAccentColorChange: (Int) -> Unit,
    val onFontChange: (LauncherFont) -> Unit,
    val onIconPackChange: (String) -> Unit,
    val onWaveAmplitudeChange: (Float) -> Unit,
    val onWaveWidthChange: (Float) -> Unit,
    val onHapticsChange: (Boolean) -> Unit,
    val onLeftHandedChange: (Boolean) -> Unit,
    val onTextContrastChange: (Boolean) -> Unit,
    val onExportSettings: () -> Unit,
    val onImportSettings: () -> Unit,
    // Apps.
    val onLaunch: (AppEntry) -> Unit,
    /** When set, row taps launch from the pressed row's window bounds (ActivityOptions). */
    val onLaunchWithBounds: ((AppEntry, PressAnchor?) -> Unit)? = null,
    val onAppInfo: (AppEntry) -> Unit,
    val onUninstall: (AppEntry) -> Unit,
)
