package dev.axyl.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.R
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.apps.IconPackInfo
import dev.axyl.launcher.calendar.CalendarEvent
import dev.axyl.launcher.data.LauncherSettings
import dev.axyl.launcher.widgets.PinnedWidgetInfo
import dev.axyl.launcher.widgets.WidgetProviderOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** In-sheet navigation state. Feature pages that belong to steps 4 and 5 are explicit stubs. */
enum class SheetPage {
    Main,
    Calendar,
    AddWidget,
    MoveWidget,
    EditFavorites,
    FolderEditor,
    HomeSettings,
    IconPack,
    HiddenApps,
    IconShape,
}

private class SheetAnimSlot {
    var job: Job? = null
}

private class SheetDragState {
    var movedSheet: Boolean = false
}

/**
 * Modal "Widget" settings sheet. Its top edge is the single source of truth for the 380 ms
 * decelerating open, 220 ms close, drag-to-peek/full/close, and synchronized 70% scrim.
 *
 * The sheet is a full-height surface translated downward. At rest in peek its top sits at
 * (1 - SheetPeekFraction) of the screen; dragging up expands it to the top, after which the
 * content scrolls under the pinned title.
 */
@Composable
fun WidgetSheet(
    open: Boolean,
    startPage: SheetPage,
    screenHeightPx: Float,
    unitPx: Float,
    metrics: HomeMetrics,
    settings: LauncherSettings,
    homeItems: List<HomeItemUi>,
    folderEditorId: String?,
    allApps: List<AppEntry>,
    hiddenApps: List<AppEntry>,
    iconPacks: List<IconPackInfo>,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    onOpenClockPicker: () -> Unit,
    calendarAccessGranted: Boolean,
    weatherLocationGranted: Boolean,
    mediaAccessGranted: Boolean,
    calendarEvents: List<CalendarEvent>,
    widgetProviders: List<WidgetProviderOption>,
    pinnedWidgets: List<PinnedWidgetInfo>,
    actions: HomeActions,
    onAppLongPress: (AppEntry) -> Unit,
    onRequestRenameFolder: (HomeItemUi.Folder) -> Unit,
    onRequestRemoveFolder: (HomeItemUi.Folder) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val anim = remember { SheetAnimSlot() }
    val drag = remember { SheetDragState() }
    val scrollState = rememberScrollState()
    val topPx = remember { mutableFloatStateOf(screenHeightPx) }
    val peekTopPx = remember(screenHeightPx) { SheetMath.peekTop(screenHeightPx) }
    val navBottomDp = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val landscape = metrics.landscape
    val landscapeBounds = if (landscape) {
        LandscapeLayout.sheetBounds(metrics.landscapeGeometry)
    } else {
        null
    }
    // Landscape rests as a centered, safe-height panel instead of a half-off-screen peek.
    val restTopPx = if (landscape) 0f else peekTopPx

    var mounted by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf(SheetPage.Main) }
    var activeFolderId by remember { mutableStateOf<String?>(null) }
    val editorFolder = remember(homeItems, activeFolderId) {
        activeFolderId?.let { id ->
            homeItems.filterIsInstance<HomeItemUi.Folder>().firstOrNull { it.id == id }
        }
    }

    LaunchedEffect(mounted, page, activeFolderId, editorFolder) {
        if (mounted && page == SheetPage.FolderEditor && editorFolder == null) {
            activeFolderId = null
            if (open) onDismissRequest()
        }
    }

    fun animateTopTo(target: Float, durationMs: Int, easing: androidx.compose.animation.core.Easing) {
        anim.job?.cancel()
        anim.job = launchSheetAnimation(
            scope = scope,
            topPx = topPx,
            target = target,
            durationMs = durationMs,
            easing = easing,
        )
    }

    LaunchedEffect(open, screenHeightPx, landscape, metrics.widthDp, metrics.heightDp) {
        if (open) {
            if (!mounted) {
                mounted = true
                page = startPage
                activeFolderId = if (startPage == SheetPage.FolderEditor) folderEditorId else null
                topPx.floatValue = screenHeightPx
                scrollState.scrollTo(0)
            }
            animateTopTo(restTopPx, Tuning.DurationSheetOpenMs, Tuning.SheetOpenEasing)
        } else if (mounted) {
            anim.job?.cancel()
            val job = scope.launch {
                animate(
                    initialValue = topPx.floatValue,
                    targetValue = screenHeightPx,
                    animationSpec = tween(
                        durationMillis = Tuning.DurationSheetCloseMs,
                        easing = Tuning.SheetCloseEasing,
                    ),
                ) { value, _ -> topPx.floatValue = value }
                topPx.floatValue = screenHeightPx
                page = SheetPage.Main
                activeFolderId = null
                scrollState.scrollTo(0)
                mounted = false
            }
            anim.job = job
        }
    }

    if (!mounted) return

    fun openPage(target: SheetPage) {
        page = target
        scope.launch { scrollState.scrollTo(0) }
    }

    fun openFolderEditor(folder: HomeItemUi.Folder) {
        activeFolderId = folder.id
        openPage(SheetPage.FolderEditor)
    }

    fun parentPage(target: SheetPage): SheetPage = when (target) {
        SheetPage.IconPack, SheetPage.HiddenApps, SheetPage.IconShape -> SheetPage.HomeSettings
        SheetPage.FolderEditor -> SheetPage.EditFavorites
        else -> SheetPage.Main
    }

    fun goBack() {
        val parent = parentPage(page)
        if (parent == page) return
        page = parent
        scope.launch { scrollState.scrollTo(0) }
    }

    fun settle(velocityY: Float) {
        if (!open) return
        if (landscape) {
            val heightPx = (landscapeBounds?.height ?: metrics.heightDp) * unitPx
            val shouldDismiss = velocityY > 900f || topPx.floatValue > heightPx * 0.35f
            if (shouldDismiss) {
                onDismissRequest()
            } else {
                animateTopTo(0f, Tuning.DurationSheetSettleMs, Tuning.SheetSettleEasing)
            }
            return
        }
        when (
            SheetMath.settleTarget(
                topPx = topPx.floatValue,
                screenHeightPx = screenHeightPx,
                peekTopPx = peekTopPx,
                velocityYPxPerSec = velocityY,
                unitPxPerDp = unitPx,
            )
        ) {
            SheetTarget.Dismiss -> onDismissRequest()
            SheetTarget.Peek -> animateTopTo(
                peekTopPx,
                Tuning.DurationSheetSettleMs,
                Tuning.SheetCloseEasing,
            )
            SheetTarget.Full -> animateTopTo(
                0f,
                Tuning.DurationSheetSettleMs,
                Tuning.SheetSettleEasing,
            )
        }
    }

    val nestedConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput || !open || landscape) return Offset.Zero
            // Nested-scroll dy is positive for a downward finger drag, negative for upward.
            val dy = available.y
            val top = topPx.floatValue
            if (dy < 0f) {
                // Finger moving up: expand the sheet to full height before the list scrolls.
                if (top > 0f) {
                    val move = minOf(-dy, top)
                    anim.job?.cancel()
                    topPx.floatValue = top - move
                    drag.movedSheet = true
                    return Offset(0f, -move)
                }
            } else if (dy > 0f) {
                // Finger moving down: scroll the list to its top first, then move the sheet.
                if (scrollState.value == 0 && top < screenHeightPx) {
                    val move = minOf(dy, screenHeightPx - top)
                    anim.job?.cancel()
                    topPx.floatValue = top + move
                    drag.movedSheet = true
                    return Offset(0f, move)
                }
            }
            return Offset.Zero
        }
    }

    val pageTitle = sheetPageTitle(page, editorFolder?.name)
    AxylModalDialog(
        paneTitle = pageTitle,
        onDismissRequest = onDismissRequest,
        dismissOnBackPress = true,
    ) {
        BackHandler(enabled = page != SheetPage.Main) { goBack() }
        Box(Modifier.fillMaxSize()) {
        // Wallpaper/Home dim to 70% black, locked to the same progress as the sheet motion.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = SheetMath.dimProgress(screenHeightPx, peekTopPx, topPx.floatValue)
                }
                .background(Tuning.SheetScrim)
                .pointerInput(Unit) {
                    detectTapGestures { onDismissRequest() }
                },
        )

        val sheetShape = RoundedCornerShape(
            topStart = metrics.dp(Tuning.SheetTopCornerDp),
            topEnd = metrics.dp(Tuning.SheetTopCornerDp),
        )
        val sheetModifier = if (landscapeBounds != null) {
            Modifier
                .offset(
                    x = metrics.dp(landscapeBounds.left),
                    y = metrics.dp(landscapeBounds.top),
                )
                .width(metrics.dp(landscapeBounds.width))
                .height(metrics.dp(landscapeBounds.height))
        } else {
            Modifier.fillMaxSize()
        }
        Box(
            modifier = sheetModifier
                .graphicsLayer { translationY = topPx.floatValue }
                .clip(sheetShape)
                .background(Tuning.SheetBackground)
                .nestedScroll(nestedConnection)
                .pointerInput(screenHeightPx, peekTopPx, open, unitPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Final,
                        )
                        drag.movedSheet = false
                        // The sheet layer itself translates with the finger, so local positions stay
                        // nearly still during a drag; add the sheet translation back to track screen Y.
                        val tracker = VelocityTracker()
                        tracker.addPosition(
                            down.uptimeMillis,
                            Offset(down.position.x, down.position.y + topPx.floatValue),
                        )
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            tracker.addPosition(
                                change.uptimeMillis,
                                Offset(change.position.x, change.position.y + topPx.floatValue),
                            )
                            if (!change.pressed) break
                        }
                        val velocityY = tracker.calculateVelocity().y
                        if (drag.movedSheet) {
                            drag.movedSheet = false
                            settle(velocityY)
                        }
                    }
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(scrollState),
            ) {
                Spacer(
                    Modifier.height(
                        metrics.dp(
                            if (landscape) {
                                Tuning.LandscapeSheetContentTopDp
                            } else {
                                Tuning.SheetContentTopDp
                            },
                        ),
                    ),
                )
                when (page) {
                    SheetPage.Main -> MainPage(
                        metrics = metrics,
                        settings = settings,
                        weatherLocationGranted = weatherLocationGranted,
                        mediaAccessGranted = mediaAccessGranted,
                        actions = actions,
                        onOpenPage = ::openPage,
                        onOpenClockPicker = onOpenClockPicker,
                    )
                    SheetPage.Calendar -> CalendarPage(
                        metrics = metrics,
                        settings = settings,
                        actions = actions,
                        accessGranted = calendarAccessGranted,
                        events = calendarEvents,
                    )
                    SheetPage.EditFavorites -> FavoritesEditorPage(
                        metrics = metrics,
                        settings = settings,
                        homeItems = homeItems,
                        allApps = allApps,
                        iconVersion = iconVersion,
                        iconFor = iconFor,
                        actions = actions,
                        onAppLongPress = onAppLongPress,
                        onRequestRemoveFolder = onRequestRemoveFolder,
                        onFolderLongPress = { folder -> openFolderEditor(folder) },
                    )
                    SheetPage.FolderEditor -> {
                        val folder = editorFolder
                        if (folder != null) {
                            FolderEditorPage(
                                metrics = metrics,
                                settings = settings,
                                folder = folder,
                                allApps = allApps,
                                iconVersion = iconVersion,
                                iconFor = iconFor,
                                actions = actions,
                                onAppLongPress = onAppLongPress,
                                onRequestRenameFolder = onRequestRenameFolder,
                                onRequestRemoveFolder = onRequestRemoveFolder,
                            )
                        } else {
                            SettingsEmptyCard(
                                title = axylString(R.string.folder_unavailable),
                                body = axylString(R.string.folder_unavailable_body),
                                metrics = metrics,
                            )
                        }
                    }
                    SheetPage.HomeSettings -> HomeSettingsPage(
                        metrics = metrics,
                        settings = settings,
                        hiddenApps = hiddenApps,
                        iconPacks = iconPacks,
                        actions = actions,
                        onOpenIconPack = { openPage(SheetPage.IconPack) },
                        onOpenHiddenApps = {
                            actions.onRequestHiddenAppsAccess { openPage(SheetPage.HiddenApps) }
                        },
                        onOpenIconShape = { openPage(SheetPage.IconShape) },
                        onOpenWidgets = { openPage(SheetPage.Main) },
                    )
                    SheetPage.IconShape -> IconShapePage(
                        metrics = metrics,
                        settings = settings,
                        actions = actions,
                    )
                    SheetPage.IconPack -> IconPackPage(
                        metrics = metrics,
                        settings = settings,
                        iconPacks = iconPacks,
                        actions = actions,
                    )
                    SheetPage.HiddenApps -> HiddenAppsPage(
                        metrics = metrics,
                        settings = settings,
                        hiddenApps = hiddenApps,
                        iconVersion = iconVersion,
                        iconFor = iconFor,
                        actions = actions,
                    )
                    SheetPage.AddWidget -> AddWidgetPage(
                        metrics = metrics,
                        settings = settings,
                        providers = widgetProviders,
                        actions = actions,
                    )
                    SheetPage.MoveWidget -> MoveWidgetPage(
                        metrics = metrics,
                        settings = settings,
                        pinnedWidgets = pinnedWidgets,
                        actions = actions,
                    )
                }
                Spacer(
                    Modifier.height(
                        if (landscape) {
                            metrics.dp(Tuning.LandscapeSheetBottomPaddingDp)
                        } else {
                            metrics.dp(Tuning.SheetBottomPaddingDp) + navBottomDp
                        },
                    ),
                )
            }

            SheetHeader(
                page = page,
                title = pageTitle,
                metrics = metrics,
                onBack = ::goBack,
            )
        }
        }
    }
}

