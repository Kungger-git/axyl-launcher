package dev.axyl.launcher.ui.press

import android.view.ViewConfiguration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Instrumented UI coverage for the shared press-and-hold contract in [Modifier.pressAndHold].
 *
 * Uses a real [PressSheetController], real [Modifier.pressAndHold] rows and the real
 * [PressActionSheetHost]; callbacks only record counters so the launcher's data and installed
 * apps are never touched.
 */
@Suppress("DEPRECATION")
class PressAndHoldUiTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun setHarness(): HarnessState {
        val state = HarnessState()
        rule.setContent { PressTestHarness(state) }
        rule.waitForIdle()
        return state
    }

    private fun ComposeContentTestRule.rowCenter(): Offset =
        onNodeWithTag("press-row").fetchSemanticsNode().boundsInRoot.center

    private fun timeoutMs(): Long =
        ViewConfiguration.get(rule.activity).longPressTimeoutMillis.toLong()

    private fun ComposeContentTestRule.downOnRow() {
        val center = rowCenter()
        onRoot().performTouchInput { down(center) }
    }

    private fun ComposeContentTestRule.advance(ms: Long) {
        mainClock.advanceTimeBy(ms)
        waitForIdle()
    }

    private fun ComposeContentTestRule.lift() {
        onRoot().performTouchInput { up() }
    }

    @Test
    fun holdPastSystemTimeoutOpensSheetWithHapticFeedbackAndStaysOpenOnLift() {
        val state = setHarness()
        rule.downOnRow()
        rule.advance(timeoutMs() + 150)

        assertEquals(1, state.holds.get())
        assertEquals(0, state.taps.get())
        assertTrue(state.controller.open)
        assertTrue(state.haptics.contains(HapticFeedbackType.Confirm))
        rule.onNodeWithText("Uninstall").assertIsDisplayed()

        // Lifting the finger that opened the sheet must not dismiss or activate anything.
        rule.lift()
        rule.advance(500)

        assertTrue(state.controller.open)
        assertTrue(state.actions.isEmpty())
        assertEquals(0, state.taps.get())
        rule.onNodeWithText("Uninstall").assertIsDisplayed()
    }

    @Test
    fun smallJitterWithinTouchSlopStillOpensSheet() {
        val state = setHarness()
        val timeout = timeoutMs()
        val center = rule.rowCenter()
        val density = rule.activity.resources.displayMetrics.density
        val slop = ViewConfiguration.get(rule.activity).scaledTouchSlop.toFloat()
        val jitterPx = 2f * density
        assertTrue("2 dp jitter must stay well inside touch slop", jitterPx * 2f < slop)
        val stepMs = 40L
        val steps = ((timeout + 320L) / stepMs).toInt()

        // One batched gesture: each move is 40 ms apart in event time, so the finger jitters
        // within slop while virtual time passes the long-press timeout without any implicit
        // waitForIdle pumping the gesture between moves.
        rule.onRoot().performTouchInput {
            down(center)
            for (step in 0 until steps) {
                val dx = if (step % 2 == 0) jitterPx else -jitterPx
                val dy = if (step % 3 == 0) -jitterPx else jitterPx / 2f
                moveTo(
                    Offset(center.x + dx, center.y + dy),
                    delayMillis = stepMs,
                )
            }
            up()
        }
        rule.advance(400)

        assertEquals("jitter within slop must open exactly once", 1, state.holds.get())
        assertEquals(0, state.taps.get())
        assertTrue(state.controller.open)
        assertTrue(state.haptics.contains(HapticFeedbackType.Confirm))
        rule.onNodeWithText("Uninstall").assertIsDisplayed()
    }

    @Test
    fun originatingTouchSlidOntoActionAndReleasedDoesNothingThenFreshTapWorks() {
        val state = setHarness()
        rule.downOnRow()
        rule.advance(timeoutMs() + 150)
        assertTrue(state.controller.open)

        val uninstallCenter = rule.onNodeWithText("Uninstall")
            .fetchSemanticsNode().boundsInRoot.center
        rule.onRoot().performTouchInput { moveTo(uninstallCenter) }
        rule.advance(120)

        // Sliding over a row must not highlight or activate it; the sheet is still open.
        assertTrue(state.controller.open)
        assertTrue(state.actions.isEmpty())
        rule.onNodeWithText("Uninstall").assertIsDisplayed()

        rule.lift()
        rule.advance(600)

        // The originating gesture stays dead through release.
        assertTrue("sheet must remain open after origin finger lifts", state.controller.open)
        assertTrue("originating gesture must not activate a sheet action", state.actions.isEmpty())
        assertEquals(0, state.taps.get())
        rule.onNodeWithText("Uninstall").assertIsDisplayed()

        // A brand-new touch after the finger is fully up works normally.
        val freshUninstallCenter = rule.onNodeWithText("Uninstall")
            .fetchSemanticsNode().boundsInRoot.center
        rule.onRoot().performTouchInput {
            down(freshUninstallCenter)
            advanceEventTime(40)
            up()
        }
        rule.advance(1500)

        assertEquals(listOf("uninstall"), state.actions.toList())
        assertFalse(state.controller.open)
        assertEquals(0, state.taps.get())
        rule.onNodeWithText("Uninstall").assertDoesNotExist()
    }

    @Test
    fun freshTouchActivatesSecondSheetItemAfterOriginLift() {
        val state = setHarness()
        rule.downOnRow()
        rule.advance(timeoutMs() + 150)
        rule.lift()
        rule.advance(400)
        assertTrue(state.controller.open)

        val renameCenter = rule.onNodeWithText("Rename")
            .fetchSemanticsNode().boundsInRoot.center
        rule.onRoot().performTouchInput {
            down(renameCenter)
            advanceEventTime(40)
            up()
        }
        rule.advance(1500)

        assertEquals(listOf("rename"), state.actions.toList())
        assertFalse(state.controller.open)
        rule.onNodeWithText("Rename").assertDoesNotExist()
    }

    @Test
    fun shortTapLaunchesAppWithoutOpeningSheet() {
        val state = setHarness()
        val center = rule.rowCenter()
        rule.onRoot().performTouchInput {
            down(center)
            advanceEventTime(30)
            up()
        }
        rule.advance(600)

        assertEquals(1, state.taps.get())
        assertEquals(0, state.holds.get())
        assertFalse(state.controller.open)
        assertFalse(state.controller.isSheetMounted)
        assertTrue(state.actions.isEmpty())
        assertTrue(state.haptics.contains(HapticFeedbackType.SegmentFrequentTick))
        rule.onNodeWithText("Uninstall").assertDoesNotExist()
    }

    @Test
    fun slowScrollStartingOnRowDoesNotOpenSheetOrLaunch() {
        val state = setHarness()
        val timeout = timeoutMs()
        val center = rule.rowCenter()
        val rowTopBefore = rule.onNodeWithTag("press-row")
            .fetchSemanticsNode().boundsInRoot.top
        val density = rule.activity.resources.displayMetrics.density
        val step = 6f * density
        val totalMs = timeout + 320L
        val steps = (totalMs / 60L).toInt()

        // One batched gesture: the first couple of 6 dp moves cross touch slop well before the
        // timeout, then the drag keeps going for longer than the timeout. No implicit waitForIdle
        // runs between events, so this mirrors a real finger dragging on a scrollable list.
        rule.onRoot().performTouchInput {
            down(center)
            var y = center.y
            repeat(steps) {
                y -= step
                moveTo(Offset(center.x, y), delayMillis = 60L)
            }
            up()
        }
        rule.advance(500)

        assertEquals(0, state.taps.get())
        assertEquals(0, state.holds.get())
        assertFalse(state.controller.open)
        assertFalse(state.controller.isSheetMounted)
        assertTrue(state.actions.isEmpty())
        assertTrue("scroll must not trigger haptics", state.haptics.isEmpty())
        rule.onNodeWithText("Uninstall").assertDoesNotExist()
        val rowTopAfter = rule.onNodeWithTag("press-row")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "row should have scrolled within its list (before=$rowTopBefore after=$rowTopAfter)",
            rowTopAfter < rowTopBefore,
        )
    }
}

