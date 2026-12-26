package dev.axyl.launcher.ui

import dev.axyl.launcher.Tuning
import org.junit.Assert.assertEquals
import org.junit.Test

class SheetMathTest {
    private val h = 832f * 2.8125f // 2340 px on the target phone
    private val unit = 2.8125f // px per design dp
    private val peek = SheetMath.peekTop(h)

    @Test
    fun `peek top sits at 35 percent of screen height`() {
        assertEquals(0.35f, peek / h, 0.0001f)
        assertEquals(Tuning.SheetPeekFraction, 1f - peek / h, 0.0001f)
    }

    @Test
    fun `dim progress tracks sheet closed to peek and clamps at full`() {
        assertEquals(0f, SheetMath.dimProgress(h, peek, h), 0.0001f)
        assertEquals(0.5f, SheetMath.dimProgress(h, peek, (h + peek) / 2f), 0.0001f)
        assertEquals(1f, SheetMath.dimProgress(h, peek, peek), 0.0001f)
        assertEquals(1f, SheetMath.dimProgress(h, peek, 0f), 0.0001f)
        assertEquals(1f, SheetMath.dimProgress(h, peek, -50f), 0.0001f)
    }

    @Test
    fun `dim follows the sheet during drag below peek`() {
        val dragged = peek + (h - peek) * 0.25f
        assertEquals(0.75f, SheetMath.dimProgress(h, peek, dragged), 0.0001f)
    }

    @Test
    fun `small drag from peek settles back to peek`() {
        val top = peek + 40f * unit
        assertEquals(
            SheetTarget.Peek,
            SheetMath.settleTarget(top, h, peek, velocityYPxPerSec = 0f, unitPxPerDp = unit),
        )
    }

    @Test
    fun `drag past dismiss fraction closes`() {
        val top = peek + (h - peek) * Tuning.SheetDismissFraction + 1f
        assertEquals(
            SheetTarget.Dismiss,
            SheetMath.settleTarget(top, h, peek, velocityYPxPerSec = 0f, unitPxPerDp = unit),
        )
    }

    @Test
    fun `fast downward flick closes from just below peek`() {
        val velocity = (Tuning.SheetDismissVelocityDpPerSec + 100f) * unit
        assertEquals(
            SheetTarget.Dismiss,
            SheetMath.settleTarget(peek + 4f, h, peek, velocity, unit),
        )
    }

    @Test
    fun `drag up from peek settles by midpoint or upward flick`() {
        assertEquals(
            SheetTarget.Full,
            SheetMath.settleTarget(peek * 0.4f, h, peek, velocityYPxPerSec = 0f, unitPxPerDp = unit),
        )
        assertEquals(
            SheetTarget.Peek,
            SheetMath.settleTarget(peek * 0.6f, h, peek, velocityYPxPerSec = 0f, unitPxPerDp = unit),
        )
        assertEquals(
            SheetTarget.Full,
            SheetMath.settleTarget(
                peek * 0.8f,
                h,
                peek,
                velocityYPxPerSec = -(Tuning.SheetDismissVelocityDpPerSec + 50f) * unit,
                unitPxPerDp = unit,
            ),
        )
    }

    @Test
    fun `drag down from full settles between full and peek`() {
        assertEquals(
            SheetTarget.Full,
            SheetMath.settleTarget(peek * 0.3f, h, peek, velocityYPxPerSec = 0f, unitPxPerDp = unit),
        )
        assertEquals(
            SheetTarget.Peek,
            SheetMath.settleTarget(peek * 0.7f, h, peek, velocityYPxPerSec = 0f, unitPxPerDp = unit),
        )
    }

    @Test
    fun `dragging down from full past peek can dismiss in one gesture`() {
        val top = peek + (h - peek) * 0.5f
        assertEquals(
            SheetTarget.Dismiss,
            SheetMath.settleTarget(top, h, peek, velocityYPxPerSec = 0f, unitPxPerDp = unit),
        )
    }

    @Test
    fun `sheet motion durations match the brief`() {
        assertEquals(380, Tuning.DurationSheetOpenMs)
        assertEquals(220, Tuning.DurationSheetCloseMs)
        assertEquals(220, Tuning.DurationSheetSettleMs)
    }
}
