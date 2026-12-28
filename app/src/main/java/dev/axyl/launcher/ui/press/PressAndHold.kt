package dev.axyl.launcher.ui.press

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Per-row animation state for the press interaction. All values are read only inside
 * graphicsLayer/draw lambdas, so per-frame animation never triggers recomposition.
 */
@Stable
class PressRowState internal constructor() {
    internal val pillBloom = Animatable(0f)
    internal val pillAlpha = Animatable(0f)
    internal val pressScale = Animatable(1f)
    internal val nudge = Animatable(0f)
    internal val holdProgress = Animatable(0f)
    internal val touchX = mutableFloatStateOf(0f)
    internal var reducedMode: Boolean = false
    private var generation: Int = 0

    /** Row content scale (0.97 while pressed). */
    val scale: Float
        get() = pressScale.value

    /** 0..1 progress of the 6 dp nudge. */
    val nudgeFraction: Float
        get() = nudge.value

    /** Slight icon shrink during hold progress (1.0 in reduced-motion mode). */
    val iconScale: Float
        get() = PressMath.iconScale(holdProgress.value, reducedMode)

    /** Pill alpha including the hold-progress deepening. */
    val pillDrawAlpha: Float
        get() = PressMath.pillAlpha(pillAlpha.value, holdProgress.value, reducedMode)

    internal fun pressIn(scope: CoroutineScope, reduced: Boolean) {
        generation += 1
        reducedMode = reduced
        scope.launch { holdProgress.snapTo(0f) }
        if (reduced) {
            scope.launch {
                pillBloom.snapTo(1f)
                pressScale.snapTo(1f)
                nudge.snapTo(0f)
            }
            scope.launch { pillAlpha.animateTo(1f, PressMotionSpec.reducedFadeSpec()) }
        } else {
            scope.launch { pillAlpha.animateTo(1f, PressMotionSpec.pillBloomSpring()) }
            scope.launch { pillBloom.animateTo(1f, PressMotionSpec.pillBloomSpring()) }
            scope.launch { pressScale.animateTo(PressMotionSpec.RowPressedScale, PressMotionSpec.rowPressSpring()) }
            scope.launch { nudge.animateTo(1f, PressMotionSpec.rowPressSpring()) }
        }
    }

    internal fun startHoldProgress(scope: CoroutineScope, thresholdMs: Long): Job = scope.launch {
        val startMs = PressMotionSpec.HoldProgressStartMs.coerceAtMost(thresholdMs.coerceAtLeast(0L))
        if (startMs > 0L) delay(startMs)
        holdProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = (thresholdMs - startMs).coerceAtLeast(1L).toInt(),
                easing = LinearEasing,
            ),
        )
    }

    internal fun holdReachedThreshold(scope: CoroutineScope) {
        scope.launch { holdProgress.snapTo(1f) }
    }

    internal fun releaseTap(scope: CoroutineScope, reduced: Boolean, pillFadeDelayMs: Long) {
        val gen = ++generation
        scope.launch {
            pressScale.animateTo(1f, PressMotionSpec.rowReleaseSpring())
            nudge.animateTo(0f, PressMotionSpec.rowReleaseSpring())
            holdProgress.animateTo(0f, PressMotionSpec.holdReleaseSpring())
        }
        scope.launch {
            if (pillFadeDelayMs > 0) delay(pillFadeDelayMs)
            if (gen == generation) fadePill(reduced)
        }
    }

    internal fun cancelVisuals(scope: CoroutineScope, reduced: Boolean) {
        generation += 1
        scope.launch {
            pressScale.animateTo(1f, PressMotionSpec.rowReleaseSpring())
            nudge.animateTo(0f, PressMotionSpec.rowReleaseSpring())
            holdProgress.animateTo(0f, PressMotionSpec.holdReleaseSpring())
        }
        scope.launch { fadePill(reduced) }
    }

    /** Originating gesture finished while the sheet stays open: keep the pill visible. */
    internal fun releaseHeldFinger(scope: CoroutineScope) {
        scope.launch {
            pressScale.animateTo(1f, PressMotionSpec.rowReleaseSpring())
            nudge.animateTo(0f, PressMotionSpec.rowReleaseSpring())
        }
    }

    /** Sheet dismissal began: the held pill and icon shrink fade away with the sheet. */
    internal fun dissolveForSheet(scope: CoroutineScope, reduced: Boolean) {
        generation += 1
        scope.launch {
            pressScale.animateTo(1f, PressMotionSpec.rowReleaseSpring())
            nudge.animateTo(0f, PressMotionSpec.rowReleaseSpring())
            holdProgress.animateTo(0f, PressMotionSpec.holdReleaseSpring())
        }
        scope.launch { fadePill(reduced) }
    }

    private suspend fun fadePill(reduced: Boolean) {
        if (reduced) {
            pillBloom.snapTo(1f)
            pillAlpha.animateTo(0f, PressMotionSpec.reducedFadeSpec())
            pillAlpha.snapTo(0f)
        } else {
            coroutineScope {
                launch {
                    pillBloom.animateTo(0f, PressMotionSpec.pillExitSpring())
                    pillBloom.snapTo(0f)
                }
                launch {
                    pillAlpha.animateTo(0f, PressMotionSpec.pillExitSpring())
                    pillAlpha.snapTo(0f)
                }
            }
        }
    }
}