private fun launchSheetAnimation(
    scope: CoroutineScope,
    topPx: androidx.compose.runtime.MutableFloatState,
    target: Float,
    durationMs: Int,
    easing: androidx.compose.animation.core.Easing,
): Job = scope.launch {
    animate(
        initialValue = topPx.floatValue,
        targetValue = target,
        animationSpec = tween(durationMillis = durationMs, easing = easing),
    ) { value, _ -> topPx.floatValue = value }
    topPx.floatValue = target
}

@Composable
private fun SheetHeader(
    page: SheetPage,
    title: String,
    metrics: HomeMetrics,
    onBack: () -> Unit,
) {
    val headerHeightDp = if (metrics.landscape) {
        Tuning.LandscapeSheetHeaderHeightDp
    } else {
        Tuning.SheetContentTopDp
    }
    val titleTopDp = if (metrics.landscape) {
        Tuning.LandscapeSheetTitleTopDp
    } else {
        Tuning.SheetTitleTopDp
    }
    val backTopDp = if (metrics.landscape) {
        Tuning.LandscapeSheetBackTouchTopDp
    } else {
        Tuning.SheetBackTouchTopDp
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(metrics.dp(headerHeightDp))
            .background(Tuning.SheetBackground),
    ) {
        Text(
            text = title,
            style = sheetTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.SheetTitleFontSizeSp,
                lineHeightSp = Tuning.SheetTitleLineHeightSp,
                weight = FontWeight.Bold,
                color = axylPrimaryText,
            ),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.offset(
                x = metrics.dp(
                    if (page == SheetPage.Main) Tuning.SheetTitleLeftDp else Tuning.SheetBackTitleLeftDp,
                ),
                y = metrics.dp(titleTopDp),
            ),
        )
        if (page != SheetPage.Main) {
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .offset(
                        x = metrics.dp(Tuning.SheetBackTouchLeftDp),
                        y = metrics.dp(backTopDp),
                    )
                    .size(metrics.dp(metrics.touchSizeDp(Tuning.SheetBackTouchSizeDp)))
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = axylString(R.string.back_to_widget),
                    ) { onBack() },
                contentAlignment = Alignment.Center,
            ) {
                BackGlyph(
                    modifier = Modifier.size(metrics.dp(Tuning.SheetBackIconSizeDp)),
                    color = axylPrimaryText,
                )
            }
        }
    }
}

