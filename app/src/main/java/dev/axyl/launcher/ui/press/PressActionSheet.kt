package dev.axyl.launcher.ui.press

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Renders the action sheet whenever [PressSheetController.session] is set. Place this above the
 * depth-blurred backdrop; it draws its own scrim, sheet, stagger and handles drag / predictive
 * back dismissal. Reduced motion swaps the slide for a 90 ms fade and skips all stagger.
 */
@Composable
fun PressActionSheetHost(
    controller: PressSheetController,
    modifier: Modifier = Modifier,
) {
    val session = controller.session ?: return
    PressActionSheet(controller = controller, session = session, modifier = modifier)
}

@Composable
private fun PressActionSheet(
    controller: PressSheetController,
    session: PressSheetSession,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val reducedMotionState = rememberUpdatedState(reducedMotion)
    val progress = remember(session) { Animatable(0f) }
    val scrim = remember(session) { Animatable(0f) }
    val dragProgress = remember(session) { mutableFloatStateOf(0f) }
    val closeVelocity = remember(session) { mutableFloatStateOf(Float.NaN) }
    var directDrag by remember(session) { mutableStateOf(false) }
    val restoreJob = remember(session) { arrayOfNulls<Job>(1) }

    fun drawnProgress(): Float =
        if (directDrag) dragProgress.floatValue.coerceIn(0f, 1f) else progress.value.coerceIn(0f, 1f)

    fun drawnScrimFraction(): Float =
        if (directDrag) dragProgress.floatValue.coerceIn(0f, 1f) else scrim.value.coerceIn(0f, 1f)

    /** Cancels any in-flight restore and animates sheet + scrim back to open from current values. */
    fun restoreSheet(initialVelocity: Float = 0f) {
        restoreJob[0]?.cancel()
        val startProgress = drawnProgress()
        val startScrim = drawnScrimFraction()
        val reduced = reducedMotionState.value
        restoreJob[0] = scope.launch {
            progress.snapTo(startProgress)
            scrim.snapTo(startScrim)
            directDrag = false
            if (reduced) {
                coroutineScope {
                    launch {
                        progress.animateTo(1f, PressMotionSpec.reducedFadeSpec()) {
                            controller.depthProgress.floatValue = progress.value.coerceIn(0f, 1f)
                        }
                    }
                    launch { scrim.animateTo(1f, PressMotionSpec.reducedFadeSpec()) }
                }
            } else {
                coroutineScope {
                    launch {
                        progress.animateTo(
                            targetValue = 1f,
                            animationSpec = PressMotionSpec.dragReturnSpring(),
                            initialVelocity = initialVelocity,
                        ) {
                            controller.depthProgress.floatValue = progress.value.coerceIn(0f, 1f)
                        }
                    }
                    launch {
                        scrim.animateTo(
                            targetValue = 1f,
                            animationSpec = PressMotionSpec.dragReturnSpring(),
                        )
                    }
                }
            }
            controller.depthProgress.floatValue = progress.value.coerceIn(0f, 1f)
        }
    }

    // Entry: spring up from fully translated; fade only when reduced motion is active.
    // The scrim uses its own stiffer spring so it settles in ~250 ms.
    LaunchedEffect(session) {
        progress.snapTo(0f)
        controller.depthProgress.floatValue = 0f
        if (reducedMotion) {
            progress.animateTo(1f, PressMotionSpec.reducedFadeSpec()) {
                if (!directDrag) {
                    controller.depthProgress.floatValue = progress.value.coerceIn(0f, 1f)
                }
            }
        } else {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = PressMotionSpec.sheetOpenSpring(),
                initialVelocity = 0f,
            ) {
                if (!directDrag) {
                    controller.depthProgress.floatValue = progress.value.coerceIn(0f, 1f)
                }
            }
        }
        if (!directDrag) controller.depthProgress.floatValue = progress.value.coerceIn(0f, 1f)
    }
    LaunchedEffect(session) {
        scrim.snapTo(0f)
        scrim.animateTo(
            targetValue = 1f,
            animationSpec = if (reducedMotion) {
                PressMotionSpec.reducedFadeSpec()
            } else {
                PressMotionSpec.scrimOpenSpring()
            },
        )
    }

    // Exit: triggered once controller.open flips false (tap, action, back, drag or scrim).
    LaunchedEffect(session, controller.open) {
        if (!controller.open) {
            restoreJob[0]?.cancel()
            if (directDrag) {
                progress.snapTo(dragProgress.floatValue)
                scrim.snapTo(dragProgress.floatValue)
                directDrag = false
            }
            val initial = if (closeVelocity.floatValue.isNaN()) {
                progress.velocity
            } else {
                closeVelocity.floatValue
            }
            closeVelocity.floatValue = Float.NaN
            if (reducedMotion) {
                coroutineScope {
                    launch {
                        progress.animateTo(
                            targetValue = 0f,
                            animationSpec = PressMotionSpec.reducedFadeSpec(),
                            initialVelocity = initial,
                        ) {
                            controller.depthProgress.floatValue = progress.value.coerceIn(0f, 1f)
                        }
                    }
                    launch { scrim.animateTo(0f, PressMotionSpec.reducedFadeSpec()) }
                }
            } else {
                coroutineScope {
                    launch {
                        progress.animateTo(
                            targetValue = 0f,
                            animationSpec = PressMotionSpec.sheetCloseSpring(),
                            initialVelocity = initial,
                        ) {
                            controller.depthProgress.floatValue = progress.value.coerceIn(0f, 1f)
                        }
                    }
                    launch { scrim.animateTo(0f, PressMotionSpec.sheetCloseSpring()) }
                }
            }
            controller.depthProgress.floatValue = 0f
            controller.finishDismiss()
        }
    }

    DisposableEffect(session) {
        onDispose {
            restoreJob[0]?.cancel()
            controller.clearActionBounds()
            controller.depthProgress.floatValue = 0f
        }
    }

    PredictiveBackHandler(enabled = controller.open) { events ->
        try {
            restoreJob[0]?.cancel()
            events.collect { event ->
                directDrag = false
                val p = (1f - event.progress).coerceIn(0f, 1f)
                progress.snapTo(p)
                scrim.snapTo(p)
                controller.depthProgress.floatValue = p
            }
            if (controller.open) controller.dismiss()
        } catch (cancelled: CancellationException) {
            if (controller.open) restoreSheet()
            throw cancelled
        }
    }

    val moreExpanded = controller.moreExpanded
    val primaryActions = if (moreExpanded && session.moreActions.isNotEmpty()) {
        session.primaryActions + session.moreActions
    } else {
        session.primaryActions
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(session, controller, reducedMotion) {
                // Drag-to-dismiss lives on the stable full-screen layer so finger coordinates do
                // not shift while the panel follows the pointer.
                val rootHeightPx = size.height.toFloat()
                val rootSheetHeightPx = sheetHeightPxFor(rootHeightPx)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!controller.open) return@awaitEachGesture
                    val startProgress = drawnProgress()
                    val slop = viewConfiguration.touchSlop
                    val listAtTop = scrollState.value == 0
                    var dragging = false
                    var dragStartProgress = startProgress
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var finished = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (dragging) {
                                    change.consume()
                                    finished = true
                                    val current = dragProgress.floatValue
                                    val velocityY = tracker.calculateVelocity().y
                                    val velocityDpPerSec = velocityY / density.density
                                    val release = PressMath.sheetRelease(
                                        progress = current,
                                        velocityDpPerSec = velocityDpPerSec,
                                    )
                                    if (release == PressSheetRelease.Dismiss) {
                                        closeVelocity.floatValue =
                                            (-velocityY / rootSheetHeightPx).coerceIn(-12f, 12f)
                                        controller.dismiss()
                                    } else {
                                        val initial = (-velocityY / rootSheetHeightPx)
                                            .coerceIn(-12f, 12f)
                                        restoreSheet(initialVelocity = initial)
                                    }
                                }
                                break
                            }
                            if (change.positionChanged()) {
                                tracker.addPosition(change.uptimeMillis, change.position)
                                val dy = change.position.y - down.position.y
                                val dx = change.position.x - down.position.x
                                if (!dragging && controller.open && listAtTop &&
                                    dy > slop && abs(dy) > abs(dx) && down.position.y >= sheetTopPx(
                                        progressValue = drawnProgress(),
                                        screenHeightPx = rootHeightPx,
                                        reducedMotion = reducedMotionState.value,
                                        directDrag = directDrag,
                                    )
                                ) {
                                    restoreJob[0]?.cancel()
                                    dragging = true
                                    dragStartProgress = drawnProgress()
                                    dragProgress.floatValue = dragStartProgress
                                    directDrag = true
                                }
                                if (dragging) {
                                    change.consume()
                                    val newProgress = PressMath.sheetProgressForDrag(
                                        startProgress = dragStartProgress,
                                        dragDeltaPx = dy,
                                        sheetHeightPx = rootSheetHeightPx,
                                    )
                                    dragProgress.floatValue = newProgress
                                    controller.depthProgress.floatValue = newProgress
                                }
                            }
                        }
                    } finally {
                        if (dragging && !finished && controller.open && directDrag) {
                            // Pointer cancelled mid-drag: restore from the dragged position.
                            restoreSheet()
                        }
                    }
                }
            },
    ) {
        val screenHeightPx = constraints.maxHeight.toFloat()
        val sheetHeightPx = screenHeightPx * PressMotionSpec.SheetHeightFraction
        val sheetHeightDp = with(density) { sheetHeightPx.toDp() }

        // Scrim: alpha is driven in graphicsLayer only, so animation does not recompose.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = PressMath.scrimAlpha(drawnScrimFraction())
                }
                .background(PressMotionSpec.ScrimColor)
                .pointerInput(session) {
                    detectTapGestures {
                        if (controller.open) controller.dismiss()
                    }
                },
        )

        // Sheet panel: translation is applied in layout offset, alpha fade for reduced motion.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(sheetHeightDp)
                .offset {
                    val p = drawnProgress()
                    val translation = if (reducedMotion && !directDrag) {
                        0f
                    } else {
                        PressMath.sheetTranslationPx(p, sheetHeightPx)
                    }
                    IntOffset(0, translation.roundToInt())
                }
                .graphicsLayer {
                    alpha = if (reducedMotion) drawnProgress() else 1f
                }
                .clip(
                    RoundedCornerShape(
                        topStart = PressMotionSpec.SheetTopCornerDp.dp,
                        topEnd = PressMotionSpec.SheetTopCornerDp.dp,
                    ),
                )
                .background(PressMotionSpec.SheetColor)
                .semantics { paneTitle = "Actions for ${session.title}" },
        ) {
            Column(Modifier.fillMaxSize()) {
                Spacer(Modifier.height(PressMotionSpec.SheetTopPaddingDp.dp))
                SheetHeader(
                    session = session,
                    controller = controller,
                    haptics = haptics,
                )
                Spacer(Modifier.height(PressMotionSpec.SheetGroupGapDp.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(scrollState)
                        .padding(horizontal = PressMotionSpec.SheetSidePaddingDp.dp),
                ) {
                    SheetGroup(
                        actions = primaryActions,
                        startIndex = 0,
                        controller = controller,
                        reducedMotion = reducedMotion,
                    )
                    if (session.secondaryActions.isNotEmpty()) {
                        Spacer(Modifier.height(PressMotionSpec.SheetGroupGapDp.dp))
                        SheetGroup(
                            actions = session.secondaryActions,
                            startIndex = primaryActions.size,
                            controller = controller,
                            reducedMotion = reducedMotion,
                        )
                    }
                    Spacer(
                        Modifier.height(
                            PressMotionSpec.SheetBottomPaddingDp.dp + navBottom,
                        ),
                    )
                }
            }
        }

        HighlightTicker(controller = controller, haptics = haptics, enabled = controller.open)
    }
}

