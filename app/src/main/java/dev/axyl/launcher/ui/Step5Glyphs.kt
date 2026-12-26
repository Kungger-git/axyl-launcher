package dev.axyl.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import dev.axyl.launcher.Tuning

/** Step 5 outline glyphs shared by the media card and widget manager pages (24-unit grid). */

private fun DrawScope.step5Stroke(widthGrid: Float = Tuning.SheetIconGridStroke): Stroke {
    val unit = size.minDimension / 24f
    return Stroke(
        width = widthGrid * unit,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )
}

@Composable
fun PauseGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = stroke5(u)
        drawLine(color = color, start = Offset(8.5f * u, 6.5f * u), end = Offset(8.5f * u, 17.5f * u), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(15.5f * u, 6.5f * u), end = Offset(15.5f * u, 17.5f * u), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
fun NextGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = stroke5(u)
        drawLine(color = color, start = Offset(17f * u, 6.5f * u), end = Offset(17f * u, 17.5f * u), strokeWidth = stroke, cap = StrokeCap.Round)
        val triangle = Path().apply {
            moveTo(6.5f * u, 6.8f * u)
            lineTo(14f * u, 12f * u)
            lineTo(6.5f * u, 17.2f * u)
            close()
        }
        drawPath(triangle, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun PreviousGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = stroke5(u)
        drawLine(color = color, start = Offset(7f * u, 6.5f * u), end = Offset(7f * u, 17.5f * u), strokeWidth = stroke, cap = StrokeCap.Round)
        val triangle = Path().apply {
            moveTo(17.5f * u, 6.8f * u)
            lineTo(10f * u, 12f * u)
            lineTo(17.5f * u, 17.2f * u)
            close()
        }
        drawPath(triangle, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun MusicNoteGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = stroke5(u)
        drawCircle(color = color, radius = 3.2f * u, center = Offset(8f * u, 16.8f * u), style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color = color, start = Offset(10.4f * u, 16.2f * u), end = Offset(10.4f * u, 5.4f * u), strokeWidth = stroke, cap = StrokeCap.Round)
        val flag = Path().apply {
            moveTo(10.4f * u, 5.4f * u)
            cubicTo(13.8f * u, 5.8f * u, 16.4f * u, 7.6f * u, 16.6f * u, 10.8f * u)
        }
        drawPath(flag, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun ChevronUpGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val path = Path().apply {
            moveTo(6.5f * u, 14.5f * u)
            lineTo(12f * u, 9f * u)
            lineTo(17.5f * u, 14.5f * u)
        }
        drawPath(path, color = color, style = step5Stroke(Tuning.SheetChevronGridStroke))
    }
}

@Composable
fun ChevronDownGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val path = Path().apply {
            moveTo(6.5f * u, 9.5f * u)
            lineTo(12f * u, 15f * u)
            lineTo(17.5f * u, 9.5f * u)
        }
        drawPath(path, color = color, style = step5Stroke(Tuning.SheetChevronGridStroke))
    }
}

@Composable
fun WidgetsTabGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = step5Stroke(Tuning.SheetIconGridStroke)
        drawRoundRect(
            color = color,
            topLeft = Offset(4f * u, 4f * u),
            size = Size(7f * u, 7f * u),
            cornerRadius = CornerRadius(1.6f * u, 1.6f * u),
            style = stroke,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(13f * u, 4f * u),
            size = Size(7f * u, 7f * u),
            cornerRadius = CornerRadius(1.6f * u, 1.6f * u),
            style = stroke,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(4f * u, 13f * u),
            size = Size(7f * u, 7f * u),
            cornerRadius = CornerRadius(1.6f * u, 1.6f * u),
            style = stroke,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(13f * u, 13f * u),
            size = Size(7f * u, 7f * u),
            cornerRadius = CornerRadius(1.6f * u, 1.6f * u),
            style = stroke,
        )
    }
}

private fun stroke5(unit: Float): Float = Tuning.SheetIconGridStroke * unit