@Composable
private fun sheetPageTitle(page: SheetPage, folderName: String? = null): String = when (page) {
    SheetPage.Main -> axylString(R.string.widget)
    SheetPage.Calendar -> axylString(R.string.widget_sheet_calendar)
    SheetPage.AddWidget -> axylString(R.string.widget_sheet_add)
    SheetPage.MoveWidget -> axylString(R.string.widget_sheet_move)
    SheetPage.EditFavorites -> axylString(R.string.widget_sheet_edit_home)
    SheetPage.FolderEditor -> folderName ?: axylString(R.string.edit_folder)
    SheetPage.HomeSettings -> axylString(R.string.widget_sheet_home_settings)
    SheetPage.IconPack -> axylString(R.string.widget_sheet_icon_pack)
    SheetPage.HiddenApps -> axylString(R.string.widget_sheet_hidden_apps)
    SheetPage.IconShape -> axylString(R.string.widget_sheet_icon_shape)
}

@Composable
private fun MainPage(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    weatherLocationGranted: Boolean,
    mediaAccessGranted: Boolean,
    actions: HomeActions,
    onOpenPage: (SheetPage) -> Unit,
    onOpenClockPicker: () -> Unit,
) {
    if (metrics.landscape) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = metrics.dp(Tuning.LandscapeSheetSideMarginDp)),
        ) {
            Column(Modifier.weight(1f)) {
                MainPrimaryCards(
                    metrics = metrics,
                    settings = settings,
                    weatherLocationGranted = weatherLocationGranted,
                    actions = actions,
                    onOpenPage = onOpenPage,
                    onOpenClockPicker = onOpenClockPicker,
                )
            }
            Spacer(Modifier.width(metrics.dp(12f)))
            Column(Modifier.weight(1f)) {
                MainSecondaryCards(
                    metrics = metrics,
                    settings = settings,
                    mediaAccessGranted = mediaAccessGranted,
                    actions = actions,
                    onOpenPage = onOpenPage,
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = metrics.dp(Tuning.SheetSideMarginDp)),
        ) {
            MainPrimaryCards(
                metrics = metrics,
                settings = settings,
                weatherLocationGranted = weatherLocationGranted,
                actions = actions,
                onOpenPage = onOpenPage,
                onOpenClockPicker = onOpenClockPicker,
            )
            MainSecondaryCards(
                metrics = metrics,
                settings = settings,
                mediaAccessGranted = mediaAccessGranted,
                actions = actions,
                onOpenPage = onOpenPage,
            )
        }
    }
}