private fun sheetHeightPxFor(screenHeightPx: Float): Float =
    screenHeightPx * PressMotionSpec.SheetHeightFraction

private fun sheetTopPx(
    progressValue: Float,
    screenHeightPx: Float,
    reducedMotion: Boolean,
    directDrag: Boolean,
): Float {
    val sheetHeight = sheetHeightPxFor(screenHeightPx)
    val translation = if (reducedMotion && !directDrag) {
        0f
    } else {
        PressMath.sheetTranslationPx(progressValue, sheetHeight)
    }
    return screenHeightPx - sheetHeight + translation
}

@Composable
private fun HighlightTicker(
    controller: PressSheetController,
    haptics: HapticFeedback,
    enabled: Boolean,
) {
    val highlighted = controller.highlightedActionId
    var lastTicked by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(highlighted, enabled) {
        if (!enabled) {
            lastTicked = null
            return@LaunchedEffect
        }
        if (highlighted != null && highlighted != lastTicked) {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            lastTicked = highlighted
        } else if (highlighted == null) {
            lastTicked = null
        }
    }
}

@Composable
private fun SheetHeader(
    session: PressSheetSession,
    controller: PressSheetController,
    haptics: HapticFeedback,
) {
    val pencilInteraction = remember { MutableInteractionSource() }
    val infoInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PressMotionSpec.SheetSidePaddingDp.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(PressMotionSpec.HeaderChipHeightDp.dp)
                .clip(RoundedCornerShape(PressMotionSpec.HeaderChipCornerDp.dp))
                .background(PressMotionSpec.HeaderChipColor)
                .padding(
                    start = PressMotionSpec.HeaderChipGapDp.dp,
                    end = PressMotionSpec.HeaderChipEndPaddingDp.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(PressMotionSpec.HeaderChipIconDp.dp)
                    .clip(RoundedCornerShape(PressMotionSpec.HeaderChipIconCornerDp.dp))
                    .background(PressMotionSpec.HeaderIconBackground),
                contentAlignment = Alignment.Center,
            ) {
                val icon = session.icon
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = session.initial,
                        style = TextStyle(
                            color = PressMotionSpec.SheetTitleColor,
                            fontSize = PressMotionSpec.HeaderInitialFontSizeSp.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            Spacer(Modifier.width(PressMotionSpec.HeaderChipGapDp.dp))
            Text(
                text = session.title,
                style = TextStyle(
                    color = PressMotionSpec.SheetTitleColor,
                    fontSize = PressMotionSpec.HeaderNameFontSizeSp.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(PressMotionSpec.HeaderNamePencilGapDp.dp))
            Box(
                modifier = Modifier
                    .size(PressMotionSpec.HeaderPencilTouchDp.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = pencilInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "Rename ${session.title}",
                    ) {
                        if (controller.open) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                            controller.dismiss { session.onRename() }
                        }
                    }
                    .semantics { contentDescription = "Rename ${session.title}" },
                contentAlignment = Alignment.Center,
            ) {
                PressGlyphIcon(
                    glyph = PressGlyph.Pencil,
                    modifier = Modifier.size(PressMotionSpec.HeaderPencilDp.dp),
                    color = PressMotionSpec.SheetTrailingColor,
                )
            }
        }
        Spacer(Modifier.width(PressMotionSpec.HeaderToChipGapDp.dp))
        if (session.showInfo) {
            Box(
                modifier = Modifier
                    .size(PressMotionSpec.InfoButtonTouchDp.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = infoInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "App info for ${session.title}",
                    ) {
                        if (controller.open) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                            controller.dismiss { session.onInfo() }
                        }
                    }
                    .semantics { contentDescription = "App info for ${session.title}" },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(PressMotionSpec.InfoButtonVisualDp.dp)
                        .clip(CircleShape)
                        .background(PressMotionSpec.InfoButtonColor),
                    contentAlignment = Alignment.Center,
                ) {
                    PressGlyphIcon(
                        glyph = PressGlyph.Info,
                        modifier = Modifier.size(PressMotionSpec.InfoGlyphDp.dp),
                        color = PressMotionSpec.SheetTrailingColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetGroup(
    actions: List<PressAction>,
    startIndex: Int,
    controller: PressSheetController,
    reducedMotion: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PressMotionSpec.ActionRowGapDp.dp),
    ) {
        actions.forEachIndexed { index, action ->
            key(action.id) {
                ActionRowItem(
                    action = action,
                    index = startIndex + index,
                    first = index == 0,
                    last = index == actions.lastIndex,
                    controller = controller,
                    reducedMotion = reducedMotion,
                )
            }
        }
    }
}

@Composable
private fun ActionRowItem(
    action: PressAction,
    index: Int,
    first: Boolean,
    last: Boolean,
    controller: PressSheetController,
    reducedMotion: Boolean,
) {
    val reveal = remember(action.id) { Animatable(0f) }
    val highlight = remember(action.id) { Animatable(0f) }
    val chevronRotation = remember(action.id) { Animatable(0f) }
    val isMore = action.id == PressActionIds.More
    val expanded = isMore && controller.moreExpanded
    val highlighted = controller.highlightedActionId == action.id
    val interactionSource = remember(action.id) { MutableInteractionSource() }
    val outerCorner = PressMotionSpec.ActionGroupCornerDp.dp
    val innerCorner = PressMotionSpec.ActionRowInnerCornerDp.dp
    val shape = RoundedCornerShape(
        topStart = if (first) outerCorner else innerCorner,
        topEnd = if (first) outerCorner else innerCorner,
        bottomStart = if (last) outerCorner else innerCorner,
        bottomEnd = if (last) outerCorner else innerCorner,
    )

    LaunchedEffect(action.id) {
        if (reducedMotion) {
            reveal.snapTo(1f)
        } else {
            val delayMs = PressMath.actionRevealDelayMs(index)
            if (delayMs > 0) delay(delayMs)
            reveal.animateTo(1f, PressMotionSpec.actionRevealSpring())
        }
    }
    LaunchedEffect(highlighted) {
        val target = if (highlighted) 1f else 0f
        if (reducedMotion) {
            highlight.snapTo(target)
        } else {
            highlight.animateTo(target, PressMotionSpec.actionHighlightSpring())
        }
    }
    LaunchedEffect(expanded) {
        val target = if (expanded) PressMotionSpec.ChevronExpandedDegrees else 0f
        if (reducedMotion) {
            chevronRotation.snapTo(target)
        } else {
            chevronRotation.animateTo(target, PressMotionSpec.chevronSpring())
        }
    }
    DisposableEffect(action.id) {
        onDispose { controller.removeActionBounds(action.id) }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(PressMotionSpec.ActionRowHeightDp.dp)
            .onGloballyPositioned { coordinates ->
                controller.setActionBounds(action.id, coordinates.boundsInWindow())
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val r = reveal.value.coerceIn(0f, 1f)
                    alpha = r
                    translationY = (1f - r) * PressMotionSpec.ActionRevealRiseDp.dp.toPx()
                }
                .clip(shape)
                .drawBehind {
                    val fraction = highlight.value.coerceIn(0f, 1f)
                    drawRect(
                        color = lerp(
                            PressMotionSpec.ActionRowColor,
                            PressMotionSpec.ActionRowHighlightColor,
                            fraction,
                        ),
                    )
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = action.label,
                ) {
                    if (!controller.open) return@clickable
                    if (isMore) {
                        controller.toggleMore()
                    } else {
                        controller.selectAction(action.id)
                    }
                }
                .semantics {
                    if (isMore) {
                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                    }
                }
                .padding(horizontal = PressMotionSpec.ActionRowPaddingDp.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(PressMotionSpec.ActionIconCircleDp.dp)
                    .clip(CircleShape)
                    .background(PressMotionSpec.ActionIconBackground),
                contentAlignment = Alignment.Center,
            ) {
                PressGlyphIcon(
                    glyph = action.glyph,
                    modifier = Modifier.size(PressMotionSpec.ActionGlyphDp.dp),
                    color = PressMotionSpec.ActionIconGlyph,
                )
            }
            Spacer(Modifier.width(PressMotionSpec.ActionIconTextGapDp.dp))
            Text(
                text = action.label,
                style = TextStyle(
                    color = PressMotionSpec.SheetLabelColor,
                    fontSize = PressMotionSpec.ActionLabelFontSizeSp.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (action.expandable || isMore) {
                Box(
                    modifier = Modifier
                        .size(PressMotionSpec.ActionTrailingDp.dp)
                        .graphicsLayer { rotationZ = chevronRotation.value },
                    contentAlignment = Alignment.Center,
                ) {
                    PressGlyphIcon(
                        glyph = PressGlyph.ChevronDown,
                        modifier = Modifier.size(PressMotionSpec.ActionChevronDp.dp),
                        color = PressMotionSpec.SheetTrailingColor,
                    )
                }
            }
        }
    }
}
