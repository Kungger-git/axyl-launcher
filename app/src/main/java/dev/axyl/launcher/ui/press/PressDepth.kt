package dev.axyl.launcher.ui.press

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Background depth driven by sheet progress: scales the backdrop to 0.96 and blurs it up to
 * 20 dp. Progress is read inside the graphicsLayer block only, so animation frames update the
 * render layer without recomposing Home. Reduced motion keeps the backdrop still (scrim only).
 */
fun Modifier.pressDepth(progress: FloatState, reducedMotion: Boolean): Modifier =
    this.graphicsLayer {
        val p = if (reducedMotion) 0f else progress.floatValue.coerceIn(0f, 1f)
        scaleX = PressMath.depthScale(p)
        scaleY = PressMath.depthScale(p)
        transformOrigin = TransformOrigin.Center
        val blurPx = PressMotionSpec.DepthBlurMaxDp.dp.toPx() * p
        // Quantize slightly so the blur effect is only recreated when it visibly changes.
        val quantized = (blurPx * 2f).roundToInt() / 2f
        renderEffect = if (quantized >= 0.5f) {
            BlurEffect(quantized, quantized, TileMode.Clamp)
        } else {
            null
        }
    }

/** Unwraps the Activity behind a Compose Context (which may be a ContextThemeWrapper). */
fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/**
 * Best-effort window blur and wallpaper zoom for depth. Every system call is wrapped so devices
 * without cross-window blur or hidden wallpaper zoom support simply fall back to the in-content
 * blur + scale and the plain scrim.
 */
object PressWallpaperZoom {
    fun setZoom(context: Context, zoom: Float) {
        try {
            val manager = WallpaperManager.getInstance(context) ?: return
            val activity = context.findActivity()
            val owner = activity ?: context
            val component = ComponentName(owner.packageName, owner.javaClass.name)
            val method = WallpaperManager::class.java.getMethod(
                "setWallpaperZoomOut",
                ComponentName::class.java,
                Float::class.javaPrimitiveType,
            )
            method.invoke(manager, component, zoom)
        } catch (_: Throwable) {
            // Hidden API unavailable or wallpaper not owned by this process: ignore.
        }
    }
}

/**
 * Applies window-level depth while the action sheet is mounted: background blur behind this
 * window (up to 20 dp) and a best-effort wallpaper zoom-out. Resets both when the sheet goes
 * away or the screen leaves composition.
 */
@Composable
fun PressDepthEffects(active: Boolean, reducedMotion: Boolean = LocalReducedMotion.current) {
    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(active, reducedMotion, context, view) {
        val window = context.findActivity()?.window
        val density = view.resources.displayMetrics.density
        if (active) {
            if (!reducedMotion) {
                try {
                    window?.setBackgroundBlurRadius(
                        (PressMotionSpec.DepthBlurMaxDp * density).roundToInt(),
                    )
                } catch (_: Throwable) {
                    // Cross-window blur unavailable: content blur and scrim still provide depth.
                }
            }
            PressWallpaperZoom.setZoom(context, PressMotionSpec.WallpaperZoomOutMax)
        }
        onDispose {
            if (active) {
                try {
                    window?.setBackgroundBlurRadius(0)
                } catch (_: Throwable) {
                    // Window already detached.
                }
                PressWallpaperZoom.setZoom(context, 0f)
            }
        }
    }
}
