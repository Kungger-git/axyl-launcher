package dev.axyl.launcher.ui.press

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
import dev.axyl.launcher.ui.gearPath

/** Small line/solid glyph set used by the press sheet, header and demo rows. */
@Composable
fun PressGlyphIcon(
    glyph: PressGlyph,
    modifier: Modifier = Modifier,
    color: Color = PressMotionSpec.ActionIconGlyph,
) {
    Canvas(modifier) {
        val unit = size.minDimension / 24f
        val ox = (size.width - 24f * unit) / 2f
        val oy = (size.height - 24f * unit) / 2f
        fun at(x: Float, y: Float) = Offset(ox + x * unit, oy + y * unit)
        val stroke = Stroke(
            width = 2f * unit,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        fun path(block: Path.() -> Unit): Path = Path().apply(block)

        when (glyph) {
            PressGlyph.Star -> {
                val center = at(12f, 12.4f)
                val outer = 8.6f * unit
                val inner = 3.9f * unit
                val star = Path()
                for (i in 0 until 10) {
                    val angle = -Math.PI / 2.0 + i * Math.PI / 5.0
                    val r = if (i % 2 == 0) outer else inner
                    val x = center.x + (Math.cos(angle) * r).toFloat()
                    val y = center.y + (Math.sin(angle) * r).toFloat()
                    if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
                }
                star.close()
                drawPath(star, color = color)
            }

            PressGlyph.Folder -> {
                val folder = path {
                    moveTo(at(3f, 7f).x, at(3f, 7f).y)
                    lineTo(at(9f, 7f).x, at(9f, 7f).y)
                    lineTo(at(11f, 9.5f).x, at(11f, 9.5f).y)
                    lineTo(at(21f, 9.5f).x, at(21f, 9.5f).y)
                    lineTo(at(21f, 19f).x, at(21f, 19f).y)
                    lineTo(at(3f, 19f).x, at(3f, 19f).y)
                    close()
                }
                drawPath(folder, color = color, style = stroke)
            }

            PressGlyph.Trash -> {
                drawLine(color, at(4f, 7f), at(20f, 7f), 2f * unit, StrokeCap.Round)
                drawLine(color, at(9f, 7f), at(9.8f, 4f), 2f * unit, StrokeCap.Round)
                drawLine(color, at(9.8f, 4f), at(14.2f, 4f), 2f * unit, StrokeCap.Round)
                drawLine(color, at(14.2f, 4f), at(15f, 7f), 2f * unit, StrokeCap.Round)
                drawPath(
                    path {
                        moveTo(at(6f, 7f).x, at(6f, 7f).y)
                        lineTo(at(7f, 20f).x, at(7f, 20f).y)
                        lineTo(at(17f, 20f).x, at(17f, 20f).y)
                        lineTo(at(18f, 7f).x, at(18f, 7f).y)
                    },
                    color = color,
                    style = stroke,
                )
                drawLine(color, at(10f, 10.5f), at(10.4f, 16.5f), 1.7f * unit, StrokeCap.Round)
                drawLine(color, at(14f, 10.5f), at(13.6f, 16.5f), 1.7f * unit, StrokeCap.Round)
            }

            PressGlyph.More -> {
                val r = 1.9f * unit
                drawCircle(color, r, at(5f, 12f))
                drawCircle(color, r, at(12f, 12f))
                drawCircle(color, r, at(19f, 12f))
            }

            PressGlyph.Gear -> {
                val center = at(12f, 12f)
                val r = 8.8f * unit
                drawPath(
                    gearPath(center, r, r * 0.70f, r * 0.34f),
                    color = color,
                )
            }

            PressGlyph.Pencil -> {
                drawPath(
                    path {
                        moveTo(at(4f, 20f).x, at(4f, 20f).y)
                        lineTo(at(4.7f, 15.8f).x, at(4.7f, 15.8f).y)
                        lineTo(at(15.6f, 4.9f).x, at(15.6f, 4.9f).y)
                        lineTo(at(19.1f, 8.4f).x, at(19.1f, 8.4f).y)
                        lineTo(at(8.2f, 19.3f).x, at(8.2f, 19.3f).y)
                        close()
                    },
                    color = color,
                    style = stroke,
                )
                drawLine(color, at(13.6f, 6.9f), at(17.1f, 10.4f), 2f * unit, StrokeCap.Round)
            }

            PressGlyph.Info -> {
                drawCircle(color, 9f * unit, at(12f, 12f), style = stroke)
                drawCircle(color, 1.25f * unit, at(12f, 7.6f))
                drawLine(color, at(12f, 11f), at(12f, 16.8f), 2f * unit, StrokeCap.Round)
            }

            PressGlyph.EyeOff -> {
                drawPath(
                    path {
                        moveTo(at(3f, 12f).x, at(3f, 12f).y)
                        quadraticTo(
                            at(12f, 3.6f).x, at(12f, 3.6f).y,
                            at(21f, 12f).x, at(21f, 12f).y,
                        )
                        quadraticTo(
                            at(12f, 20.4f).x, at(12f, 20.4f).y,
                            at(3f, 12f).x, at(3f, 12f).y,
                        )
                        close()
                    },
                    color = color,
                    style = stroke,
                )
                drawCircle(color, 2.7f * unit, at(12f, 12f), style = stroke)
                drawLine(color, at(4.5f, 4.5f), at(19.5f, 19.5f), 2f * unit, StrokeCap.Round)
            }

            PressGlyph.ChevronDown -> {
                drawPath(
                    path {
                        moveTo(at(6f, 9f).x, at(6f, 9f).y)
                        lineTo(at(12f, 15f).x, at(12f, 15f).y)
                        lineTo(at(18f, 9f).x, at(18f, 9f).y)
                    },
                    color = color,
                    style = stroke,
                )
            }

            PressGlyph.Link -> {
                drawRoundRect(
                    color = color,
                    topLeft = at(3.5f, 9f),
                    size = Size(8f * unit, 6f * unit),
                    cornerRadius = CornerRadius(3f * unit, 3f * unit),
                    style = stroke,
                )
                drawRoundRect(
                    color = color,
                    topLeft = at(12.5f, 9f),
                    size = Size(8f * unit, 6f * unit),
                    cornerRadius = CornerRadius(3f * unit, 3f * unit),
                    style = stroke,
                )
                drawLine(color, at(9.5f, 12f), at(14.5f, 12f), 1.8f * unit, StrokeCap.Round)
            }
        }
    }
}
