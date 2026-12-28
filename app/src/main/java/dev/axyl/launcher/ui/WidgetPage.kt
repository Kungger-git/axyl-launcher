package dev.axyl.launcher.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.axyl.launcher.R
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.widgets.PinnedWidgetInfo
import dev.axyl.launcher.widgets.WidgetHostManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Page 0 is Home and page 1 is the widget page beside it. */
@Stable
class HomePagerState {
    var page by mutableIntStateOf(HomePagerMath.HOME)
    var progress by mutableFloatStateOf(0f)
    var dragging by mutableStateOf(false)
    internal var settleJob: Job? = null

    fun snapHome() {
        settleJob?.cancel()
        settleJob = null
        dragging = false
        page = HomePagerMath.HOME
        progress = 0f
    }
}

internal fun settleHomePager(
    state: HomePagerState,
    targetPage: Int,
    reducedMotion: Boolean,
    scope: CoroutineScope,
) {
    state.settleJob?.cancel()
    state.settleJob = null
    state.dragging = false
    state.page = targetPage
    val target = targetPage.toFloat()
    val start = state.progress
    if (reducedMotion || start == target) {
        state.progress = target
        return
    }
    state.settleJob = scope.launch {
        animate(
            initialValue = start,
            targetValue = target,
            animationSpec = tween(
                durationMillis = Tuning.DurationWidgetPageSettleMs,
                easing = Tuning.WidgetPageSettleEasing,
            ),
        ) { value, _ -> state.progress = value }
        state.progress = target
    }
}

/**
 * Window-space bounds of interactive surfaces that must not start a widget-page swipe or the
 * widget-page background long press (the media card and hosted widget slots).
 */
internal class WidgetPageExclusions {
    var mediaCardBounds: Rect? = null
    private val slotBounds = HashMap<Int, Rect>()

    fun setSlotBounds(id: Int, bounds: Rect?) {
        if (bounds == null) slotBounds.remove(id) else slotBounds[id] = bounds
    }

    fun isExcluded(windowPoint: Offset): Boolean {
        if (mediaCardBounds?.contains(windowPoint) == true) return true
        for (bounds in slotBounds.values) {
            if (bounds.contains(windowPoint)) return true
        }
        return false
    }
}

internal class WindowOriginHolder {
    var value: Offset = Offset.Zero
}

@Composable
internal fun Modifier.trackMediaCardExclusion(exclusions: WidgetPageExclusions): Modifier {
    DisposableEffect(exclusions) {
        onDispose { exclusions.mediaCardBounds = null }
    }
    return onGloballyPositioned { exclusions.mediaCardBounds = it.boundsInWindow() }
}

@Composable
private fun Modifier.trackWidgetSlotExclusion(id: Int, exclusions: WidgetPageExclusions): Modifier {
    DisposableEffect(exclusions, id) {
        onDispose { exclusions.setSlotBounds(id, null) }
    }
    return onGloballyPositioned { exclusions.setSlotBounds(id, it.boundsInWindow()) }
}

/**
 * Horizontal pager gesture: drag towards the widget page to reveal it, drag back towards Home
 * to dismiss it. It observes unconsumed movement on the Main pass so vertical scroll and child
 * taps keep priority; excluded surfaces (rail is a higher sibling, media card/widgets tracked in
 * [exclusions]) never start a page swipe. On the widget page, a hold on empty background opens
 * Move Widget.
 */