@Composable
fun rememberPressRowState(): PressRowState = remember { PressRowState() }

/**
 * Adds the full tap / press-and-hold interaction to a row:
 *
 *  - light per-row press scale (stiff spring) and 6 dp nudge,
 *  - a 50 dp highlight pill drawn behind the row that blooms from the touch x (60% -> 100%),
 *  - hold progress from 120 ms to the system long-press timeout that deepens the pill and shrinks
 *    the icon,
 *  - light tick on tap, stronger confirm at the long-press threshold, nothing on cancel,
 *  - touch-slop cancel before the threshold so scrolling never launches or opens the sheet,
 *  - quick taps keep the pill visible for >= 100 ms and launch at max(release, down + 100 ms),
 *  - after the threshold the sheet opens and the originating gesture is consumed until all
 *    pointers are up, so it never highlights, activates or dismisses anything in the sheet,
 *  - launches are guarded so rapid taps cannot start two apps,
 *  - reduced motion replaces geometry springs with a single short fade.
 *
 * [onTap] and [onLongPress] receive a [PressAnchor] with the row's window bounds so callers can
 * build ActivityOptions from the exact row rectangle. Pass a null [onTap] for rows that only
 * need the shared long-press gesture (like the Home editors). The modifier is independent of any
 * demo screen; [PressActionSheetHost] consumes the same [controller].
 */