@Composable
private fun MainPrimaryCards(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    weatherLocationGranted: Boolean,
    actions: HomeActions,
    onOpenPage: (SheetPage) -> Unit,
    onOpenClockPicker: () -> Unit,
) {
    val accent = Color(settings.accentColorArgb)
    val calendarSubtitle = if (settings.calendarShowEvents) axylString(R.string.show_upcoming_events) else axylString(R.string.calendar_subtitle_off)
    SheetChevronRow(
        title = axylString(R.string.widget_sheet_clock_style),
        metrics = metrics,
        icon = { ClockGlyph(Modifier.fillMaxSize(), axylPrimaryText) },
        onClick = onOpenClockPicker,
    )
    CardSpacer(metrics)
    SheetChevronRow(
        title = axylString(R.string.widget_sheet_calendar),
        subtitle = calendarSubtitle,
        metrics = metrics,
        icon = { CalendarGlyph(Modifier.fillMaxSize(), axylPrimaryText, metrics.sp(Tuning.SheetCalendarNumberFontSizeSp), metrics.fontFamily) },
        onClick = { onOpenPage(SheetPage.Calendar) },
    )
    CardSpacer(metrics)
    SheetToggleRow(
        title = axylString(R.string.widget_sheet_weather),
        subtitle = axylString(R.string.weather_subtitle),
        metrics = metrics,
        checked = settings.weatherEnabled,
        onCheckedChange = actions.onWeatherEnabledChange,
        accent = accent,
        icon = { WeatherGlyph(Modifier.fillMaxSize(), axylPrimaryText) },
    )
    if (settings.weatherEnabled) {
        CardSpacer(metrics)
        WeatherUnitCard(metrics = metrics, settings = settings, actions = actions)
        if (!weatherLocationGranted) {
            CardSpacer(metrics)
            SettingsAccessCard(
                title = axylString(R.string.location_access_needed),
                body = axylString(R.string.location_access_home_body),
                buttonLabel = axylString(R.string.allow_location),
                metrics = metrics,
                accent = accent,
                onClick = actions.onRequestLocationPermission,
            )
        }
    }
    CardSpacer(metrics)
    SheetChevronRow(
        title = axylString(R.string.widget_sheet_add),
        metrics = metrics,
        icon = { WidgetGlyph(Modifier.fillMaxSize(), axylPrimaryText) },
        onClick = { onOpenPage(SheetPage.AddWidget) },
    )
    CardSpacer(metrics)
    SheetChevronRow(
        title = axylString(R.string.widget_sheet_move),
        metrics = metrics,
        icon = { MoveGlyph(Modifier.fillMaxSize(), axylPrimaryText) },
        onClick = { onOpenPage(SheetPage.MoveWidget) },
    )
    CardSpacer(metrics)
}

