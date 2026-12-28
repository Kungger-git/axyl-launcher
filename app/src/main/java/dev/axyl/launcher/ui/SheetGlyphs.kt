package dev.axyl.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import dev.axyl.launcher.Tuning
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Outline icons for the settings sheet, all drawn on a 24-unit grid like ClockGlyph. */

private fun DrawScope.iconStroke(widthGrid: Float = Tuning.SheetIconGridStroke): Stroke {
    val unit = size.minDimension / 24f
    return Stroke(
        width = widthGrid * unit,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )
}

@Composable
fun BackGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    val rtl = LocalAxylRtl.current
    Canvas(
        modifier.graphicsLayer {
            scaleX = if (rtl) -1f else 1f
        },
    ) {
        val u = size.minDimension / 24f
        val path = Path().apply {
            moveTo(14.5f * u, 6f * u)
            lineTo(8.5f * u, 12f * u)
            lineTo(14.5f * u, 18f * u)
        }
        drawPath(path, color = color, style = iconStroke(Tuning.SheetChevronGridStroke))
    }
}

@Composable
fun CalendarGlyph(
    modifier: Modifier = Modifier,
    color: Color = Tuning.TextPrimary,
    numberFontSize: TextUnit = Tuning.SheetCalendarNumberFontSizeSp.sp,
    fontFamily: FontFamily = Nunito,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val u = size.minDimension / 24f
            val stroke = iconStroke()
            drawRoundRect(
                color = color,
                topLeft = Offset(4f * u, 5.4f * u),
                size = Size(16f * u, 14.6f * u),
                cornerRadius = CornerRadius(2.6f * u, 2.6f * u),
                style = stroke,
            )
            drawLine(
                color = color,
                start = Offset(4f * u, 9.6f * u),
                end = Offset(20f * u, 9.6f * u),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset(8.5f * u, 3.4f * u),
                end = Offset(8.5f * u, 7.2f * u),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset(15.5f * u, 3.4f * u),
                end = Offset(15.5f * u, 7.2f * u),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round,
            )
        }
        Text(
            text = "31",
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                color = color,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = numberFontSize,
                lineHeight = numberFontSize,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            modifier = Modifier.graphicsLayer { translationY = size.height * Tuning.SheetCalendarNumberOffsetFraction },
        )
    }
}

@Composable
fun WeatherGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val center = Offset(size.width / 2f, size.height / 2f)
        val stroke = iconStroke()
        drawCircle(color = color, radius = 3.8f * u, center = center, style = stroke)
        for (i in 0 until 8) {
            val angle = i * PI / 4.0
            val dx = cos(angle).toFloat()
            val dy = sin(angle).toFloat()
            drawLine(
                color = color,
                start = Offset(center.x + dx * 6.6f * u, center.y + dy * 6.6f * u),
                end = Offset(center.x + dx * 10.2f * u, center.y + dy * 10.2f * u),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun WidgetGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = iconStroke()
        drawRoundRect(
            color = color,
            topLeft = Offset(3.2f * u, 3.2f * u),
            size = Size(17.6f * u, 17.6f * u),
            cornerRadius = CornerRadius(3.4f * u, 3.4f * u),
            style = stroke,
        )
        val diamond = Path().apply {
            moveTo(12f * u, 7.6f * u)
            lineTo(16.4f * u, 12f * u)
            lineTo(12f * u, 16.4f * u)
            lineTo(7.6f * u, 12f * u)
            close()
        }
        drawPath(diamond, color = color, style = stroke)
    }
}

@Composable
fun MoveGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = iconStroke()
        val up = Path().apply {
            moveTo(8.5f * u, 8.5f * u)
            lineTo(12f * u, 4.5f * u)
            lineTo(15.5f * u, 8.5f * u)
        }
        val down = Path().apply {
            moveTo(8.5f * u, 15.5f * u)
            lineTo(12f * u, 19.5f * u)
            lineTo(15.5f * u, 15.5f * u)
        }
        drawPath(up, color = color, style = stroke)
        drawPath(down, color = color, style = stroke)
    }
}

@Composable
fun PlayGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val triangle = Path().apply {
            moveTo(5.5f * u, 4f * u)
            lineTo(20f * u, 12f * u)
            lineTo(5.5f * u, 20f * u)
            close()
        }
        drawPath(triangle, color = color, style = iconStroke())
    }
}

