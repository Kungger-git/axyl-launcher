package dev.axyl.launcher.ui.press

import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/** Snapshot of where a press started, used for pill origin, sheet origin and launch animation. */
@Immutable
data class PressAnchor(
    val rowBounds: Rect,
    val touchWindow: Offset,
    val touchFractionX: Float,
)

/**
 * Hoisted state shared by every press row, the action sheet, the depth layer and the launcher.
 *
 * It owns:
 *  - single active press token (second finger / second row ignored while one press is live),
 *  - a short launch guard so rapid taps never double-launch,
 *  - the mounted sheet session and its open/closing state,
 *  - per-frame depth progress (0..1) consumed inside graphicsLayer only (no recomposition),
 *  - the tick that tells the owning row to fade its pill when dismissal begins.
 *
 * The gesture that opened the sheet is consumed by its row until all pointers are up; it never
 * drives sheet highlight or actions, so only fresh touches interact with the sheet.
 */
class PressSheetController {
    var session by mutableStateOf<PressSheetSession?>(null)
        private set
    var open by mutableStateOf(false)
        private set
    var moreExpanded by mutableStateOf(false)
        private set
    var pillDismissTick by mutableIntStateOf(0)
        private set

    /** Read only inside graphicsLayer/draw lambdas on the backdrop and sheet. */
    val depthProgress = mutableFloatStateOf(0f)

    private var activeOwner: Any? = null
    private var heldOwner: Any? = null
    private var sheetOwner: Any? = null
    private var launchGuardUntil = 0L
    private val afterDismiss = mutableListOf<() -> Unit>()

    val isSheetMounted: Boolean
        get() = session != null

    // ------------------------------------------------------------------ press ownership

    /** Acquires the single press slot for [owner]; false if another press/launch is live. */
    fun tryBeginPress(owner: Any): Boolean {
        val now = SystemClock.uptimeMillis()
        if (now < launchGuardUntil) return false
        if (activeOwner != null || heldOwner != null || session != null) return false
        activeOwner = owner
        return true
    }

    fun isPressOwner(owner: Any): Boolean = activeOwner == owner

    /** Marks [owner] as the row that reached the hold threshold and may open the sheet. */
    fun markHeld(owner: Any) {
        if (activeOwner == owner) heldOwner = owner
    }

    fun isHeldOwner(owner: Any): Boolean = heldOwner == owner

    fun cancelHeld(owner: Any) {
        if (heldOwner == owner) heldOwner = null
    }

    fun endPress(owner: Any) {
        if (activeOwner == owner) activeOwner = null
    }

    /** Accessibility long-press entry: reserves both the press and held slots. */
    fun beginAccessibilityHold(owner: Any): Boolean {
        if (!tryBeginPress(owner)) return false
        markHeld(owner)
        return true
    }

    /** Blocks overlapping launches for [delayMs] + [cooldownMs]. */
    fun tryBeginLaunch(delayMs: Long, cooldownMs: Long): Boolean {
        if (session != null) return false
        val now = SystemClock.uptimeMillis()
        if (now < launchGuardUntil) return false
        launchGuardUntil = now + delayMs.coerceAtLeast(0L) + cooldownMs
        return true
    }

    // ------------------------------------------------------------------ sheet lifecycle

    /** Opens the sheet for [newSession]. Called from the row's onLongPress callback. */
    fun openSheet(newSession: PressSheetSession): Boolean {
        if (session != null) return false
        val owner = heldOwner ?: activeOwner ?: return false
        sheetOwner = owner
        moreExpanded = false
        depthProgress.floatValue = 0f
        session = newSession
        open = true
        return true
    }

    /** Starts dismissal; [after] runs once the exit animation has fully finished. */
    fun dismiss(after: (() -> Unit)? = null) {
        if (after != null) afterDismiss += after
        val current = session
        if (current == null) {
            val callbacks = afterDismiss.toList()
            afterDismiss.clear()
            callbacks.forEach { it() }
            return
        }
        if (open) {
            open = false
            pillDismissTick++
        }
    }

    /** Invoked by the sheet after its close animation reaches 0. */
    fun finishDismiss() {
        if (open || session == null) return
        val callbacks = afterDismiss.toList()
        afterDismiss.clear()
        session = null
        moreExpanded = false
        depthProgress.floatValue = 0f
        sheetOwner = null
        heldOwner = null
        callbacks.forEach { it() }
    }

    /** The owning row calls this from LaunchedEffect(pillDismissTick) to fade its pill. */
    fun consumePillOwner(owner: Any): Boolean {
        if (sheetOwner == owner || heldOwner == owner) {
            sheetOwner = null
            heldOwner = null
            return true
        }
        return false
    }

    // ------------------------------------------------------------------ actions

    fun toggleMore() {
        if (open) moreExpanded = !moreExpanded
    }

    fun selectAction(id: String) {
        if (!open) return
        if (id == PressActionIds.More) {
            toggleMore()
            return
        }
        val current = session ?: return
        dismiss { current.onAction(id) }
    }
}