@Composable
internal fun rememberHomePagerGestures(
    enabled: Boolean,
    state: HomePagerState,
    pageWidthPx: Float,
    mirrored: Boolean,
    reducedMotion: Boolean,
    exclusions: WidgetPageExclusions,
    origin: WindowOriginHolder,
    onLongPressBackground: () -> Unit,
    scope: CoroutineScope,
): Modifier {
    val currentOnLongPress by rememberUpdatedState(onLongPressBackground)
    val currentReducedMotion by rememberUpdatedState(reducedMotion)
    if (!enabled) return Modifier
    return Modifier.pointerInput(state, pageWidthPx, mirrored, exclusions, origin, scope) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val start = down.position
            val startWindow = origin.value + start
            val startExcluded = exclusions.isExcluded(startWindow)
            val tracker = VelocityTracker().apply {
                addPosition(down.uptimeMillis, down.position)
            }
            var totalDx = 0f
            var totalDy = 0f
            var dragging = false
            var startProgress = state.progress
            var longPressFired = false
            var moved = false
            var cancelled = false
            var released = false
            val longPressCandidate = state.page == HomePagerMath.WIDGETS &&
                state.progress >= 1f - 0.001f &&
                !startExcluded
            val longPressJob = if (longPressCandidate) {
                scope.launch {
                    delay(viewConfiguration.longPressTimeoutMillis.toLong())
                    if (!dragging && !moved && !longPressFired && !cancelled) {
                        longPressFired = true
                        currentOnLongPress()
                    }
                }
            } else {
                null
            }

            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null) {
                        cancelled = true
                        break
                    }
                    if (!change.pressed) {
                        released = true
                        if (dragging) {
                            change.consume()
                            val vx = tracker.calculateVelocity().x
                            state.dragging = false
                            val target = HomePagerMath.settleTarget(
                                progress = state.progress,
                                velocityXPxPerSec = vx,
                                pageWidthPx = pageWidthPx,
                                mirrored = mirrored,
                            )
                            settleHomePager(state, target, currentReducedMotion, scope)
                        }
                        break
                    }
                    val delta = change.position - change.previousPosition
                    totalDx += delta.x
                    totalDy += delta.y
                    tracker.addPosition(change.uptimeMillis, change.position)
                    if (!dragging) {
                        if ((change.position - start).getDistance() > viewConfiguration.touchSlop) {
                            moved = true
                            longPressJob?.cancel()
                        }
                        if (!longPressFired && !startExcluded && !change.isConsumed &&
                            HomePagerMath.canStartDrag(
                                fromPage = state.page,
                                totalDxPx = totalDx,
                                totalDyPx = totalDy,
                                slopPx = viewConfiguration.touchSlop,
                                mirrored = mirrored,
                            )
                        ) {
                            dragging = true
                            moved = true
                            longPressJob?.cancel()
                            state.settleJob?.cancel()
                            state.settleJob = null
                            state.dragging = true
                            startProgress = state.progress
                            change.consume()
                        }
                    }
                    if (dragging) {
                        state.progress = HomePagerMath.progressFromDrag(
                            startProgress = startProgress,
                            totalDxPx = totalDx,
                            pageWidthPx = pageWidthPx,
                            mirrored = mirrored,
                        )
                        if (!change.isConsumed) change.consume()
                    } else if (longPressFired && !change.isConsumed) {
                        change.consume()
                    }
                }
            } finally {
                longPressJob?.cancel()
                if (dragging && !released) {
                    state.dragging = false
                    val target = HomePagerMath.settleTarget(
                        progress = state.progress,
                        velocityXPxPerSec = 0f,
                        pageWidthPx = pageWidthPx,
                        mirrored = mirrored,
                    )
                    settleHomePager(state, target, currentReducedMotion, scope)
                }
            }
        }
    }
}

