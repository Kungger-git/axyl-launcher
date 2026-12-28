package dev.axyl.launcher.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.R
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.apps.AppIndex
import dev.axyl.launcher.apps.IconPackInfo
import dev.axyl.launcher.calendar.CalendarEvent
import dev.axyl.launcher.data.IconShape
import dev.axyl.launcher.data.LauncherSettings
import dev.axyl.launcher.media.MediaUiState
import dev.axyl.launcher.ui.clock.clockContentColumnWidthDp
import dev.axyl.launcher.ui.clock.clockSlot
import dev.axyl.launcher.ui.press.LocalReducedMotion
import dev.axyl.launcher.ui.press.PressAction
import dev.axyl.launcher.ui.press.PressActionIds
import dev.axyl.launcher.ui.press.PressActionSheetHost
import dev.axyl.launcher.ui.press.PressAnchor
import dev.axyl.launcher.ui.press.PressDepthEffects
import dev.axyl.launcher.ui.press.PressGlyph
import dev.axyl.launcher.ui.press.PressSheetController
import dev.axyl.launcher.ui.press.PressSheetSession
import dev.axyl.launcher.ui.press.pressDepth
import dev.axyl.launcher.ui.press.rememberReducedMotion
import dev.axyl.launcher.weather.WeatherUiState
import dev.axyl.launcher.widgets.PinnedWidgetInfo
import dev.axyl.launcher.widgets.WidgetHostManager
import dev.axyl.launcher.widgets.WidgetProviderOption
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class JobSlot {
    var job: Job? = null
}

private data class FolderPickerRequest(
    val target: AppEntry,
    val sourceFolderId: String?,
)

private data class NewFolderRequest(
    val target: AppEntry,
    val sourceFolderId: String?,
)

private object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

/**
 * Transparent Home canvas over the system wallpaper. All positions come from Tuning and scale
 * proportionally with the viewport. Nothing opaque is drawn here.
 *
 * Step 2: the rail sits along the trailing edge (leading in left-handed mode). Dragging it bends
 * the glyphs along a Gaussian bell centred on the finger, shows the accent scrubber bubble,
 * swaps the clock/favourites for the selected letter's list (or the launcher section) at once
 * and directionally settles the new content in. Back, the Home button, or dragging back to the
 * star returns to favourites with the same settle.
 *
 * Step 4: live customization settings drive font, icon/row/label sizing, accent, wave shape,
 * haptics, mirroring and hidden/renamed apps. Long-press opens the app menu; the sheet hosts
 * Clock Style, Edit Home and Home Screen Settings.
 */
