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
import androidx.compose.ui.graphics.drawscope.Stroke
import dev.axyl.launcher.Tuning

/** Outline glyphs added by the search, Today sheet, notification-dot and privacy features. */

private fun tierStroke(u: Float, width: Float = Tuning.SheetIconGridStroke): Stroke =
    Stroke(width = width * u, cap = StrokeCap.Round, join = StrokeJoin.Round)

@Composable
fun SearchGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = tierStroke(u)
        drawCircle(color = color, radius = 6.2f * u, center = Offset(10.5f * u, 10.5f * u), style = stroke)
        drawLine(color = color, start = Offset(15.2f * u, 15.2f * u), end = Offset(20f * u, 20f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

@Composable
fun LockGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = tierStroke(u)
        drawRoundRect(
            color = color,
            topLeft = Offset(5f * u, 10.5f * u),
            size = Size(14f * u, 9.5f * u),
            cornerRadius = CornerRadius(2.2f * u, 2.2f * u),
            style = stroke,
        )
        val shackle = Path().apply {
            moveTo(8f * u, 10.5f * u)
            lineTo(8f * u, 8.2f * u)
            cubicTo(8f * u, 4.8f * u, 16f * u, 4.8f * u, 16f * u, 8.2f * u)
            lineTo(16f * u, 10.5f * u)
        }
        drawPath(shackle, color = color, style = stroke)
        drawCircle(color = color, radius = 1.15f * u, center = Offset(12f * u, 15.2f * u))
    }
}

@Composable
fun BellGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = tierStroke(u)
        val path = Path().apply {
            moveTo(6.2f * u, 16.6f * u)
            lineTo(7.6f * u, 14.8f * u)
            lineTo(7.6f * u, 10f * u)
            cubicTo(7.6f * u, 4.8f * u, 16.4f * u, 4.8f * u, 16.4f * u, 10f * u)
            lineTo(16.4f * u, 14.8f * u)
            lineTo(17.8f * u, 16.6f * u)
            close()
        }
        drawPath(path, color = color, style = stroke)
        drawLine(color = color, start = Offset(10.2f * u, 19.2f * u), end = Offset(13.8f * u, 19.2f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

@Composable
fun AlarmGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = tierStroke(u)
        drawCircle(color = color, radius = 7f * u, center = Offset(12f * u, 13f * u), style = stroke)
        drawLine(color = color, start = Offset(12f * u, 9.2f * u), end = Offset(12f * u, 13f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(12f * u, 13f * u), end = Offset(14.8f * u, 15f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(4.6f * u, 7f * u), end = Offset(7.4f * u, 4.8f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(19.4f * u, 7f * u), end = Offset(16.6f * u, 4.8f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

@Composable
fun WebGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = tierStroke(u)
        drawCircle(color = color, radius = 8f * u, center = Offset(12f * u, 12f * u), style = stroke)
        drawLine(color = color, start = Offset(4f * u, 12f * u), end = Offset(20f * u, 12f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
        val meridian = Path().apply {
            moveTo(12f * u, 4f * u)
            cubicTo(7.4f * u, 8f * u, 7.4f * u, 16f * u, 12f * u, 20f * u)
            cubicTo(16.6f * u, 16f * u, 16.6f * u, 8f * u, 12f * u, 4f * u)
        }
        drawPath(meridian, color = color, style = stroke)
    }
}

@Composable
fun PaletteGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = tierStroke(u)
        drawCircle(color = color, radius = 8f * u, center = Offset(12f * u, 12f * u), style = stroke)
        drawCircle(color = color, radius = 1.2f * u, center = Offset(9f * u, 9.8f * u))
        drawCircle(color = color, radius = 1.2f * u, center = Offset(14.6f * u, 8.8f * u))
        drawCircle(color = color, radius = 1.2f * u, center = Offset(15.8f * u, 13.6f * u))
        drawCircle(color = color, radius = 1.2f * u, center = Offset(10.6f * u, 15.4f * u))
    }
}

@Composable
fun SettingsShortcutGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = tierStroke(u)
        drawRoundRect(
            color = color,
            topLeft = Offset(4.5f * u, 4.5f * u),
            size = Size(15f * u, 15f * u),
            cornerRadius = CornerRadius(3.6f * u, 3.6f * u),
            style = stroke,
        )
        drawLine(color = color, start = Offset(8.4f * u, 9f * u), end = Offset(15.6f * u, 9f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(8.4f * u, 12f * u), end = Offset(15.6f * u, 12f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(8.4f * u, 15f * u), end = Offset(13f * u, 15f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

@Composable
fun CalculatorGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = tierStroke(u)
        drawRoundRect(
            color = color,
            topLeft = Offset(5f * u, 3.8f * u),
            size = Size(14f * u, 16.4f * u),
            cornerRadius = CornerRadius(2.6f * u, 2.6f * u),
            style = stroke,
        )
        drawLine(color = color, start = Offset(8.2f * u, 8f * u), end = Offset(15.8f * u, 8f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawCircle(color = color, radius = 0.95f * u, center = Offset(9f * u, 12.4f * u))
        drawCircle(color = color, radius = 0.95f * u, center = Offset(12f * u, 12.4f * u))
        drawCircle(color = color, radius = 0.95f * u, center = Offset(15f * u, 12.4f * u))
        drawCircle(color = color, radius = 0.95f * u, center = Offset(9f * u, 16.2f * u))
        drawCircle(color = color, radius = 0.95f * u, center = Offset(12f * u, 16.2f * u))
        drawCircle(color = color, radius = 0.95f * u, center = Offset(15f * u, 16.2f * u))
    }
}