private class HarnessState {
    val controller = PressSheetController()
    val taps = AtomicInteger(0)
    val holds = AtomicInteger(0)
    val haptics = CopyOnWriteArrayList<HapticFeedbackType>()
    val actions = CopyOnWriteArrayList<String>()
}

@Composable
private fun PressTestHarness(state: HarnessState) {
    val haptics = remember {
        object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                state.haptics.add(hapticFeedbackType)
            }
        }
    }
    val scrollState = rememberScrollState()
    CompositionLocalProvider(
        LocalHapticFeedback provides haptics,
        LocalReducedMotion provides false,
    ) {
        Box(Modifier.fillMaxSize().background(Color(0xFF0A0F24))) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
            ) {
                Spacer(Modifier.height(24.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .pressAndHold(
                            key = "test-row",
                            controller = state.controller,
                            onTap = { state.taps.incrementAndGet() },
                            onLongPress = {
                                state.holds.incrementAndGet()
                                state.controller.openSheet(
                                    PressSheetSession(
                                        title = "Camera",
                                        icon = null,
                                        initial = "C",
                                        primaryActions = listOf(
                                            PressAction(
                                                id = "uninstall",
                                                label = "Uninstall",
                                                glyph = PressGlyph.Trash,
                                            ),
                                            PressAction(
                                                id = "rename",
                                                label = "Rename",
                                                glyph = PressGlyph.Pencil,
                                            ),
                                        ),
                                        onAction = { id -> state.actions.add(id) },
                                    ),
                                )
                            },
                            onClickLabel = "Open Camera",
                            onLongClickLabel = "Options for Camera",
                        )
                        .testTag("press-row")
                        .padding(start = 56.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text("Camera", color = Color.White)
                }
                repeat(30) {
                    Spacer(Modifier.height(48.dp))
                }
            }
            PressActionSheetHost(
                controller = state.controller,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