@Composable
fun HomeScreen(
    homeItems: List<HomeItemUi>,
    index: AppIndex,
    recentApps: List<AppEntry>,
    allApps: List<AppEntry>,
    hiddenAppList: List<AppEntry>,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    resetSignal: Int,
    settings: LauncherSettings,
    iconPacks: List<IconPackInfo>,
    calendarEvents: List<CalendarEvent>,
    weatherState: WeatherUiState,
    batteryPercent: Int?,
    mediaState: MediaUiState?,
    pinnedWidgets: List<PinnedWidgetInfo>,
    widgetHost: WidgetHostManager,
    widgetProviders: List<WidgetProviderOption>,
    calendarAccessGranted: Boolean,
    weatherLocationGranted: Boolean,
    mediaAccessGranted: Boolean,
    notificationCounts: Map<String, Int> = emptyMap(),
    nextAlarmMillis: Long? = null,
    widgetRevision: Int = 0,
    hardwareSearchRequest: Pair<Int, String>? = null,
    onHardwareSearchConsumed: () -> Unit = {},
    onKeyEntryEligible: (Boolean) -> Unit = {},
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    val layoutDirection = LocalLayoutDirection.current
    val rtl = layoutDirection == LayoutDirection.Rtl
    // Axyl's Home geometry is authored in physical left/right coordinates; system RTL and the
    // left-handed setting both mirror the whole layout through HomeMetrics.mirrored.
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Ltr,
        LocalAxylRtl provides rtl,
    ) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        // Home and overlay panels inset against system bars and the display cutout only;
        // IME insets are handled per-overlay with imePadding() so the keyboard never
        // reflows the two-pane Home geometry or shrinks centered panels twice.
        val safeDrawing = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .asPaddingValues()
        val insets = EdgeInsetsDp(
            left = safeDrawing.calculateLeftPadding(layoutDirection).value,
            top = safeDrawing.calculateTopPadding().value,
            right = safeDrawing.calculateRightPadding(layoutDirection).value,
            bottom = safeDrawing.calculateBottomPadding().value,
        )
        val landscape = Tuning.isLandscape(maxWidth.value, maxHeight.value)
        val mirrored = HomeMirroring.mirrored(settings.leftHanded, rtl)
        val metrics = remember(
            maxWidth,
            maxHeight,
            settings.font,
            settings.iconSizeDp,
            settings.rowSpacingDp,
            settings.labelSizeSp,
            settings.leftHanded,
            rtl,
            landscape,
            insets,
        ) {
            HomeMetrics(
                scale = Tuning.layoutScale(maxWidth.value, maxHeight.value),
                widthDp = maxWidth.value,
                fontFamily = settings.font.toFontFamily(),
                iconSizeDp = settings.iconSizeDp,
                rowSpacingDp = settings.rowSpacingDp,
                labelSizeSp = settings.labelSizeSp,
                mirrored = mirrored,
                heightDp = maxHeight.value,
                landscape = landscape,
                insets = insets,
            )
        }
        val landscapeGeometry = if (metrics.landscape) metrics.landscapeGeometry else null
        val accent = Color(settings.accentColorArgb)
        val glanceVisible = settings.weatherEnabled ||
            (settings.batteryPercentageEnabled && batteryPercent != null) ||
            (settings.calendarShowEvents && calendarEvents.isNotEmpty())
        val clockViewport = remember(metrics) { clockSlot(metrics).viewport }
        val portraitClockColumnCap = if (!metrics.landscape && glanceVisible) {
            Tuning.ClockColumnCapWithGlanceDp
        } else {
            null
        }
        val portraitClockColumnWidth = remember(clockViewport, portraitClockColumnCap) {
            clockContentColumnWidthDp(clockViewport, portraitClockColumnCap)
        }
        val portraitGlanceColumnWidth = remember(clockViewport, portraitClockColumnWidth) {
            if (metrics.landscape) {
                Tuning.GlanceColumnWidthDp
            } else {
                HomeCompanionLayout.glanceColumnWidthDp(
                    windowWidthDp = clockViewport.windowWidthDp,
                    clockColumnWidthDp = portraitClockColumnWidth,
                )
            }
        }
        val unit = density.density * metrics.scale // pixels per design dp
        val screenHeightPx = constraints.maxHeight.toFloat()
        val screenWidthPx = constraints.maxWidth.toFloat()
        val stripWidthDp = if (metrics.landscape) {
            Tuning.RailTouchWidthDp
        } else {
            metrics.touchSizeDp(Tuning.RailTouchWidthDp)
        }
        val stripWidthPx = stripWidthDp * unit
        val railLocalX = if (metrics.mirrored) {
            Tuning.RailCenterFromEndDp * unit
        } else {
            stripWidthPx - Tuning.RailCenterFromEndDp * unit
        }
        val view = LocalView.current
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val currentHaptics = LocalHapticFeedback.current
        val effectiveHaptics = remember(currentHaptics, settings.hapticsEnabled) {
            if (settings.hapticsEnabled) currentHaptics else NoHaptics
        }

        val entries = remember(index) { RailEntry.build(index) }
        val sections = remember(entries, index, metrics.effectiveRowSpacingDp) {
            RailSections.build(entries, index, metrics.effectiveRowSpacingDp)
        }
        val sectionsByRailIndex = remember(sections) { sections.associateBy { it.railIndex } }
        val ysDp = remember(entries, metrics.landscape, landscapeGeometry?.railTopDp, landscapeGeometry?.railBottomDp) {
            if (metrics.landscape && landscapeGeometry != null) {
                LandscapeLayout.railYs(entries.size, landscapeGeometry)
            } else {
                RailMath.railYs(entries.size)
            }
        }
        val ysPx = remember(ysDp, unit) { FloatArray(ysDp.size) { ysDp[it] * unit } }
        val railTouchBoundsDp = remember(ysDp) { RailMath.touchBounds(ysDp) }

        // Navigation/content state: 0 is Home, > 0 is a section (letter, # or launcher).
        val selectedIndex = remember { mutableIntStateOf(0) }
        val selectedEntry = remember { mutableStateOf<RailEntry?>(RailEntry.Star) }
        val homeShown = remember { mutableStateOf(true) }
        val isScrubbing = remember { mutableStateOf(false) }
        val settleDirection = remember { mutableIntStateOf(1) }
        val pressJob = remember { JobSlot() }

        // Horizontal pager: Home and the widget page beside it stay composed together so hosted
        // AppWidgetHostViews are not recreated while swiping. State survives live rotation.
        val pagerState = remember { HomePagerState() }
        val widgetPageScroll = rememberScrollState()
        val pagerExclusions = remember { WidgetPageExclusions() }
        val pagerOrigin = remember { WindowOriginHolder() }
        val hasWidgets = pinnedWidgets.isNotEmpty()
        val pagerAtHome by remember(pagerState) {
            derivedStateOf {
                pagerState.page == HomePagerMath.HOME && !pagerState.dragging &&
                    pagerState.progress <= 0.001f
            }
        }

        // Settings sheet and app context menu state.
        val pressController = remember { PressSheetController() }
        val reducedMotion = rememberReducedMotion()
        var sheetOpen by remember { mutableStateOf(false) }
        var sheetStartPage by remember { mutableStateOf(SheetPage.Main) }
        var folderEditorId by remember { mutableStateOf<String?>(null) }
        var menuApp by remember { mutableStateOf<AppEntry?>(null) }
        var menuStartRenaming by remember { mutableStateOf(false) }
        var searchOpen by remember { mutableStateOf(false) }
        var searchSession by remember { mutableIntStateOf(0) }
        var searchQuery by remember { mutableStateOf("") }
        var todayOpen by remember { mutableStateOf(false) }
        var clockPickerOpen by remember { mutableStateOf(false) }
        var openFolderId by remember { mutableStateOf<String?>(null) }
        var folderPicker by remember { mutableStateOf<FolderPickerRequest?>(null) }
        var newFolder by remember { mutableStateOf<NewFolderRequest?>(null) }
        var renameFolderId by remember { mutableStateOf<String?>(null) }
        var removeFolderId by remember { mutableStateOf<String?>(null) }
        val iconsMasked = settings.iconShape != IconShape.System
        val folders = remember(homeItems) { homeItems.filterIsInstance<HomeItemUi.Folder>() }
        val openFolder = remember(folders, openFolderId) {
            openFolderId?.let { id -> folders.firstOrNull { it.id == id } }
        }
        val renameFolderTarget = remember(folders, renameFolderId) {
            renameFolderId?.let { id -> folders.firstOrNull { it.id == id } }
        }
        val removeFolderTarget = remember(folders, removeFolderId) {
            removeFolderId?.let { id -> folders.firstOrNull { it.id == id } }
        }

        LaunchedEffect(folders, openFolderId) {
            if (openFolderId != null && openFolder == null) openFolderId = null
        }
        LaunchedEffect(folders, renameFolderId) {
            if (renameFolderId != null && renameFolderTarget == null) renameFolderId = null
        }
        LaunchedEffect(folders, removeFolderId) {
            if (removeFolderId != null && removeFolderTarget == null) removeFolderId = null
        }

        fun launchFromRow(entry: AppEntry, anchor: PressAnchor) {
            val withBounds = actions.onLaunchWithBounds
            if (withBounds != null) withBounds(entry, anchor) else actions.onLaunch(entry)
        }

        fun openRenameMenu(app: AppEntry) {
            menuStartRenaming = true
            menuApp = app
        }

        fun openFolderEditor(folder: HomeItemUi.Folder) {
            openFolderId = null
            folderEditorId = folder.id
            sheetStartPage = SheetPage.FolderEditor
            sheetOpen = true
        }

        fun chooseFolderFor(app: AppEntry, sourceFolderId: String?) {
            val candidates = folders.filter { it.id != sourceFolderId }
            if (candidates.isEmpty()) {
                newFolder = NewFolderRequest(app, sourceFolderId)
            } else {
                folderPicker = FolderPickerRequest(app, sourceFolderId)
            }
        }

        fun openPressSheetFor(app: AppEntry, anchor: PressAnchor) {
            val sourceFolder = folders.firstOrNull { folder ->
                folder.apps.any { it.key == app.key }
            }
            val folderActions = if (sourceFolder == null) {
                listOf(
                    PressAction(PressActionIds.EditFavorites, context.getString(R.string.edit_home), PressGlyph.Star),
                    PressAction(PressActionIds.AddToFolder, context.getString(R.string.add_to_folder), PressGlyph.Folder),
                    PressAction(PressActionIds.Uninstall, context.getString(R.string.uninstall), PressGlyph.Trash),
                    PressAction(PressActionIds.More, context.getString(R.string.more), PressGlyph.More, expandable = true),
                )
            } else {
                listOf(
                    PressAction(PressActionIds.MoveToFolder, context.getString(R.string.move_to_folder), PressGlyph.Folder),
                    PressAction(PressActionIds.MoveOutOfFolder, context.getString(R.string.move_out_of_folder), PressGlyph.Folder),
                    PressAction(PressActionIds.Uninstall, context.getString(R.string.uninstall), PressGlyph.Trash),
                    PressAction(PressActionIds.More, context.getString(R.string.more), PressGlyph.More, expandable = true),
                )
            }
            val moreActions = buildList {
                add(PressAction(PressActionIds.Rename, context.getString(R.string.rename), PressGlyph.Pencil))
                add(PressAction(PressActionIds.AppInfo, context.getString(R.string.app_info_title), PressGlyph.Info))
                add(PressAction(PressActionIds.Hide, context.getString(R.string.hide), PressGlyph.EyeOff))
                if (sourceFolder != null) {
                    add(PressAction(PressActionIds.EditFavorites, context.getString(R.string.edit_home), PressGlyph.Star))
                }
            }
            pressController.openSheet(
                PressSheetSession(
                    title = app.label,
                    icon = iconFor(app.key),
                    initial = PressSheetSession.initialOf(app.label),
                    primaryActions = folderActions,
                    moreActions = moreActions,
                    secondaryActions = listOf(
                        PressAction(PressActionIds.HomeSettings, context.getString(R.string.home_screen_settings), PressGlyph.Gear),
                    ),
                    onAction = { id ->
                        when (id) {
                            PressActionIds.EditFavorites -> {
                                openFolderId = null
                                sheetStartPage = SheetPage.EditFavorites
                                sheetOpen = true
                            }
                            PressActionIds.HomeSettings -> {
                                openFolderId = null
                                sheetStartPage = SheetPage.HomeSettings
                                sheetOpen = true
                            }
                            PressActionIds.AddToFolder,
                            PressActionIds.MoveToFolder -> chooseFolderFor(app, sourceFolder?.id)
                            PressActionIds.MoveOutOfFolder -> actions.onRemoveAppFromFolder(app.key)
                            PressActionIds.Uninstall -> actions.onUninstall(app)
                            PressActionIds.Rename -> openRenameMenu(app)
                            PressActionIds.AppInfo -> actions.onAppInfo(app)
                            PressActionIds.Hide -> actions.onHideApp(app)
                        }
                    },
                    onRename = { openRenameMenu(app) },
                    onInfo = { actions.onAppInfo(app) },
                ),
            )
        }

        fun openPressSheetForFolder(folder: HomeItemUi.Folder) {
            pressController.openSheet(
                PressSheetSession(
                    title = folder.name,
                    icon = null,
                    initial = PressSheetSession.initialOf(folder.name),
                    primaryActions = listOf(
                        PressAction(PressActionIds.EditFolder, context.getString(R.string.edit_folder), PressGlyph.Folder),
                        PressAction(PressActionIds.Rename, context.getString(R.string.rename), PressGlyph.Pencil),
                        PressAction(PressActionIds.RemoveFolder, context.getString(R.string.remove_folder), PressGlyph.Trash),
                    ),
                    onAction = { id ->
                        when (id) {
                            PressActionIds.EditFolder -> openFolderEditor(folder)
                            PressActionIds.Rename -> renameFolderId = folder.id
                            PressActionIds.RemoveFolder -> removeFolderId = folder.id
                        }
                    },
                    onRename = { renameFolderId = folder.id },
                    showInfo = false,
                ),
            )
        }

        fun openSearch(initial: String) {
            if (pressController.open || pressController.session != null) pressController.dismiss()
            sheetOpen = false
            menuApp = null
            todayOpen = false
            openFolderId = null
            folderPicker = null
            newFolder = null
            renameFolderId = null
            removeFolderId = null
            searchQuery = initial
            searchSession += 1
            searchOpen = true
        }

        fun openToday() {
            if (searchOpen) return
            if (pressController.open) pressController.dismiss()
            sheetOpen = false
            menuApp = null
            openFolderId = null
            folderPicker = null
            newFolder = null
            renameFolderId = null
            removeFolderId = null
            todayOpen = true
        }

        fun closeOverlays() {
            searchOpen = false
            todayOpen = false
        }

        // Draw-phase state: written by pointer/animation code, read only by RailCanvas.
        val fingerY = remember { mutableFloatStateOf(0f) } // screen px, bubble centre
        val targetAmpDp = remember { mutableFloatStateOf(0f) }
        val grow = remember { Animatable(1f) }
        val retract = remember { Animatable(0f) }
        val bubbleVisible = remember { mutableStateOf(false) }
        val bubbleAlpha = remember { Animatable(0f) }
        val bubbleScale = remember { Animatable(Tuning.ScrubberInStartScale) }
        val railLit = remember { mutableStateOf(false) }

        fun amplitudeFor(fingerDxFromRailDp: Float): Float {
            val maxAmp = settings.waveAmplitudeDp
            val minAmp = Tuning.WaveAmplitudeMinDp.coerceAtMost(maxAmp)
            val signedDx = if (metrics.mirrored) -fingerDxFromRailDp else fingerDxFromRailDp
            return RailMath.amplitudeForFinger(signedDx, minDp = minAmp, maxDp = maxAmp)
        }

        fun tick() {
            if (settings.hapticsEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }

        /**
         * Selects a rail section without delaying the gesture. A changed section removes the old
         * content immediately; its replacement starts a fresh settle in the rail travel direction.
         */
        fun selectRail(index: Int, haptic: Boolean = true) {
            if (entries.isEmpty()) return
            val bounded = index.coerceIn(0, entries.lastIndex)
            val old = selectedIndex.intValue
            val targetHome = bounded == 0
            // Any rail selection returns the pager to Home; the widget page belongs to Home only.
            pagerState.snapHome()
            if (bounded == old && homeShown.value == targetHome) return
            if (haptic && bounded != old) tick()
            if (bounded != old) {
                settleDirection.intValue = RailMath.settleDirection(old, bounded)
            }
            homeShown.value = targetHome
            selectedIndex.intValue = bounded
            selectedEntry.value = entries.getOrNull(bounded)
        }

        /** Stops the bubble at once, holds the wave for 100 ms, then flattens it over 120 ms. */
        fun endScrubVisuals() {
            isScrubbing.value = false
            railLit.value = false
            bubbleVisible.value = false
            pressJob.job?.cancel()
            pressJob.job = scope.launch {
                bubbleAlpha.snapTo(0f)
                bubbleScale.snapTo(Tuning.ScrubberInStartScale)
                delay(Tuning.DurationWaveHoldMs.toLong())
                retract.snapTo(0f)
                retract.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = Tuning.DurationWaveFlattenMs,
                        easing = Tuning.WaveFlattenEasing,
                    ),
                )
            }
        }

        // Home button while Axyl is already the default launcher.
        LaunchedEffect(resetSignal) {
            if (resetSignal > 0) {
                pressController.dismiss()
                if (sheetOpen) sheetOpen = false
                pagerState.snapHome()
                menuApp = null
                searchOpen = false
                todayOpen = false
                openFolderId = null
                folderPicker = null
                newFolder = null
                renameFolderId = null
                removeFolderId = null
                folderEditorId = null
                if (!homeShown.value || selectedIndex.intValue != 0) {
                    selectRail(0, haptic = false)
                }
            }
        }

        // If a package change (or hide/rename) removes the section currently on screen (or
        // shifts its rail index), fall back to Home instead of showing a different section.
        LaunchedEffect(entries) {
            val current = selectedIndex.intValue
            val shown = entries.getOrNull(current)
            if (!homeShown.value && (current <= 0 || shown == null || shown != selectedEntry.value)) {
                selectRail(0, haptic = false)
            } else if (homeShown.value && current > entries.lastIndex) {
                selectedIndex.intValue = 0
                selectedEntry.value = RailEntry.Star
            }
        }

        LaunchedEffect(hasWidgets) {
            if (!hasWidgets) pagerState.snapHome()
        }

        val overlaysClosed = !sheetOpen && menuApp == null && !searchOpen && !todayOpen &&
            !pressController.open && openFolderId == null && folderPicker == null &&
            newFolder == null && renameFolderId == null && removeFolderId == null

        BackHandler(
            enabled = !homeShown.value && overlaysClosed,
        ) {
            selectRail(0, haptic = false)
        }

        // On the widget page, Back returns to Home before the Home button or rail does.
        BackHandler(
            enabled = homeShown.value && selectedIndex.intValue == 0 && !pagerAtHome &&
                overlaysClosed,
        ) {
            settleHomePager(
                state = pagerState,
                targetPage = HomePagerMath.HOME,
                reducedMotion = reducedMotion,
                scope = scope,
            )
        }

        // Sheet close request; an open detail page is popped by WidgetSheet's own handler first.
        BackHandler(
            enabled = sheetOpen && menuApp == null && !searchOpen && !todayOpen &&
                !pressController.open,
        ) {
            sheetOpen = false
        }

        val openSheetFromLauncher = {
            sheetStartPage = SheetPage.HomeSettings
            todayOpen = false
            openFolderId = null
            sheetOpen = true
        }

        val canTypeToSearch = homeShown.value && selectedIndex.intValue == 0 && pagerAtHome &&
            !sheetOpen && menuApp == null && !searchOpen && !todayOpen &&
            !pressController.open && pressController.session == null && openFolderId == null &&
            folderPicker == null && newFolder == null && renameFolderId == null &&
            removeFolderId == null
        LaunchedEffect(canTypeToSearch) {
            onKeyEntryEligible(canTypeToSearch)
        }
        DisposableEffect(Unit) {
            onDispose { onKeyEntryEligible(false) }
        }
        LaunchedEffect(hardwareSearchRequest) {
            val request = hardwareSearchRequest
            if (request != null) {
                if (canTypeToSearch) openSearch(request.second)
                onHardwareSearchConsumed()
            }
        }

        CompositionLocalProvider(
            LocalHapticFeedback provides effectiveHaptics,
            LocalReducedMotion provides reducedMotion,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pressDepth(pressController.depthProgress, reducedMotion),
            ) {
                val home = homeShown.value
                val contentIndex = selectedIndex.intValue
                val activeSection = if (contentIndex in 1..entries.lastIndex) {
                    sectionsByRailIndex[contentIndex]
                } else {
                    null
                }

                // One section at a time: a change removes the old content immediately and
                // settles the new list or Home along the direction of rail travel.
                key(contentIndex) {
                    SectionSettle(
                        direction = settleDirection.intValue,
                        offsetPx = Tuning.SectionSettleOffsetDp * unit,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (home) {
                            val pageWidthPx = screenWidthPx
                            val pagerGestures = rememberHomePagerGestures(
                                enabled = hasWidgets,
                                state = pagerState,
                                pageWidthPx = pageWidthPx,
                                mirrored = metrics.mirrored,
                                reducedMotion = reducedMotion,
                                exclusions = pagerExclusions,
                                origin = pagerOrigin,
                                onLongPressBackground = {
                                    sheetStartPage = SheetPage.MoveWidget
                                    menuApp = null
                                    searchOpen = false
                                    todayOpen = false
                                    openFolderId = null
                                    sheetOpen = true
                                },
                                scope = scope,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clipToBounds()
                                    .onGloballyPositioned {
                                        pagerOrigin.value = it.boundsInWindow().topLeft
                                    }
                                    .then(pagerGestures),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .offset {
                                            IntOffset(
                                                x = HomePagerMath.pageOffsetPx(
                                                    page = HomePagerMath.HOME,
                                                    progress = pagerState.progress,
                                                    pageWidthPx = pageWidthPx,
                                                    mirrored = metrics.mirrored,
                                                ).roundToInt(),
                                                y = 0,
                                            )
                                        }
                                        .graphicsLayer {
                                            // Clock picker previews sit over the real wallpaper; hide
                                            // Home's foreground so icons never show through previews.
                                            alpha = if (clockPickerOpen) 0f else 1f
                                        },
                                ) {
                        // Empty-background gestures: upward swipe opens search, double-tap locks
                        // when Device Admin is enabled. Favorites add their own swipe-up handling
                        // when the list is at the top; interactive children above swallow or
                        // observe touches first, so these never fire from clock/glance/rail/media
                        // or overlays.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(canTypeToSearch, settings.doubleTapToLock, unit) {
                                    if (!canTypeToSearch) return@pointerInput
                                    val thresholdPx = Tuning.SwipeUpSearchThresholdDp * unit
                                    val slopPx = Tuning.DoubleTapSlopDp * unit
                                    var lastTapUpTime = 0L
                                    var lastTapX = 0f
                                    var lastTapY = 0f
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val start = down.position
                                        val downTime = down.uptimeMillis
                                        var moved = false
                                        var triggered = false
                                        var totalDy = 0f
                                        var totalDx = 0f
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) {
                                                val upTime = change.uptimeMillis
                                                val endOffset = change.position
                                                if (!moved && !triggered &&
                                                    (endOffset - start).getDistance() <= slopPx
                                                ) {
                                                    val secondTap = lastTapUpTime != 0L &&
                                                        downTime - lastTapUpTime in 0..Tuning.DoubleTapTimeoutMs &&
                                                        (start - Offset(lastTapX, lastTapY)).getDistance() <= slopPx * 2.5f
                                                    if (secondTap) {
                                                        lastTapUpTime = 0L
                                                        if (settings.doubleTapToLock) actions.onDoubleTapLock()
                                                    } else {
                                                        lastTapUpTime = upTime
                                                        lastTapX = start.x
                                                        lastTapY = start.y
                                                    }
                                                } else {
                                                    lastTapUpTime = 0L
                                                }
                                                break
                                            }
                                            val delta = change.position - change.previousPosition
                                            totalDy += delta.y
                                            totalDx += delta.x
                                            if (!triggered && HomeGestureMath.isUpwardSwipe(
                                                    totalDx = totalDx,
                                                    totalDy = totalDy,
                                                    thresholdPx = thresholdPx,
                                                )
                                            ) {
                                                triggered = true
                                                moved = true
                                                change.consume()
                                                openSearch("")
                                            } else if (!moved &&
                                                kotlin.math.abs(totalDy) > slopPx * 0.5f &&
                                                kotlin.math.abs(totalDy) > kotlin.math.abs(totalDx)
                                            ) {
                                                moved = true
                                            } else if (!moved && kotlin.math.abs(totalDx) > slopPx) {
                                                moved = true
                                            }
                                        }
                                    }
                                },
                        )
                        ClockHost(
                            metrics = metrics,
                            accent = accent,
                            hapticsEnabled = settings.hapticsEnabled,
                            hidden = clockPickerOpen,
                            onOpenAlarms = { actions.onOpenAlarms() },
                            onOpenToday = { openToday() },
                            onOpenClockPicker = { clockPickerOpen = true },
                            weatherState = weatherState,
                            batteryPercent = batteryPercent,
                            nextAlarmMillis = nextAlarmMillis,
                            weatherUnit = settings.weatherUnit,
                            columnMaxWidthDp = portraitClockColumnCap,
                            modifier = Modifier.fillMaxSize(),
                        )
                        FavoritesList(
                            items = homeItems,
                            iconVersion = iconVersion,
                            iconFor = iconFor,
                            metrics = metrics,
                            pressController = pressController,
                            onLaunch = { entry, anchor -> launchFromRow(entry, anchor) },
                            onAppLongPress = { app, anchor -> openPressSheetFor(app, anchor) },
                            onFolderTap = { folder, _ -> openFolderId = folder.id },
                            onFolderLongPress = { folder, _ -> openPressSheetForFolder(folder) },
                            modifier = Modifier.fillMaxSize(),
                            iconsMasked = iconsMasked,
                            notificationCounts = notificationCounts,
                            accent = accent,
                            portraitTopDp = Tuning.FavoritesTopDp,
                            onSwipeUpSearch = if (canTypeToSearch) ({ openSearch("") }) else null,
                        )
                        HomeGlance(
                            metrics = metrics,
                            settings = settings,
                            weatherState = weatherState,
                            calendarEvents = calendarEvents,
                            batteryPercent = batteryPercent,
                            onOpenToday = { openToday() },
                            portraitColumnWidthDp = portraitGlanceColumnWidth,
                        )
                        if (settings.mediaPlayerEnabled && mediaState != null) {
                            val startPad = if (metrics.mirrored) Tuning.MediaCardRailMarginDp else Tuning.MediaCardMarginDp
                            val endPad = if (metrics.mirrored) Tuning.MediaCardMarginDp else Tuning.MediaCardRailMarginDp
                            val mediaModifier = landscapeGeometry?.let { geometry ->
                                val b = LandscapeLayout.mediaCardBounds(geometry)
                                Modifier
                                    .offset(x = metrics.dp(b.left), y = metrics.dp(b.top))
                                    .width(metrics.dp(b.width))
                                    .height(metrics.dp(b.height))
                            } ?: Modifier
                                .align(Alignment.BottomCenter)
                                .padding(
                                    start = metrics.dp(startPad),
                                    end = metrics.dp(endPad),
                                    bottom = metrics.dp(Tuning.MediaCardBottomDp),
                                )
                                .fillMaxWidth()
                                .height(
                                    metrics.dp(metrics.touchSizeDp(Tuning.MediaCardHeightDp)),
                                )
                            MediaCard(
                                media = mediaState,
                                metrics = metrics,
                                accent = accent,
                                onTogglePlay = actions.onMediaTogglePlay,
                                onPrevious = actions.onMediaPrevious,
                                onNext = actions.onMediaNext,
                                modifier = Modifier
                                    .pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) awaitPointerEvent()
                                        }
                                    }
                                    .then(mediaModifier)
                                    .trackMediaCardExclusion(pagerExclusions),
                            )
                        }
                                }
                                if (hasWidgets) {
                                    WidgetPage(
                                        metrics = metrics,
                                        pinnedWidgets = pinnedWidgets,
                                        widgetHost = widgetHost,
                                        refreshRevision = widgetRevision,
                                        exclusions = pagerExclusions,
                                        scrollState = widgetPageScroll,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .offset {
                                                IntOffset(
                                                    x = HomePagerMath.pageOffsetPx(
                                                        page = HomePagerMath.WIDGETS,
                                                        progress = pagerState.progress,
                                                        pageWidthPx = pageWidthPx,
                                                        mirrored = metrics.mirrored,
                                                    ).roundToInt(),
                                                    y = 0,
                                                )
                                            },
                                    )
                                }
                                if (hasWidgets) {
                                    val activePage = if (pagerState.dragging) {
                                        if (pagerState.progress >= 0.5f) {
                                            HomePagerMath.WIDGETS
                                        } else {
                                            HomePagerMath.HOME
                                        }
                                    } else {
                                        pagerState.page
                                    }
                                    WidgetPageIndicator(
                                        metrics = metrics,
                                        accent = accent,
                                        activePage = activePage,
                                        mirrored = metrics.mirrored,
                                        visible = HomePagerMath.indicatorVisible(
                                            dragging = pagerState.dragging,
                                            page = pagerState.page,
                                            progress = pagerState.progress,
                                        ),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(
                                                bottom = metrics.dp(
                                                    WidgetPageLayout.indicatorBottomDp(
                                                        metrics.insets,
                                                        metrics.scale,
                                                    ),
                                                ),
                                            ),
                                    )
                                }
                            }
                        } else if (activeSection != null) {
                            GroupSection(
                                section = activeSection,
                                metrics = metrics,
                                iconVersion = iconVersion,
                                iconFor = iconFor,
                                recentApps = recentApps,
                                scrollEnabled = !isScrubbing.value,
                                pressController = pressController,
                                onLaunch = { entry, anchor -> launchFromRow(entry, anchor) },
                                onHomeSettings = openSheetFromLauncher,
                                onAppLongPress = { app, anchor -> openPressSheetFor(app, anchor) },
                                iconsMasked = iconsMasked,
                                notificationCounts = notificationCounts,
                                accent = accent,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                RailCanvas(
                    entries = entries,
                    selectedIndex = selectedIndex.intValue,
                    metrics = metrics,
                    ysDp = ysDp,
                    fingerY = fingerY,
                    targetAmpDp = targetAmpDp,
                    grow = grow,
                    retract = retract,
                    bubbleVisible = bubbleVisible,
                    bubbleAlpha = bubbleAlpha,
                    bubbleScale = bubbleScale,
                    railLit = railLit,
                    waveSigmaDp = settings.waveWidthDp,
                    accent = accent,
                    modifier = Modifier.fillMaxSize(),
                )

                // 48 dp edge touch strip at the same bounds as the rail's system gesture
                // exclusion rect, so a drag that starts at the screen edge still scrubs the rail.
                val railStripModifier = landscapeGeometry?.let { geometry ->
                    val strip = geometry.railStrip
                    Modifier
                        .offset(x = metrics.dp(strip.left), y = metrics.dp(strip.top))
                        .width(metrics.dp(strip.width))
                        .height(metrics.dp(strip.height))
                } ?: Modifier
                    .align(if (metrics.mirrored) Alignment.CenterStart else Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(metrics.dp(stripWidthDp))
                val railStripTopDp = if (metrics.landscape && landscapeGeometry != null) {
                    landscapeGeometry.railStrip.top
                } else {
                    0f
                }
                val railTouchTopDp = ((railTouchBoundsDp?.start ?: 0f) - railStripTopDp)
                    .coerceAtLeast(0f)
                val railTouchBottomDp = ((railTouchBoundsDp?.endInclusive ?: 0f) - railStripTopDp)
                    .coerceAtLeast(railTouchTopDp)
                Box(
                    modifier = railStripModifier.systemGestureExclusion(),
                ) {
                    if (railTouchBoundsDp != null) {
                        // Only the measured glyph span plus half a pitch at each end is a pointer
                        // target; touches above/below fall through to other Home gestures.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = metrics.dp(railTouchTopDp))
                                .height(metrics.dp(railTouchBottomDp - railTouchTopDp))
                                .pointerInput(
                                    entries,
                                    ysPx,
                                    unit,
                                    metrics.mirrored,
                                    settings.waveAmplitudeDp,
                                    metrics.landscape,
                                    metrics.insets,
                                    railStripTopDp,
                                    railTouchTopDp,
                                    railTouchBottomDp,
                                ) {
                                    val pointerTopPx = (railStripTopDp + railTouchTopDp) * unit
                                    val fallbackPitchPx = Tuning.RailPitchDp * unit
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val rawVisualY = down.position.y + pointerTopPx
                                        if (!RailMath.isWithinTouchBounds(rawVisualY, ysPx, fallbackPitchPx)) {
                                            return@awaitEachGesture
                                        }
                                        val previousIndex = selectedIndex.intValue
                                        // Clamp to the measured centres of the first (★) and last
                                        // (○) glyphs, using full-window coordinates for bubble,
                                        // selection and wave alike.
                                        fun clampedY(localY: Float): Float =
                                            RailMath.clampToRail(localY + pointerTopPx, ysPx)

                                        down.consume()
                                        val downVisualY = clampedY(down.position.y)
                                        isScrubbing.value = true
                                        railLit.value = true
                                        bubbleVisible.value = true
                                        fingerY.floatValue = downVisualY
                                        targetAmpDp.floatValue =
                                            amplitudeFor((down.position.x - railLocalX) / unit)

                                        pressJob.job?.cancel()
                                        pressJob.job = scope.launch {
                                            grow.snapTo(0f)
                                            retract.snapTo(0f)
                                            bubbleAlpha.snapTo(0f)
                                            bubbleScale.snapTo(Tuning.ScrubberInStartScale)
                                            launch {
                                                grow.animateTo(
                                                    targetValue = 1f,
                                                    animationSpec = tween(
                                                        durationMillis = Tuning.DurationWaveGrowMs,
                                                        easing = Tuning.WaveGrowEasing,
                                                    ),
                                                )
                                            }
                                            launch {
                                                bubbleAlpha.animateTo(
                                                    targetValue = 1f,
                                                    animationSpec = tween(
                                                        durationMillis = Tuning.DurationCircleInMs,
                                                        easing = Tuning.BubbleInEasing,
                                                    ),
                                                )
                                            }
                                            launch {
                                                bubbleScale.animateTo(
                                                    targetValue = 1f,
                                                    animationSpec = tween(
                                                        durationMillis = Tuning.DurationCircleInMs,
                                                        easing = Tuning.BubbleInEasing,
                                                    ),
                                                )
                                            }
                                        }

                                        selectRail(RailMath.nearestIndex(ysPx, downVisualY), haptic = true)

                                        var active = true
                                        try {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                if (change == null) break
                                                if (!change.pressed) {
                                                    change.consume()
                                                    active = false
                                                    endScrubVisuals()
                                                    break
                                                }
                                                if (change.positionChanged()) {
                                                    change.consume()
                                                    val visualY = clampedY(change.position.y)
                                                    fingerY.floatValue = visualY
                                                    targetAmpDp.floatValue =
                                                        amplitudeFor((change.position.x - railLocalX) / unit)
                                                    val nearest = RailMath.nearestIndex(ysPx, visualY)
                                                    if (nearest != selectedIndex.intValue) {
                                                        selectRail(nearest, haptic = true)
                                                    }
                                                }
                                            }
                                        } finally {
                                            if (active) {
                                                // Pointer cancelled or lost: stop visuals and restore the view
                                                // that was on screen when this scrub started.
                                                endScrubVisuals()
                                                selectRail(previousIndex, haptic = false)
                                            }
                                        }
                                    }
                                },
                        )
                    }
                    // The drawn rail fits ~23 entries in < 450 dp, so individual click nodes would
                    // receive overlapping 48 dp minimum-touch accessibility bounds and point at
                    // the wrong glyph. Expose the rail as one adjustable target instead: focus it
                    // to hear the selected entry and its position, swipe up/down (setProgress) or
                    // use the custom actions to jump sections, without adding pointer input over
                    // the parent scrubber.
                    val railCount = entries.size
                    val railIndex = selectedIndex.intValue.coerceIn(0, (railCount - 1).coerceAtLeast(0))
                    val railLast = (railCount - 1).coerceAtLeast(0)
                    val railLabel = when (val entry = entries.getOrNull(railIndex) ?: RailEntry.Star) {
                        is RailEntry.Star -> context.getString(R.string.favorites)
                        is RailEntry.Letter -> entry.letter
                        is RailEntry.Other -> "#"
                        is RailEntry.Launcher -> context.getString(R.string.launcher_section)
                    }
                    val railTopDp = ((ysDp.firstOrNull() ?: 0f) - railStripTopDp - Tuning.RailPitchDp)
                        .coerceAtLeast(0f)
                    val railBottomDp = ((ysDp.lastOrNull() ?: (metrics.heightDp + railStripTopDp)) -
                        railStripTopDp + Tuning.RailPitchDp)
                    val railHeightDp = (railBottomDp - railTopDp)
                        .coerceAtLeast(metrics.touchSizeDp(Tuning.MinTouchDp))
                    val railCustomActions = buildList {
                        if (railIndex > 0) {
                            add(
                                CustomAccessibilityAction(context.getString(R.string.rail_previous_section)) {
                                    selectRail(railIndex - 1)
                                    true
                                },
                            )
                            add(
                                CustomAccessibilityAction(context.getString(R.string.rail_open_favorites)) {
                                    selectRail(0)
                                    true
                                },
                            )
                        }
                        if (railIndex < railLast) {
                            add(
                                CustomAccessibilityAction(context.getString(R.string.rail_next_section)) {
                                    selectRail(railIndex + 1)
                                    true
                                },
                            )
                            add(
                                CustomAccessibilityAction(context.getString(R.string.rail_open_launcher, context.getString(R.string.launcher_section))) {
                                    selectRail(railLast)
                                    true
                                },
                            )
                        }
                    }
                    fun stepRail(delta: Int): Boolean {
                        val target = (railIndex + delta).coerceIn(0, railLast)
                        if (target == railIndex) return false
                        selectRail(target)
                        return true
                    }
                    Box(
                        modifier = Modifier
                            .offset(y = metrics.dp(railTopDp))
                            .fillMaxWidth()
                            .height(metrics.dp(railHeightDp))
                            .semantics {
                                contentDescription = context.getString(R.string.app_rail)
                                stateDescription = context.getString(R.string.rail_state, railLabel, railIndex + 1, railCount)
                                progressBarRangeInfo = ProgressBarRangeInfo(
                                    current = railIndex.toFloat(),
                                    range = 0f..railLast.toFloat(),
                                    steps = (railCount - 2).coerceAtLeast(0),
                                )
                                setProgress { value ->
                                    val target = value.roundToInt().coerceIn(0, railLast)
                                    selectRail(target)
                                    true
                                }
                                onClick(label = context.getString(R.string.rail_select_next)) {
                                    stepRail(1)
                                    true
                                }
                                customActions = railCustomActions
                            }
                            .onKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                                when (event.key) {
                                    Key.DirectionUp, Key.DirectionLeft -> stepRail(-1)
                                    Key.DirectionDown, Key.DirectionRight -> stepRail(1)
                                    Key.Enter, Key.NumPadEnter, Key.Spacebar -> stepRail(1)
                                    else -> false
                                }
                            }
                            .focusable(),
                    )
                }

                ClockPicker(
                    open = clockPickerOpen,
                    metrics = metrics,
                    accent = accent,
                    hapticsEnabled = settings.hapticsEnabled,
                    onSelectStyle = actions.onClockStyleChange,
                    onHourFormatChange = actions.onClockHourFormatChange,
                    onShowDateChange = actions.onCalendarShowDateChange,
                    onSizeChange = actions.onClockSizeChange,
                    onAlignmentChange = actions.onClockAlignmentChange,
                    onDismissRequest = { clockPickerOpen = false },
                )

                WidgetSheet(
                    open = sheetOpen,
                    startPage = sheetStartPage,
                    screenHeightPx = screenHeightPx,
                    unitPx = unit,
                    metrics = metrics,
                    settings = settings,
                    homeItems = homeItems,
                    folderEditorId = folderEditorId,
                    allApps = allApps,
                    hiddenApps = hiddenAppList,
                    iconPacks = iconPacks,
                    iconVersion = iconVersion,
                    iconFor = iconFor,
                    onOpenClockPicker = {
                        sheetOpen = false
                        clockPickerOpen = true
                    },
                    calendarAccessGranted = calendarAccessGranted,
                    weatherLocationGranted = weatherLocationGranted,
                    mediaAccessGranted = mediaAccessGranted,
                    calendarEvents = calendarEvents,
                    widgetProviders = widgetProviders,
                    pinnedWidgets = pinnedWidgets,
                    actions = actions,
                    onAppLongPress = {
                        menuStartRenaming = false
                        menuApp = it
                    },
                    onRequestRenameFolder = { folder -> renameFolderId = folder.id },
                    onRequestRemoveFolder = { folder -> removeFolderId = folder.id },
                    onDismissRequest = {
                        sheetOpen = false
                        folderEditorId = null
                    },
                )

                FolderOverlay(
                    folder = openFolder,
                    iconVersion = iconVersion,
                    iconFor = iconFor,
                    metrics = metrics,
                    insets = insets,
                    accent = accent,
                    iconsMasked = iconsMasked,
                    notificationCounts = notificationCounts,
                    pressController = pressController,
                    reducedMotion = reducedMotion,
                    onEdit = { folder -> openFolderEditor(folder) },
                    onDismiss = { openFolderId = null },
                    onLaunchApp = { entry, anchor ->
                        openFolderId = null
                        launchFromRow(entry, anchor)
                    },
                    onLongPressApp = { app, _, anchor -> openPressSheetFor(app, anchor) },
                )

                menuApp?.let { app ->
                    val icon = remember(app.key, iconVersion) { iconFor(app.key) }
                    AppContextMenu(
                        app = app,
                        isFavorite = app.key in settings.favorites ||
                            settings.folders.any { app.key in it.apps },
                        isRenamed = settings.renameOverrides.containsKey(app.key),
                        icon = icon,
                        metrics = metrics,
                        accent = accent,
                        onDismiss = {
                            menuApp = null
                            menuStartRenaming = false
                        },
                        onToggleFavorite = { makeFavorite -> actions.onToggleFavorite(app, makeFavorite) },
                        onRename = { label -> actions.onRenameApp(app.key, label) },
                        onHide = { actions.onHideApp(app) },
                        onAppInfo = { actions.onAppInfo(app) },
                        onUninstall = { actions.onUninstall(app) },
                        onLaunchShortcut = { shortcutId -> actions.onLaunchShortcut(app, shortcutId) },
                        iconsMasked = iconsMasked,
                        startRenaming = menuStartRenaming,
                    )
                }

                if (todayOpen) {
                    TodaySheet(
                        metrics = metrics,
                        settings = settings,
                        weatherState = weatherState,
                        weatherLocationGranted = weatherLocationGranted,
                        calendarEvents = calendarEvents,
                        calendarAccessGranted = calendarAccessGranted,
                        nextAlarmMillis = nextAlarmMillis,
                        actions = actions,
                        onDismiss = { todayOpen = false },
                    )
                }

                if (searchOpen) {
                    key(searchSession) {
                        SearchOverlay(
                            metrics = metrics,
                            settings = settings,
                            visibleApps = allApps,
                            iconVersion = iconVersion,
                            iconFor = iconFor,
                            initialQuery = searchQuery,
                            pressController = pressController,
                            onDismiss = { searchOpen = false },
                            onLaunchApp = { entry ->
                                searchOpen = false
                                actions.onLaunch(entry)
                            },
                            onAppLongPress = { entry, anchor ->
                                searchOpen = false
                                openPressSheetFor(entry, anchor)
                            },
                            onOpenSetting = { settingAction ->
                                searchOpen = false
                                actions.onOpenSetting(settingAction)
                            },
                            onWebSearch = { query ->
                                searchOpen = false
                                actions.onWebSearch(query)
                            },
                        )
                    }
                }

                folderPicker?.let { request ->
                    FolderPickerOverlay(
                        target = request.target,
                        folders = folders,
                        excludedFolderId = request.sourceFolderId,
                        iconVersion = iconVersion,
                        iconFor = iconFor,
                        metrics = metrics,
                        accent = accent,
                        iconsMasked = iconsMasked,
                        onDismiss = { folderPicker = null },
                        onNewFolder = {
                            folderPicker = null
                            newFolder = NewFolderRequest(request.target, request.sourceFolderId)
                        },
                        onPickFolder = { folder ->
                            folderPicker = null
                            actions.onAddAppToFolder(request.target.key, folder.id)
                        },
                    )
                }

                newFolder?.let { request ->
                    FolderNameDialog(
                        title = context.getString(R.string.new_folder_title),
                        initial = "",
                        confirmLabel = context.getString(R.string.create),
                        body = context.getString(R.string.folder_dialog_body, request.target.label),
                        metrics = metrics,
                        accent = accent,
                        onConfirm = { name ->
                            newFolder = null
                            actions.onCreateFolderWithApp(request.target.key, name)
                        },
                        onDismiss = { newFolder = null },
                    )
                }

                renameFolderTarget?.let { folder ->
                    FolderNameDialog(
                        title = context.getString(R.string.rename_folder),
                        initial = folder.name,
                        confirmLabel = context.getString(R.string.save),
                        metrics = metrics,
                        accent = accent,
                        onConfirm = { name ->
                            renameFolderId = null
                            actions.onRenameFolder(folder.id, name)
                        },
                        onDismiss = { renameFolderId = null },
                    )
                }

                removeFolderTarget?.let { folder ->
                    val count = folder.apps.size
                    val body = if (count == 1) {
                        context.getString(R.string.remove_folder_one_body, folder.name, folder.apps.first().label)
                    } else {
                        context.getString(R.string.remove_folder_many_body, folder.name, count)
                    }
                    FolderConfirmDialog(
                        title = context.getString(R.string.remove_folder),
                        body = body,
                        confirmLabel = context.getString(R.string.remove),
                        metrics = metrics,
                        accent = accent,
                        onConfirm = {
                            removeFolderId = null
                            if (openFolderId == folder.id) openFolderId = null
                            if (folderEditorId == folder.id) {
                                folderEditorId = null
                                sheetOpen = false
                            }
                            actions.onRemoveFolder(folder.id)
                        },
                        onDismiss = { removeFolderId = null },
                    )
                }
            }

            PressDepthEffects(
                active = pressController.session != null,
                reducedMotion = reducedMotion,
            )
            PressActionSheetHost(
                controller = pressController,
                accent = accent,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
    }
}

/** Fades 40% -> 100% and translates the incoming section to rest without relayout. */
@Composable
private fun SectionSettle(
    direction: Int,
    offsetPx: Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            progress.snapTo(1f)
        } else if (progress.value < 1f) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = Tuning.DurationSectionSettleMs,
                    easing = Tuning.SectionSettleEasing,
                ),
            )
        }
    }
    Box(
        modifier = modifier.graphicsLayer {
            val p = if (reducedMotion) 1f else progress.value
            alpha = Tuning.SectionSettleStartAlpha +
                (1f - Tuning.SectionSettleStartAlpha) * p
            translationY = direction * offsetPx * (1f - p)
        },
    ) {
        content()
    }
}
