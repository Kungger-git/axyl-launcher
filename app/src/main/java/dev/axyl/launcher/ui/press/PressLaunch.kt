package dev.axyl.launcher.ui.press

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.view.View
import androidx.compose.ui.geometry.Rect as ComposeRect

/** Activity transition style for launches initiated from a pressed row. */
enum class PressLaunchAnimation { ClipReveal, ScaleUp }

/**
 * Builds ActivityOptions from a row's window bounds and applies them to LauncherApps or a plain
 * Intent. Failures fall back to a normal launch without options; the bounds passed as
 * `sourceBounds` still let the system animate from the row.
 */
object PressLaunch {
    fun activityOptions(
        activity: Activity,
        boundsInWindow: Rect,
        animation: PressLaunchAnimation = PressMotionSpec.LaunchAnimation,
    ): android.app.ActivityOptions? {
        return try {
            val decor: View = activity.window?.decorView ?: return null
            val location = IntArray(2)
            decor.getLocationOnScreen(location)
            val left = boundsInWindow.left - location[0]
            val top = boundsInWindow.top - location[1]
            val width = boundsInWindow.width().coerceAtLeast(1)
            val height = boundsInWindow.height().coerceAtLeast(1)
            when (animation) {
                PressLaunchAnimation.ClipReveal ->
                    android.app.ActivityOptions.makeClipRevealAnimation(decor, left, top, width, height)
                PressLaunchAnimation.ScaleUp ->
                    android.app.ActivityOptions.makeScaleUpAnimation(decor, left, top, width, height)
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun toAndroidRect(bounds: ComposeRect): Rect = Rect(
        bounds.left.toInt(),
        bounds.top.toInt(),
        bounds.right.toInt(),
        bounds.bottom.toInt(),
    )

    /** Launches an arbitrary intent from the anchor rectangle with a clip-reveal/scale-up. */
    fun startIntentFromAnchor(
        context: Context,
        intent: Intent,
        anchor: PressAnchor?,
        animation: PressLaunchAnimation = PressMotionSpec.LaunchAnimation,
    ): Boolean {
        val activity = context.findActivity()
        val options = if (activity != null && anchor != null) {
            activityOptions(activity, toAndroidRect(anchor.rowBounds), animation)
        } else {
            null
        }
        if (activity != null) {
            try {
                if (options != null) {
                    activity.startActivity(intent, options.toBundle())
                } else {
                    activity.startActivity(intent)
                }
                return true
            } catch (_: Throwable) {
                // Fall through to the plain context launch below.
            }
        }
        return try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Throwable) {
            false
        }
    }
}