/** Chrome-free scrolling stack of hosted AppWidgetHostViews on the page beside Home. */
@Composable
internal fun WidgetPage(
    metrics: HomeMetrics,
    pinnedWidgets: List<PinnedWidgetInfo>,
    widgetHost: WidgetHostManager,
    refreshRevision: Int,
    exclusions: WidgetPageExclusions,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
) {
    val padding = remember(metrics.widthDp, metrics.heightDp, metrics.insets, metrics.scale) {
        WidgetPageLayout.contentPadding(
            widthDp = metrics.widthDp,
            heightDp = metrics.heightDp,
            insets = metrics.insets,
            scale = metrics.scale,
        )
    }
    val contentWidthDp = remember(metrics.widthDp, metrics.insets, metrics.scale) {
        WidgetPageLayout.contentWidthDp(metrics.widthDp, metrics.insets, metrics.scale)
    }
    val compactSizeDp = remember(contentWidthDp, metrics.scale) {
        WidgetPageLayout.slotWidthDp(
            compact = true,
            contentWidthDp = contentWidthDp,
            scale = metrics.scale,
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = padding.leftDp.dp,
                top = padding.topDp.dp,
                end = padding.rightDp.dp,
                bottom = padding.bottomDp.dp,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(metrics.dp(Tuning.WidgetPageItemGapDp)),
        ) {
            pinnedWidgets.forEach { widget ->
                key(widget.id) {
                    PinnedWidgetSlot(
                        widget = widget,
                        metrics = metrics,
                        widgetHost = widgetHost,
                        refreshRevision = refreshRevision,
                        exclusions = exclusions,
                        modifier = if (widget.compact) {
                            Modifier.size(compactSizeDp.dp)
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .height(metrics.dp(widget.minHeightDp.toFloat()))
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PinnedWidgetSlot(
    widget: PinnedWidgetInfo,
    metrics: HomeMetrics,
    widgetHost: WidgetHostManager,
    refreshRevision: Int,
    exclusions: WidgetPageExclusions,
    modifier: Modifier = Modifier,
) {
    val view = remember(widget.id, widget.available, refreshRevision) {
        if (widget.available) widgetHost.createView(widget.id) else null
    }
    if (view != null) {
        AndroidView(
            factory = { view },
            modifier = modifier
                .trackWidgetSlotExclusion(widget.id, exclusions)
                .clip(RoundedCornerShape(metrics.dp(Tuning.WidgetSlotCornerDp))),
        )
    } else {
        Column(
            modifier = modifier
                .trackWidgetSlotExclusion(widget.id, exclusions)
                .clip(RoundedCornerShape(metrics.dp(Tuning.WidgetRowCornerDp)))
                .background(Tuning.SheetCard)
                .padding(metrics.dp(Tuning.WidgetPlaceholderPaddingDp)),
        ) {
            Text(
                text = widget.label,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                    weight = FontWeight.SemiBold,
                    color = axylPrimaryText,
                    lineHeightSp = Tuning.SheetRowTitleLineHeightSp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(metrics.dp(4f)))
            Text(
                text = widget.subtitle,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetNoteFontSizeSp,
                    weight = FontWeight.Normal,
                    color = axylSecondaryText,
                    lineHeightSp = Tuning.SheetNoteLineHeightSp,
                ),
            )
        }
    }
}

/** Two-dot Ember-glass page indicator; visible while swiping and on the widget page. */
@Composable
internal fun WidgetPageIndicator(
    metrics: HomeMetrics,
    accent: Color,
    activePage: Int,
    mirrored: Boolean,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(Tuning.WidgetIndicatorFadeMs),
        label = "widgetPageIndicator",
    )
    if (alpha <= 0.001f) return
    val activeDot = HomePagerMath.activeDotIndex(mirrored, activePage)
    val pageDescription = axylString(
        if (activePage == HomePagerMath.WIDGETS) R.string.widget_page else R.string.home_page,
    )
    Row(
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .clip(RoundedCornerShape(percent = 50))
            .background(Tuning.WidgetIndicatorBackground)
            .padding(
                horizontal = metrics.dp(Tuning.WidgetIndicatorPaddingHorizontalDp),
                vertical = metrics.dp(Tuning.WidgetIndicatorPaddingVerticalDp),
            )
            .semantics(mergeDescendants = true) {
                contentDescription = pageDescription
            },
        horizontalArrangement = Arrangement.spacedBy(metrics.dp(Tuning.WidgetIndicatorDotGapDp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(2) { index ->
            Box(
                modifier = Modifier
                    .size(metrics.dp(Tuning.WidgetIndicatorDotDp))
                    .clip(CircleShape)
                    .background(if (index == activeDot) accent else Tuning.WidgetIndicatorInactive),
            )
        }
    }
}
