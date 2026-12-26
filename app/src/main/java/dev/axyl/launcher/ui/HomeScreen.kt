package dev.axyl.launcher.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.ClockText
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.apps.AppIndex
import dev.axyl.launcher.apps.IconPackInfo
import dev.axyl.launcher.calendar.CalendarEvent
import dev.axyl.launcher.data.IconShape
import dev.axyl.launcher.data.LauncherSettings
import dev.axyl.launcher.media.MediaUiState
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

private object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

/**
 * Transparent Home canvas over the system wallpaper. All positions come from Tuning and scale
 * proportionally with the viewport. Nothing opaque is drawn here.
 *
 * Step 2: the rail sits along the trailing edge (leading in left-handed mode). Dragging it bends
 * the glyphs along a Gaussian bell centred on the finger, shows the accent scrubber bubble,
 * swaps the clock/favourites for the selected letter's list (or the launcher section) instantly,
 * and leaves that list on screen after release. Back, the Home button, or dragging back to the
 * star returns to favourites with a 220 ms fade/rise.
 *
 * Step 4: live customization settings drive font, icon/row/label sizing, accent, wave shape,
 * haptics, mirroring and hidden/renamed apps. Long-press opens the app menu; the sheet hosts
 * Clock Style, Edit Favorites and Home Screen Settings.
 */