@Composable
private fun MainSecondaryCards(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    mediaAccessGranted: Boolean,
    actions: HomeActions,
    onOpenPage: (SheetPage) -> Unit,
) {
    val accent = Color(settings.accentColorArgb)
    SheetToggleRow(
        title = axylString(R.string.show_media_player),
        subtitle = axylString(R.string.while_playing_music),
        metrics = metrics,
        checked = settings.mediaPlayerEnabled,
        onCheckedChange = actions.onMediaPlayerEnabledChange,
        accent = accent,
        icon = { PlayGlyph(Modifier.fillMaxSize(), axylPrimaryText) },
    )
    CardSpacer(metrics)
    SheetToggleRow(
        title = axylString(R.string.show_notification_dots),
        subtitle = axylString(R.string.notification_dots_subtitle),
        metrics = metrics,
        checked = settings.showNotificationDots,
        onCheckedChange = actions.onShowNotificationDotsChange,
        accent = accent,
        icon = { BellGlyph(Modifier.fillMaxSize(), axylPrimaryText) },
    )
    if ((settings.mediaPlayerEnabled || settings.showNotificationDots) && !mediaAccessGranted) {
        CardSpacer(metrics)
        SettingsAccessCard(
            title = axylString(R.string.notification_access_needed),
            body = axylString(R.string.notification_access_body),
            buttonLabel = axylString(R.string.allow_access),
            metrics = metrics,
            accent = accent,
            onClick = actions.onRequestNotificationAccess,
        )
    }
    CardSpacer(metrics)
    SheetToggleRow(
        title = axylString(R.string.show_battery_percentage),
        subtitle = null,
        metrics = metrics,
        checked = settings.batteryPercentageEnabled,
        onCheckedChange = actions.onBatteryPercentageChange,
        accent = accent,
        icon = { BatteryGlyph(Modifier.fillMaxSize(), axylPrimaryText) },
    )

    Spacer(Modifier.height(metrics.dp(Tuning.SheetGroupGapDp)))

    SheetChevronRow(
        title = axylString(R.string.widget_sheet_edit_home),
        metrics = metrics,
        icon = { StarOutlineGlyph(Modifier.fillMaxSize(), axylPrimaryText) },
        onClick = { onOpenPage(SheetPage.EditFavorites) },
    )
    CardSpacer(metrics)
    SheetChevronRow(
        title = axylString(R.string.widget_sheet_home_settings),
        metrics = metrics,
        icon = { SlidersGlyph(Modifier.fillMaxSize(), axylPrimaryText) },
        onClick = { onOpenPage(SheetPage.HomeSettings) },
    )
}