@Composable
fun Modifier.pressAndHold(
    key: Any,
    controller: PressSheetController,
    onTap: ((PressAnchor) -> Unit)? = null,
    onLongPress: (PressAnchor) -> Unit,
    state: PressRowState = rememberPressRowState(),
    enabled: Boolean = true,
    reducedMotion: Boolean = LocalReducedMotion.current,
    nudgeDirection: Float = 1f,
    onClickLabel: String? = null,
    onLongClickLabel: String? = null,
    accent: Color = PressMotionSpec.PillColor,
    pillFillsBounds: Boolean = false,
    applyTransform: Boolean = true,
): Modifier {
    if (!enabled) {
        return this.semantics {
            role = Role.Button
            disabled()
        }
    }
    val scope = rememberCoroutineScope()
    val haptics: HapticFeedback = LocalHapticFeedback.current
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentReduced by rememberUpdatedState(reducedMotion)
    val token = remember { Any() }
    val originState = remember { mutableStateOf(Offset.Zero) }
    val boundsState = remember { mutableStateOf(Rect.Zero) }

    val dismissTick = controller.pillDismissTick
    LaunchedEffect(dismissTick) {
        if (dismissTick > 0 && controller.consumePillOwner(token)) {
            state.dissolveForSheet(scope, currentReduced)
        }
    }

    return this
        .onGloballyPositioned { coordinates ->
            originState.value = coordinates.positionInWindow()
            boundsState.value = coordinates.boundsInWindow()
        }
        .semantics(mergeDescendants = true) {
            role = Role.Button
            if (onTap != null) {
                onClick(label = onClickLabel) {
                    val tap = currentOnTap ?: return@onClick false
                    val bounds = boundsState.value
                    val anchor = PressAnchor(bounds, bounds.center, 0.5f)
                    if (controller.tryBeginLaunch(0L, PressMotionSpec.LaunchGuardCooldownMs)) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        tap(anchor)
                        true
                    } else {
                        false
                    }
                }
            }
            onLongClick(label = onLongClickLabel) {
                val bounds = boundsState.value
                val anchor = PressAnchor(bounds, bounds.center, 0.5f)
                if (controller.beginAccessibilityHold(token)) {
                    state.pressIn(scope, currentReduced)
                    state.holdReachedThreshold(scope)
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    currentOnLongPress(anchor)
                    controller.endPress(token)
                    if (controller.open) {
                        state.releaseHeldFinger(scope)
                    } else {
                        controller.cancelHeld(token)
                        state.cancelVisuals(scope, currentReduced)
                    }
                    true
                } else {
                    false
                }
            }
        }
        .drawBehind {
            val alpha = state.pillDrawAlpha
            val bloom = state.pillBloom.value
            if (alpha <= 0.001f || bloom <= 0.001f) return@drawBehind
            val height = if (pillFillsBounds) {
                size.height
            } else {
                PressMotionSpec.PillHeightDp.dp.toPx()
            }
            val finalLeft = if (pillFillsBounds) 0f else PressMotionSpec.PillLeadingDp.dp.toPx()
            val finalRight = if (pillFillsBounds) {
                size.width
            } else {
                finalLeft + PressMotionSpec.PillWidthDp.dp.toPx()
            }
            val (left, right) = PressMath.pillSpan(
                touchX = state.touchX.floatValue,
                finalLeft = finalLeft,
                finalRight = finalRight,
                bloom = bloom,
            )
            val top = (size.height - height) * 0.5f
            drawRoundRect(
                color = accent.copy(alpha = alpha.coerceIn(0f, 1f)),
                topLeft = Offset(left, top),
                size = Size(right - left, height),
                cornerRadius = CornerRadius(PressMotionSpec.PillCornerDp.dp.toPx()),
            )
        }
        .pointerInput(key, controller, state, pillFillsBounds) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (pillFillsBounds && !PressMath.isInsideRoundedRect(
                        down.position,
                        size.width.toFloat(),
                        size.height.toFloat(),
                        PressMotionSpec.PillCornerDp.dp.toPx(),
                    )
                ) {
                    return@awaitEachGesture
                }
                if (!controller.tryBeginPress(token)) return@awaitEachGesture
                val startTime = down.uptimeMillis
                val startPosition = down.position
                val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis.toLong()
                    .coerceAtLeast(1L)
                val startGlobal = originState.value + startPosition
                val slop = viewConfiguration.touchSlop
                state.touchX.floatValue = startPosition.x
                var thresholdFired = false
                var cancelled = false
                var sheetOpened = false
                var released = false
                var currentGlobal = startGlobal
                var releaseTime = startTime
                var holdJob: Job? = null
                var thresholdJob: Job? = null

                fun fireLongPress() {
                    if (thresholdFired || cancelled || !controller.isPressOwner(token)) return
                    thresholdFired = true
                    controller.markHeld(token)
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    state.holdReachedThreshold(scope)
                    val anchor = PressAnchor(
                        rowBounds = boundsState.value,
                        touchWindow = currentGlobal,
                        touchFractionX = (state.touchX.floatValue /
                            size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                    )
                    currentOnLongPress(anchor)
                    if (controller.open) {
                        sheetOpened = true
                    } else {
                        controller.cancelHeld(token)
                    }
                }

                try {
                    state.pressIn(scope, currentReduced)
                    holdJob = state.startHoldProgress(scope, longPressTimeoutMs)
                    thresholdJob = scope.launch {
                        delay(longPressTimeoutMs)
                        fireLongPress()
                    }
                    while (true) {
                        val event = awaitPointerEvent()
                        if (sheetOpened) {
                            // The touch that opened the sheet is dead: consume every change
                            // (moves and lifts, all pointers) until the entire gesture is over.
                            event.changes.forEach { it.consume() }
                            if (event.changes.none { it.pressed }) {
                                released = true
                                break
                            }
                            continue
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            released = true
                            releaseTime = change.uptimeMillis
                            currentGlobal = originState.value + change.position
                            // The timer job can lose a main-looper race to a lift right at the
                            // timeout. If the finger was held past the system timeout, resolve the
                            // long press here so it never falls through as a tap launch.
                            if (!thresholdFired &&
                                releaseTime - startTime >= longPressTimeoutMs
                            ) {
                                fireLongPress()
                            }
                            change.consume()
                            break
                        }
                        if (change.positionChanged()) {
                            currentGlobal = originState.value + change.position
                            if (thresholdFired) {
                                change.consume()
                            } else if (PressMath.exceedsSlop(startPosition, change.position, slop)) {
                                cancelled = true
                                break
                            }
                        }
                    }
                } finally {
                    holdJob?.cancel()
                    thresholdJob?.cancel()
                    if (!released) cancelled = true
                    if (cancelled) {
                        // Sandbox / composition / slop cancellation: always release the controller
                        // press slot and reset visuals without haptic or launch.
                        controller.endPress(token)
                        controller.cancelHeld(token)
                        state.cancelVisuals(scope, currentReduced)
                    }
                }

                if (released && !cancelled) {
                    try {
                        if (thresholdFired) {
                            if (sheetOpened) {
                                state.releaseHeldFinger(scope)
                            } else {
                                state.cancelVisuals(scope, currentReduced)
                            }
                        } else {
                            val tap = currentOnTap
                            if (tap == null) {
                                state.cancelVisuals(scope, currentReduced)
                            } else {
                                val delayMs = PressMath.tapLaunchDelayMs(startTime, releaseTime)
                                if (controller.tryBeginLaunch(delayMs, PressMotionSpec.LaunchGuardCooldownMs)) {
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                    state.releaseTap(scope, currentReduced, delayMs)
                                    val anchor = PressAnchor(
                                        rowBounds = boundsState.value,
                                        touchWindow = currentGlobal,
                                        touchFractionX = (state.touchX.floatValue /
                                            size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                    )
                                    scope.launch {
                                        if (delayMs > 0) delay(delayMs)
                                        tap(anchor)
                                    }
                                } else {
                                    state.cancelVisuals(scope, currentReduced)
                                }
                            }
                        }
                    } finally {
                        controller.endPress(token)
                        if (!controller.open) controller.cancelHeld(token)
                    }
                }
            }
        }
        .then(
            if (applyTransform) {
                Modifier.graphicsLayer {
                    val s = state.scale
                    scaleX = s
                    scaleY = s
                    translationX = state.nudgeFraction * PressMotionSpec.RowNudgeDp.dp.toPx() * nudgeDirection
                }
            } else {
                Modifier
            },
        )
}