@Composable
fun BatteryGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = iconStroke()
        drawRoundRect(
            color = color,
            topLeft = Offset(2.6f * u, 7.2f * u),
            size = Size(16.4f * u, 9.6f * u),
            cornerRadius = CornerRadius(2.6f * u, 2.6f * u),
            style = stroke,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(20.6f * u, 10.2f * u),
            size = Size(2.2f * u, 3.6f * u),
            cornerRadius = CornerRadius(1f * u, 1f * u),
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(5.4f * u, 9.8f * u),
            size = Size(6.6f * u, 4.4f * u),
            cornerRadius = CornerRadius(1.1f * u, 1.1f * u),
        )
    }
}

@Composable
fun StarOutlineGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val center = Offset(size.width / 2f, size.height / 2f)
        val outer = 9.4f * u
        drawPath(
            path = starPath(center, outer, outer * Tuning.RailStarInnerFraction),
            color = color,
            style = iconStroke(),
        )
    }
}

@Composable
fun SlidersGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = iconStroke()
        val rows = listOf(6.5f to 9f, 12f to 15.5f, 17.5f to 8f)
        rows.forEach { (y, knobX) ->
            drawLine(
                color = color,
                start = Offset(3.6f * u, y * u),
                end = Offset((knobX - 3.4f) * u, y * u),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset((knobX + 3.4f) * u, y * u),
                end = Offset(20.4f * u, y * u),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = color,
                radius = 2.1f * u,
                center = Offset(knobX * u, y * u),
                style = Stroke(width = stroke.width, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
fun CheckGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val path = Path().apply {
            moveTo(5f * u, 12.5f * u)
            lineTo(10f * u, 17.5f * u)
            lineTo(19f * u, 7f * u)
        }
        drawPath(path, color = color, style = iconStroke(Tuning.SheetChevronGridStroke))
    }
}

@Composable
fun PlusGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = Tuning.SheetChevronGridStroke * u
        drawLine(color, Offset(5f * u, 12f * u), Offset(19f * u, 12f * u), stroke, StrokeCap.Round)
        drawLine(color, Offset(12f * u, 5f * u), Offset(12f * u, 19f * u), stroke, StrokeCap.Round)
    }
}

@Composable
fun CloseGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = Tuning.SheetChevronGridStroke * u
        drawLine(color, Offset(6.5f * u, 6.5f * u), Offset(17.5f * u, 17.5f * u), stroke, StrokeCap.Round)
        drawLine(color, Offset(17.5f * u, 6.5f * u), Offset(6.5f * u, 17.5f * u), stroke, StrokeCap.Round)
    }
}

@Composable
fun DragHandleGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = (Tuning.SheetChevronGridStroke + 0.2f) * u
        for (y in floatArrayOf(8f, 12f, 16f)) {
            drawLine(
                color = color,
                start = Offset(5f * u, y * u),
                end = Offset(19f * u, y * u),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun ExportGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = iconStroke()
        val tray = Path().apply {
            moveTo(5f * u, 14.5f * u)
            lineTo(5f * u, 18.2f * u)
            lineTo(19f * u, 18.2f * u)
            lineTo(19f * u, 14.5f * u)
        }
        drawPath(tray, color = color, style = stroke)
        drawLine(color, Offset(12f * u, 16f * u), Offset(12f * u, 4.8f * u), stroke.width, StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(8f * u, 8.8f * u)
            lineTo(12f * u, 4.8f * u)
            lineTo(16f * u, 8.8f * u)
        }
        drawPath(arrow, color = color, style = stroke)
    }
}

@Composable
fun ImportGlyph(modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = iconStroke()
        val tray = Path().apply {
            moveTo(5f * u, 14.5f * u)
            lineTo(5f * u, 18.2f * u)
            lineTo(19f * u, 18.2f * u)
            lineTo(19f * u, 14.5f * u)
        }
        drawPath(tray, color = color, style = stroke)
        drawLine(color, Offset(12f * u, 4.8f * u), Offset(12f * u, 16f * u), stroke.width, StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(8f * u, 11.8f * u)
            lineTo(12f * u, 15.8f * u)
            lineTo(16f * u, 11.8f * u)
        }
        drawPath(arrow, color = color, style = stroke)
    }
}