@Composable
private fun CardSpacer(metrics: HomeMetrics) {
    Spacer(Modifier.height(metrics.dp(Tuning.SheetCardGapDp)))
}

@Composable
private fun SheetChevronRow(
    title: String,
    metrics: HomeMetrics,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val startPad = if (metrics.landscape) Tuning.LandscapeSheetRowStartPaddingDp else Tuning.SheetRowStartPaddingDp
    val endPad = if (metrics.landscape) Tuning.LandscapeSheetRowEndPaddingDp else Tuning.SheetRowEndPaddingDp
    val iconGap = if (metrics.landscape) Tuning.LandscapeSheetIconTextGapDp else Tuning.SheetIconTextGapDp
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = metrics.dp(metrics.touchSizeDp(Tuning.SheetRowMinHeightDp)))
            .clip(RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp)))
            .background(Tuning.SheetCard)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
            ) { onClick() }
            .padding(
                start = metrics.dp(startPad),
                end = metrics.dp(endPad),
                top = metrics.dp(Tuning.SheetRowVerticalPaddingDp),
                bottom = metrics.dp(Tuning.SheetRowVerticalPaddingDp),
            ),
    ) {
        SheetIconSlot(metrics, icon)
        Spacer(Modifier.width(metrics.dp(iconGap)))
        if (metrics.landscape) {
            SheetRowText(title, subtitle, metrics, Modifier.weight(1f))
        } else {
            SheetRowText(title, subtitle, metrics, Modifier.width(metrics.dp(Tuning.SheetTextColumnWidthDp)))
            Spacer(Modifier.weight(1f))
        }
        ChevronGlyph(
            expanded = false,
            modifier = Modifier.size(metrics.dp(Tuning.SheetChevronSizeDp)),
            color = axylPrimaryText,
        )
    }
}

