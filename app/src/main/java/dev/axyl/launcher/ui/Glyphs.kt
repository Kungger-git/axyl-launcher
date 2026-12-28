package dev.axyl.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.Tuning
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Outlined five-point star used by the rail and its scrubber bubble. */
fun starPath(center: Offset, outerRadius: Float, innerRadius: Float): Path {
    val path = Path()
    val step = PI / 5.0
    for (i in 0 until 10) {
        val angle = -PI / 2.0 + i * step
        val radius = if (i % 2 == 0) outerRadius else innerRadius
        val x = center.x + (cos(angle) * radius).toFloat()
        val y = center.y + (sin(angle) * radius).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/** Eight-tooth gear with a circular hole (EvenOdd), used for the launcher bubble and row. */
fun gearPath(center: Offset, outerRadius: Float, innerRadius: Float, holeRadius: Float): Path {
    val path = Path()
    val teeth = 8
    val step = 2.0 * PI / teeth
    fun at(angle: Double, radius: Float): Offset = Offset(
        center.x + (cos(angle) * radius).toFloat(),
        center.y + (sin(angle) * radius).toFloat(),
    )
    for (i in 0 until teeth) {
        val a = -PI / 2.0 + i * step
        val p1 = at(a - step * 0.17, outerRadius)
        val p2 = at(a + step * 0.17, outerRadius)
        val p3 = at(a + step * 0.32, innerRadius)
        val p4 = at(a + step * 0.68, innerRadius)
        if (i == 0) path.moveTo(p1.x, p1.y) else path.lineTo(p1.x, p1.y)
        path.lineTo(p2.x, p2.y)
        path.lineTo(p3.x, p3.y)
        path.lineTo(p4.x, p4.y)
    }
    path.close()
    if (holeRadius > 0f) {
        path.addOval(
            Rect(
                center.x - holeRadius,
                center.y - holeRadius,
                center.x + holeRadius,
                center.y + holeRadius,
            ),
        )
        path.fillType = PathFillType.EvenOdd
    }
    return path
}

@Composable
fun GearGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val r = size.minDimension / 2f
        drawPath(
            path = gearPath(Offset(size.width / 2f, size.height / 2f), r, r * 0.70f, r * 0.34f),
            color = color,
        )
    }
}

/** Simple outlined clock for the "Recently Installed" launcher row. */
@Composable
fun ClockGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val unit = size.minDimension / 24f
        val center = Offset(size.width / 2f, size.height / 2f)
        val stroke = Stroke(width = 2f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(color = color, radius = 9f * unit, center = center, style = stroke)
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x, center.y - 5f * unit),
            strokeWidth = 2f * unit,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x + 3.6f * unit, center.y + 2.2f * unit),
            strokeWidth = 2f * unit,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun ChevronGlyph(expanded: Boolean, modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    val rtl = LocalAxylRtl.current
    Canvas(
        modifier.graphicsLayer {
            if (!expanded) scaleX = if (rtl) -1f else 1f
        },
    ) {
        val unit = size.minDimension / 24f
        val stroke = Stroke(width = 2.2f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width / 2f
        val h = size.height / 2f
        val path = Path()
        if (expanded) {
            path.moveTo(w - 5f * unit, h - 2.5f * unit)
            path.lineTo(w, h + 3f * unit)
            path.lineTo(w + 5f * unit, h - 2.5f * unit)
        } else {
            path.moveTo(w - 2.5f * unit, h - 5f * unit)
            path.lineTo(w + 3f * unit, h)
            path.lineTo(w - 2.5f * unit, h + 5f * unit)
        }
        drawPath(path, color = color, style = stroke)
    }
}
