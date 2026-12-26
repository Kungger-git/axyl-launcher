package dev.axyl.launcher.ui

import dev.axyl.launcher.Tuning

enum class SheetTarget { Full, Peek, Dismiss }

/** Pure sheet geometry and drag-settling rules; UI and unit tests share this. */
object SheetMath {
    /** Y position of the sheet's top edge when it rests in the 65%-height peek state. */
    fun peekTop(screenHeightPx: Float): Float =
        screenHeightPx * (1f - Tuning.SheetPeekFraction)

    /** Scrim strength: 0 when closed, 1 from peek to full, linear fade while dragged below peek. */
    fun dimProgress(screenHeightPx: Float, peekTopPx: Float, topPx: Float): Float {
        val visibleHeight = screenHeightPx - peekTopPx
        if (visibleHeight <= 0f) return 0f
        return ((screenHeightPx - topPx) / visibleHeight).coerceIn(0f, 1f)
    }

    /**
     * Decides where a released sheet settles. [topPx] is the sheet's top edge, [velocityYPxPerSec]
     * is positive downward, and [unitPxPerDp] converts the tuned dp/s flick threshold to px/s.
     */
    fun settleTarget(
        topPx: Float,
        screenHeightPx: Float,
        peekTopPx: Float,
        velocityYPxPerSec: Float,
        unitPxPerDp: Float,
    ): SheetTarget {
        val dismissVelocity = Tuning.SheetDismissVelocityDpPerSec * unitPxPerDp
        if (topPx >= peekTopPx) {
            val pastPeek = topPx - peekTopPx
            val visibleHeight = screenHeightPx - peekTopPx
            if (pastPeek > visibleHeight * Tuning.SheetDismissFraction) return SheetTarget.Dismiss
            if (pastPeek > 0f && velocityYPxPerSec > dismissVelocity) return SheetTarget.Dismiss
            return SheetTarget.Peek
        }
        if (topPx <= 0f) {
            return if (velocityYPxPerSec > dismissVelocity) SheetTarget.Peek else SheetTarget.Full
        }
        return when {
            velocityYPxPerSec < -dismissVelocity -> SheetTarget.Full
            velocityYPxPerSec > dismissVelocity -> SheetTarget.Peek
            topPx < peekTopPx * Tuning.SheetSettleMidpointFraction -> SheetTarget.Full
            else -> SheetTarget.Peek
        }
    }
}