@Composable
internal fun SheetToggleRow(
    title: String,
    subtitle: String?,
    metrics: HomeMetrics,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: @Composable () -> Unit,
    accent: Color = Tuning.SheetSwitchTrackOn,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val startPad = if (metrics.landscape) Tuning.LandscapeSheetRowStartPaddingDp else Tuning.SheetRowStartPaddingDp
    val endPad = if (metrics.landscape) Tuning.LandscapeSheetRowEndPaddingDp else Tuning.SheetRowEndPaddingDp
    val iconGap = if (metrics.landscape) Tuning.LandscapeSheetIconTextGapDp else Tuning.SheetIconTextGapDp
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = metrics.dp(metrics.touchSizeDp(Tuning.SheetRowMinHeightDp)))
            .clip(RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp)))
            .background(Tuning.SheetCard)
            .toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(
                start = metrics.dp(startPad),
                end = metrics.dp(endPad),
                top = metrics.dp(Tuning.SheetRowVerticalPaddingDp),
                bottom = metrics.dp(Tuning.SheetRowVerticalPaddingDp),
            ),
    ) {
        SheetIconSlot(metrics, icon)
        Spacer(Modifier.width(metrics.dp(iconGap)))
        if (metrics.landscape) {
            SheetRowText(title, subtitle, metrics, Modifier.weight(1f))
        } else {
            SheetRowText(title, subtitle, metrics, Modifier.width(metrics.dp(Tuning.SheetTextColumnWidthDp)))
            Spacer(Modifier.weight(1f))
        }
        AxylSwitch(checked = checked, metrics = metrics, accent = accent)
    }
}

@Composable
private fun SheetIconSlot(metrics: HomeMetrics, icon: @Composable () -> Unit) {
    Box(
        modifier = Modifier.size(metrics.dp(Tuning.SheetIconSizeDp)),
        contentAlignment = Alignment.Center,
    ) { icon() }
}

@Composable
private fun SheetRowText(
    title: String,
    subtitle: String?,
    metrics: HomeMetrics,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            text = title,
            style = sheetTextStyle(
                metrics = metrics,
                fontSizeSp = if (metrics.landscape) {
                    Tuning.LandscapeSheetRowTitleFontSizeSp
                } else {
                    Tuning.SheetRowTitleFontSizeSp
                },
                lineHeightSp = Tuning.SheetRowTitleLineHeightSp,
                weight = FontWeight.SemiBold,
                color = axylPrimaryText,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Spacer(Modifier.height(metrics.dp(Tuning.SheetRowSubtitleGapDp)))
            Text(
                text = subtitle,
                style = sheetTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetRowSubtitleFontSizeSp,
                    lineHeightSp = Tuning.SheetRowSubtitleLineHeightSp,
                    weight = FontWeight.Normal,
                    color = axylSecondaryText,
                ),
                modifier = if (metrics.landscape) {
                    Modifier
                } else {
                    Modifier.width(metrics.dp(Tuning.SheetSubtitleWidthDp))
                },
            )
        }
    }
}

@Composable
internal fun AxylSwitch(
    checked: Boolean,
    metrics: HomeMetrics,
    accent: Color = Tuning.SheetSwitchTrackOn,
) {
    val fraction by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(
            durationMillis = Tuning.DurationSheetSwitchMs,
            easing = Tuning.SheetSettleEasing,
        ),
        label = "sheetSwitch",
    )
    val trackColor = lerp(Tuning.SheetSwitchTrackOff, accent, fraction)
    val thumbColor = lerp(Tuning.SheetSwitchThumbOff, Tuning.SheetSwitchThumbOn, fraction)
    val width = metrics.dp(Tuning.SheetSwitchWidthDp)
    val height = metrics.dp(Tuning.SheetSwitchHeightDp)
    val inset = metrics.dp(Tuning.SheetSwitchThumbInsetDp)
    val thumb = metrics.dp(Tuning.SheetSwitchThumbSizeDp)
    Box(
        modifier = Modifier
            .size(width, height)
            .clip(RoundedCornerShape(percent = 50))
            .background(trackColor),
    ) {
        Box(
            modifier = Modifier
                .offset(x = inset + (width - thumb - inset * 2) * fraction, y = inset)
                .size(thumb)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

private fun sheetTextStyle(
    metrics: HomeMetrics,
    fontSizeSp: Float,
    lineHeightSp: Float,
    weight: FontWeight,
    color: Color,
): TextStyle = TextStyle(
    color = color,
    fontFamily = metrics.fontFamily,
    fontSize = metrics.sp(fontSizeSp),
    fontWeight = weight,
    lineHeight = metrics.sp(lineHeightSp),
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    ),
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)