@Composable
fun HomeScreen(
    favorites: List<AppEntry>,
    index: AppIndex,
    recentApps: List<AppEntry>,
    allApps: List<AppEntry>,
    hiddenAppList: List<AppEntry>,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    clock: ClockText,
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
    nowMillis: Long,
    system24Hour: Boolean,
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
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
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
        val metrics = remember(
            maxWidth,
            maxHeight,
            settings.font,
            settings.iconSizeDp,
            settings.rowSpacingDp,
            settings.labelSizeSp,
            settings.leftHanded,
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
                mirrored = settings.leftHanded,
                heightDp = maxHeight.value,
                landscape = landscape,
                insets = insets,
            )
        }
        val landscapeGeometry = if (metrics.landscape) metrics.landscapeGeometry else null
        val accent = Color(settings.accentColorArgb)
        val unit = density.density * metrics.scale // pixels per design dp
        val screenHeightPx = constraints.maxHeight.toFloat()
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
        val bubbleRadiusPx = Tuning.ScrubberDiameterDp * 0.5f * unit
        val view = LocalView.current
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
        val risePx = Tuning.DurationReturnRiseDp * unit
        val clockPressX = if (metrics.mirrored) {
            maxWidth - metrics.dp(Tuning.ClockLongPressLeftDp + Tuning.ClockLongPressWidthDp)
        } else {
            metrics.dp(Tuning.ClockLongPressLeftDp)
        }

        // Navigation/content state: 0 is Home, > 0 is a section (letter, # or launcher).
        val selectedIndex = remember { mutableIntStateOf(0) }
        val selectedEntry = remember { mutableStateOf<RailEntry?>(RailEntry.Star) }
        val homeShown = remember { mutableStateOf(true) }
        val activeSectionIndex = remember { mutableIntStateOf(-1) }
        val isScrubbing = remember { mutableStateOf(false) }
        val returnProgress = remember { Animatable(1f) }
        val returnJob = remember { JobSlot() }
        val pressJob = remember { JobSlot() }

        // Settings sheet, widgets panel and app context menu state.
        var sheetOpen by remember { mutableStateOf(false) }
        var widgetsOpen by remember { mutableStateOf(false) }
        var sheetStartPage by remember { mutableStateOf(SheetPage.Main) }
        var menuApp by remember { mutableStateOf<AppEntry?>(null) }
        var searchOpen by remember { mutableStateOf(false) }
        var searchSession by remember { mutableIntStateOf(0) }
        var searchQuery by remember { mutableStateOf("") }
        var todayOpen by remember { mutableStateOf(false) }
        val clockInteraction = remember { MutableInteractionSource() }
        val iconsMasked = settings.iconShape != IconShape.System

        fun openSearch(initial: String) {
            sheetOpen = false
            widgetsOpen = false
            menuApp = null
            todayOpen = false
            searchQuery = initial
            searchSession += 1
            searchOpen = true
        }

        fun openToday() {
            if (searchOpen) return
            sheetOpen = false
            widgetsOpen = false
            menuApp = null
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

        /** Returns to clock + favourites; the outgoing section fades out as Home fades in/rises. */
        fun showHome(animated: Boolean, haptic: Boolean, oldSelected: Int) {
            val wasHome = homeShown.value && selectedIndex.intValue == 0 && activeSectionIndex.intValue <= 0
            if (haptic && oldSelected != 0) tick()
            selectedIndex.intValue = 0
            selectedEntry.value = RailEntry.Star
            if (wasHome) return
            homeShown.value = true
            val outgoing = activeSectionIndex.intValue
            if (outgoing <= 0) {
                activeSectionIndex.intValue = -1
                return
            }
            returnJob.job?.cancel()
            if (!animated) {
                scope.launch {
                    returnProgress.snapTo(1f)
                    activeSectionIndex.intValue = -1
                }
            } else {
                returnJob.job = scope.launch {
                    returnProgress.snapTo(0f)
                    returnProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = Tuning.DurationReturnMs,
                            easing = Tuning.ReturnEasing,
                        ),
                    )
                    if (homeShown.value && selectedIndex.intValue == 0) {
                        activeSectionIndex.intValue = -1
                    }
                }
            }
        }

        /** Instant content selection while scrubbing (or on Back/Home); only return animates. */
        fun selectRail(index: Int, haptic: Boolean = true) {
            if (entries.isEmpty()) return
            val bounded = index.coerceIn(0, entries.lastIndex)
            val old = selectedIndex.intValue
            if (bounded == 0) {
                if (old != 0 || !homeShown.value) {
                    showHome(animated = true, haptic = haptic, oldSelected = old)
                }
                return
            }
            if (old != bounded && haptic) tick()
            returnJob.job?.cancel()
            homeShown.value = false
            selectedIndex.intValue = bounded
            selectedEntry.value = entries.getOrNull(bounded)
            activeSectionIndex.intValue = bounded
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
                if (sheetOpen) sheetOpen = false
                widgetsOpen = false
                menuApp = null
                searchOpen = false
                todayOpen = false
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

        BackHandler(
            enabled = !homeShown.value && !sheetOpen && !widgetsOpen && menuApp == null &&
                !searchOpen && !todayOpen,
        ) {
            selectRail(0, haptic = false)
        }

        // Sheet close request; an open detail page is popped by WidgetSheet's own handler first.
        BackHandler(enabled = sheetOpen && menuApp == null && !searchOpen && !todayOpen) {
            sheetOpen = false
        }

        // Widgets panel sits above Home and closes on Back before Home navigation changes.
        BackHandler(enabled = widgetsOpen && !sheetOpen && menuApp == null && !searchOpen && !todayOpen) {
            widgetsOpen = false
        }

        val openSheetFromLauncher = {
            sheetStartPage = SheetPage.HomeSettings
            todayOpen = false
            sheetOpen = true
        }
        val openMainSheet = {
            sheetStartPage = SheetPage.Main
            todayOpen = false
            searchOpen = false
            sheetOpen = true
        }

        val canTypeToSearch = homeShown.value && selectedIndex.intValue == 0 &&
            !sheetOpen && !widgetsOpen && menuApp == null && !searchOpen && !todayOpen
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

        CompositionLocalProvider(LocalHapticFeedback provides effectiveHaptics) {
            Box(Modifier.fillMaxSize()) {
                val home = homeShown.value
                val activeIndex = activeSectionIndex.intValue
                val activeSection = if (activeIndex in 1..entries.lastIndex) sectionsByRailIndex[activeIndex] else null

                // Outgoing list fading out underneath the returning Home.
                if (home && activeSection != null) {
                    key("outgoing", activeSection.railIndex) {
                        GroupSection(
                            section = activeSection,
                            metrics = metrics,
                            iconVersion = iconVersion,
                            iconFor = iconFor,
                            recentApps = recentApps,
                            scrollEnabled = false,
                            onLaunch = actions.onLaunch,
                            onHomeSettings = openSheetFromLauncher,
                            onAppLongPress = { menuApp = it },
                            iconsMasked = iconsMasked,
                            notificationCounts = notificationCounts,
                            accent = accent,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = 1f - returnProgress.value },
                        )
                    }
                }

                // The held / released section list (letters, # or launcher).
                if (!home && activeSection != null) {
                    key("active", activeSection.railIndex) {
                        GroupSection(
                            section = activeSection,
                            metrics = metrics,
                            iconVersion = iconVersion,
                            iconFor = iconFor,
                            recentApps = recentApps,
                            scrollEnabled = !isScrubbing.value,
                            onLaunch = actions.onLaunch,
                            onHomeSettings = openSheetFromLauncher,
                            onAppLongPress = { menuApp = it },
                            iconsMasked = iconsMasked,
                            notificationCounts = notificationCounts,
                            accent = accent,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Clock + favourites: fades in and rises 30 dp on return.
                if (home) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = returnProgress.value
                                alpha = p
                                translationY = (1f - p) * risePx
                            },
                    ) {
                        // Empty-background gestures: vertical swipe-down opens search, double-tap
                        // locks when Device Admin is enabled. Interactive children above swallow
                        // or observe touches first, so these never fire from clock/glance/favorites/
                        // rail/media/widget tab or overlays.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(canTypeToSearch, settings.doubleTapToLock, unit) {
                                    if (!canTypeToSearch) return@pointerInput
                                    val thresholdPx = Tuning.SwipeDownSearchThresholdDp * unit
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
                                            if (!triggered && totalDy > thresholdPx &&
                                                totalDy > kotlin.math.abs(totalDx) * 1.2f
                                            ) {
                                                triggered = true
                                                moved = true
                                                change.consume()
                                                openSearch("")
                                            } else if (!moved && totalDy > slopPx * 0.5f &&
                                                totalDy > kotlin.math.abs(totalDx)
                                            ) {
                                                moved = true
                                            } else if (!moved && kotlin.math.abs(totalDx) > slopPx) {
                                                moved = true
                                            }
                                        }
                                    }
                                },
                        )
                        ClockWidget(
                            clock = clock,
                            metrics = metrics,
                            clockStyle = settings.clockStyle,
                            showDate = settings.calendarShowDate,
                            modifier = Modifier.fillMaxSize(),
                        )
                        // Clock tap opens alarms, date tap opens Today; long-press either still
                        // opens the Widget sheet (clock/date settings).
                        val clockTapHeightDp = metrics.portraitClockPressHeightDp(settings.calendarShowDate)
                        val clockPressModifier = landscapeGeometry?.let { geometry ->
                            val b = LandscapeLayout.clockBounds(geometry, settings.calendarShowDate)
                            Modifier
                                .offset(x = metrics.dp(b.left), y = metrics.dp(b.top))
                                .size(width = metrics.dp(b.width), height = metrics.dp(b.height))
                        } ?: Modifier
                            .offset(
                                x = clockPressX,
                                y = metrics.dp(Tuning.ClockLongPressTopDp),
                            )
                            .size(
                                width = metrics.dp(Tuning.ClockLongPressWidthDp),
                                height = metrics.dp(clockTapHeightDp),
                            )
                        Box(
                            modifier = clockPressModifier
                                .semantics { contentDescription = "Open alarms" }
                                .combinedClickable(
                                    interactionSource = clockInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClickLabel = "Open alarms",
                                    onClick = { actions.onOpenAlarms() },
                                    onLongClick = {
                                        if (settings.hapticsEnabled) {
                                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                        }
                                        openMainSheet()
                                    },
                                ),
                        )
                        if (settings.calendarShowDate) {
                            val dateInteraction = remember { MutableInteractionSource() }
                            val datePressTopDp = Tuning.ClockLongPressTopDp + clockTapHeightDp
                            val datePressHeightDp = metrics.portraitDatePressHeightDp()
                            val datePressModifier = landscapeGeometry?.let { geometry ->
                                val b = LandscapeLayout.datePressBounds(geometry)
                                Modifier
                                    .offset(x = metrics.dp(b.left), y = metrics.dp(b.top))
                                    .size(width = metrics.dp(b.width), height = metrics.dp(b.height))
                            } ?: Modifier
                                .offset(
                                    x = clockPressX,
                                    y = metrics.dp(datePressTopDp),
                                )
                                .size(
                                    width = metrics.dp(Tuning.ClockLongPressWidthDp),
                                    height = metrics.dp(datePressHeightDp),
                                )
                            Box(
                                modifier = datePressModifier
                                    .semantics { contentDescription = "Open Today" }
                                    .combinedClickable(
                                        interactionSource = dateInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClickLabel = "Open Today",
                                        onClick = { openToday() },
                                        onLongClick = {
                                            if (settings.hapticsEnabled) {
                                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                            }
                                            openMainSheet()
                                        },
                                    ),
                            )
                        }
                        // Subtle visible search button near the clock/date header.
                        val searchInteraction = remember { MutableInteractionSource() }
                        val searchButtonModifier = landscapeGeometry?.let { geometry ->
                            val b = LandscapeLayout.homeSearchBounds(geometry)
                            Modifier
                                .offset(x = metrics.dp(b.left), y = metrics.dp(b.top))
                                .size(width = metrics.dp(b.width), height = metrics.dp(b.height))
                        } ?: Modifier
                            .align(if (metrics.mirrored) Alignment.TopStart else Alignment.TopEnd)
                            .padding(
                                top = metrics.dp(Tuning.SearchButtonTopDp),
                                start = if (metrics.mirrored) metrics.dp(Tuning.SearchButtonMarginDp) else 0.dp,
                                end = if (metrics.mirrored) 0.dp else metrics.dp(Tuning.SearchButtonMarginDp),
                            )
                            .size(metrics.dp(metrics.touchSizeDp(Tuning.SearchButtonSizeDp)))
                        Box(
                            modifier = searchButtonModifier
                                .clip(CircleShape)
                                .background(Tuning.SearchButtonBackground)
                                .semantics { contentDescription = "Search" }
                                .clickable(
                                    interactionSource = searchInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClickLabel = "Search",
                                    onClick = { openSearch("") },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            SearchGlyph(
                                modifier = Modifier.size(metrics.dp(Tuning.SearchButtonGlyphDp)),
                                color = Tuning.TextPrimary.copy(alpha = Tuning.SearchButtonAlpha),
                            )
                        }
                        FavoritesList(
                            favorites = favorites,
                            iconVersion = iconVersion,
                            iconFor = iconFor,
                            metrics = metrics,
                            onLaunch = actions.onLaunch,
                            onLongPress = { menuApp = it },
                            modifier = Modifier.fillMaxSize(),
                            iconsMasked = iconsMasked,
                            notificationCounts = notificationCounts,
                            accent = accent,
                            portraitTopDp = metrics.portraitFavoritesTopDp(settings.calendarShowDate),
                        )
                        HomeGlance(
                            metrics = metrics,
                            settings = settings,
                            weatherState = weatherState,
                            calendarEvents = calendarEvents,
                            batteryPercent = batteryPercent,
                            nowMillis = nowMillis,
                            system24Hour = system24Hour,
                            onOpenToday = { openToday() },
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
                                    .then(mediaModifier),
                            )
                        }
                        if (pinnedWidgets.isNotEmpty()) {
                            WidgetsTab(
                                metrics = metrics,
                                onOpen = {
                                    searchOpen = false
                                    todayOpen = false
                                    widgetsOpen = true
                                },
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
                Box(
                    modifier = railStripModifier
                        .systemGestureExclusion()
                        .pointerInput(
                            entries,
                            ysPx,
                            unit,
                            metrics.mirrored,
                            settings.waveAmplitudeDp,
                            metrics.landscape,
                            metrics.insets,
                        ) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val previousIndex = selectedIndex.intValue
                                // The landscape strip is offset down to the safe top; pointer
                                // positions are local to the strip while rail glyphs/bubble are
                                // drawn in full-window coordinates.
                                val stripTopPx = if (metrics.landscape && landscapeGeometry != null) {
                                    metrics.dp(landscapeGeometry.railStrip.top).value * density.density
                                } else {
                                    0f
                                }
                                val minY = bubbleRadiusPx
                                val maxY = (screenHeightPx - bubbleRadiusPx).coerceAtLeast(minY)
                                fun visualY(localY: Float): Float = (localY + stripTopPx).coerceIn(minY, maxY)
                                fun selectY(localY: Float): Float =
                                    if (metrics.landscape) localY + stripTopPx else visualY(localY)

                                down.consume()
                                val downVisualY = visualY(down.position.y)
                                isScrubbing.value = true
                                railLit.value = true
                                bubbleVisible.value = true
                                fingerY.floatValue = downVisualY
                                targetAmpDp.floatValue = amplitudeFor((down.position.x - railLocalX) / unit)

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

                                selectRail(RailMath.nearestIndex(ysPx, selectY(down.position.y)), haptic = true)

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
                                            fingerY.floatValue = visualY(change.position.y)
                                            targetAmpDp.floatValue =
                                                amplitudeFor((change.position.x - railLocalX) / unit)
                                            val nearest = RailMath.nearestIndex(
                                                ysPx,
                                                selectY(change.position.y),
                                            )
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
                ) {
                    // The drawn rail fits ~23 entries in < 450 dp, so individual click nodes would
                    // receive overlapping 48 dp minimum-touch accessibility bounds and point at
                    // the wrong glyph. Expose the rail as one adjustable target instead: focus it
                    // to hear the selected entry and its position, swipe up/down (setProgress) or
                    // use the custom actions to jump sections, without adding pointer input over
                    // the parent scrubber.
                    val stripTopDp = if (metrics.landscape && landscapeGeometry != null) {
                        landscapeGeometry.railStrip.top
                    } else {
                        0f
                    }
                    val railCount = entries.size
                    val railIndex = selectedIndex.intValue.coerceIn(0, (railCount - 1).coerceAtLeast(0))
                    val railLast = (railCount - 1).coerceAtLeast(0)
                    val railLabel = railEntryLabel(entries.getOrNull(railIndex) ?: RailEntry.Star)
                    val railTopDp = ((ysDp.firstOrNull() ?: 0f) - stripTopDp - Tuning.RailPitchDp)
                        .coerceAtLeast(0f)
                    val railBottomDp = ((ysDp.lastOrNull() ?: (metrics.heightDp + stripTopDp)) - stripTopDp +
                        Tuning.RailPitchDp)
                    val railHeightDp = (railBottomDp - railTopDp)
                        .coerceAtLeast(metrics.touchSizeDp(Tuning.MinTouchDp))
                    val railCustomActions = buildList {
                        if (railIndex > 0) {
                            add(
                                CustomAccessibilityAction("Previous section") {
                                    selectRail(railIndex - 1)
                                    true
                                },
                            )
                            add(
                                CustomAccessibilityAction("Open Favorites") {
                                    selectRail(0)
                                    true
                                },
                            )
                        }
                        if (railIndex < railLast) {
                            add(
                                CustomAccessibilityAction("Next section") {
                                    selectRail(railIndex + 1)
                                    true
                                },
                            )
                            add(
                                CustomAccessibilityAction("Open ${Tuning.LauncherSectionTitle}") {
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
                                contentDescription = "App rail"
                                stateDescription = "$railLabel, ${railIndex + 1} of $railCount"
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
                                onClick(label = "Select next section") {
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

                if (widgetsOpen) {
                    WidgetsPanel(
                        metrics = metrics,
                        pinnedWidgets = pinnedWidgets,
                        widgetHost = widgetHost,
                        onClose = { widgetsOpen = false },
                        modifier = Modifier.fillMaxSize(),
                        refreshRevision = widgetRevision,
                    )
                }

                WidgetSheet(
                    open = sheetOpen,
                    startPage = sheetStartPage,
                    screenHeightPx = screenHeightPx,
                    unitPx = unit,
                    metrics = metrics,
                    settings = settings,
                    allApps = allApps,
                    hiddenApps = hiddenAppList,
                    iconPacks = iconPacks,
                    iconVersion = iconVersion,
                    iconFor = iconFor,
                    previewTime = clock.time,
                    nowMillis = nowMillis,
                    system24Hour = system24Hour,
                    calendarAccessGranted = calendarAccessGranted,
                    weatherLocationGranted = weatherLocationGranted,
                    mediaAccessGranted = mediaAccessGranted,
                    calendarEvents = calendarEvents,
                    widgetProviders = widgetProviders,
                    pinnedWidgets = pinnedWidgets,
                    actions = actions,
                    onAppLongPress = { menuApp = it },
                    onDismissRequest = { sheetOpen = false },
                )

                menuApp?.let { app ->
                    val icon = remember(app.key, iconVersion) { iconFor(app.key) }
                    AppContextMenu(
                        app = app,
                        isFavorite = app.key in settings.favorites,
                        isRenamed = settings.renameOverrides.containsKey(app.key),
                        icon = icon,
                        metrics = metrics,
                        accent = accent,
                        onDismiss = { menuApp = null },
                        onToggleFavorite = { makeFavorite -> actions.onToggleFavorite(app, makeFavorite) },
                        onRename = { label -> actions.onRenameApp(app.key, label) },
                        onHide = { actions.onHideApp(app) },
                        onAppInfo = { actions.onAppInfo(app) },
                        onUninstall = { actions.onUninstall(app) },
                        onLaunchShortcut = { shortcutId -> actions.onLaunchShortcut(app, shortcutId) },
                        iconsMasked = iconsMasked,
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
                        nowMillis = nowMillis,
                        system24Hour = system24Hour,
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
                            onDismiss = { searchOpen = false },
                            onLaunchApp = { entry ->
                                searchOpen = false
                                actions.onLaunch(entry)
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
            }
        }
    }
}
