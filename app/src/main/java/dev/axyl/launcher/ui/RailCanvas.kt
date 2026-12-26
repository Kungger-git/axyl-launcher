package dev.axyl.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import dev.axyl.launcher.Tuning
import kotlin.math.exp

/**
 * The whole rail (glyphs, Gaussian bend, blue scrubber bubble) is one Canvas. Finger position,
 * amplitude, grow/retract and bubble animations are read only inside the draw lambda, so a drag
 * invalidates draw without recomposing Home or its list.
 */
@Composable
fun RailCanvas(
    entries: List<RailEntry>,
    selectedIndex: Int,
    metrics: HomeMetrics,
    ysDp: FloatArray,
    fingerY: State<Float>,
    targetAmpDp: State<Float>,
    grow: Animatable<Float, AnimationVector1D>,
    retract: Animatable<Float, AnimationVector1D>,
    bubbleVisible: State<Boolean>,
    bubbleAlpha: Animatable<Float, AnimationVector1D>,
    bubbleScale: Animatable<Float, AnimationVector1D>,
    railLit: State<Boolean>,
    waveSigmaDp: Float,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val unit = density.density * metrics.scale // px per design dp at this viewport
    val ysPx = remember(ysDp, unit) { FloatArray(ysDp.size) { ysDp[it] * unit } }
    val shadow = rememberAxylShadow()
    val railFontSizeSp = if (metrics.landscape) {
        LandscapeLayout.railGlyphFontSizeSp(ysDp)
    } else {
        Tuning.RailGlyphFontSizeSp
    }
    val railStyle = remember(metrics, shadow, railFontSizeSp) {
        TextStyle(
            color = Tuning.TextPrimary,
            fontSize = metrics.sp(railFontSizeSp),
            fontFamily = metrics.fontFamily,
            fontWeight = FontWeight.Medium,
            shadow = shadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }
    val bubbleStyle = remember(metrics) {
        TextStyle(
            color = Tuning.TextPrimary,
            fontFamily = metrics.fontFamily,
            fontSize = metrics.sp(Tuning.ScrubberTextSizeSp),
            fontWeight = FontWeight.SemiBold,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }
    val textMeasurer = rememberTextMeasurer()
    val railLayouts = remember(textMeasurer, railStyle, entries) {
        measureGlyphs(textMeasurer, railStyle, entries)
    }
    val bubbleLayouts = remember(textMeasurer, bubbleStyle, entries) {
        measureGlyphs(textMeasurer, bubbleStyle, entries)
    }

    Canvas(modifier) {
        val fingerYPx = fingerY.value
        val amplitudePx = targetAmpDp.value * unit * grow.value * (1f - retract.value)
        val sigmaPx = waveSigmaDp * unit
        val invTwoSigmaSq = if (sigmaPx > 0f) 1f / (2f * sigmaPx * sigmaPx) else 0f
        val direction = if (metrics.mirrored) 1f else -1f
        val railX = if (metrics.landscape) {
            metrics.landscapeGeometry.railCenterXDp * unit
        } else if (metrics.mirrored) {
            Tuning.RailCenterFromEndDp * unit
        } else {
            size.width - Tuning.RailCenterFromEndDp * unit
        }
        val lit = railLit.value
        val glyphAlpha = if (lit) Tuning.RailGlyphActiveAlpha else Tuning.RailGlyphRestAlpha
        val glyphColor = Tuning.TextPrimary.copy(alpha = glyphAlpha)

        fun displacement(y: Float): Float {
            if (amplitudePx <= 0.001f) return 0f
            val d = y - fingerYPx
            return direction * amplitudePx * exp(-(d * d) * invTwoSigmaSq)
        }

        var selectedDx = 0f
        for (i in entries.indices) {
            val restY = ysPx[i]
            val dx = displacement(restY)
            if (i == selectedIndex) selectedDx = dx
            val cx = railX + dx
            when (val entry = entries[i]) {
                RailEntry.Star -> {
                    val center = Offset(cx, restY + Tuning.RailGlyphOffsetYDp * unit)
                    val outer = Tuning.RailStarRadiusDp * unit
                    drawPath(
                        path = starPath(center, outer, outer * Tuning.RailStarInnerFraction),
                        color = glyphColor,
                        style = Stroke(
                            width = Tuning.RailStarStrokeDp * unit,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }

                RailEntry.Launcher -> {
                    val center = Offset(cx, restY + Tuning.RailGlyphOffsetYDp * unit)
                    drawCircle(
                        color = glyphColor,
                        radius = Tuning.RailRingRadiusDp * unit,
                        center = center,
                        style = Stroke(width = Tuning.RailRingStrokeDp * unit),
                    )
                }

                is RailEntry.Letter -> {
                    val layout = railLayouts[entry.letter] ?: continue
                    drawGlyph(
                        layout = layout,
                        centerX = cx,
                        centerY = restY + Tuning.RailGlyphOffsetYDp * unit,
                        color = glyphColor,
                    )
                }

                RailEntry.Other -> {
                    val layout = railLayouts["#"] ?: continue
                    drawGlyph(
                        layout = layout,
                        centerX = cx,
                        centerY = restY + Tuning.RailGlyphOffsetYDp * unit,
                        color = glyphColor,
                    )
                }
            }
        }

        if (bubbleVisible.value) {
            val alpha = bubbleAlpha.value.coerceIn(0f, 1f)
            val entry = entries.getOrNull(selectedIndex)
            if (alpha > 0f && entry != null) {
                val scaleValue = bubbleScale.value
                val center = Offset(
                    x = railX + selectedDx + direction * Tuning.ScrubberOffsetLeftDp * unit,
                    y = fingerYPx,
                )
                val radius = Tuning.ScrubberDiameterDp * 0.5f * unit
                val bubbleGlyph = contentColorOn(accent).copy(alpha = alpha)
                scale(scaleValue, scaleValue, pivot = center) {
                    drawCircle(
                        color = accent.copy(alpha = alpha),
                        radius = radius,
                        center = center,
                    )
                    when (entry) {
                        RailEntry.Star -> {
                            val outer = Tuning.ScrubberStarRadiusDp * unit
                            drawPath(
                                path = starPath(center, outer, outer * Tuning.RailStarInnerFraction),
                                color = bubbleGlyph,
                                style = Stroke(
                                    width = Tuning.ScrubberStarStrokeDp * unit,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }

                        RailEntry.Launcher -> {
                            drawPath(
                                path = gearPath(
                                    center = center,
                                    outerRadius = Tuning.ScrubberGearOuterRadiusDp * unit,
                                    innerRadius = Tuning.ScrubberGearInnerRadiusDp * unit,
                                    holeRadius = Tuning.ScrubberGearHoleRadiusDp * unit,
                                ),
                                color = bubbleGlyph,
                            )
                        }

                        is RailEntry.Letter -> {
                            bubbleLayouts[entry.letter]?.let { layout ->
                                drawGlyph(layout, center.x, center.y + Tuning.ScrubberGlyphOffsetYDp * unit, bubbleGlyph)
                            }
                        }

                        RailEntry.Other -> {
                            bubbleLayouts["#"]?.let { layout ->
                                drawGlyph(layout, center.x, center.y + Tuning.ScrubberGlyphOffsetYDp * unit, bubbleGlyph)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun measureGlyphs(
    textMeasurer: TextMeasurer,
    style: TextStyle,
    entries: List<RailEntry>,
): Map<String, TextLayoutResult> {
    val result = HashMap<String, TextLayoutResult>(entries.size)
    for (entry in entries) {
        val text = when (entry) {
            is RailEntry.Letter -> entry.letter
            RailEntry.Other -> "#"
            else -> null
        } ?: continue
        if (text !in result) {
            result[text] = textMeasurer.measure(
                text = AnnotatedString(text),
                style = style,
                softWrap = false,
                maxLines = 1,
            )
        }
    }
    return result
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGlyph(
    layout: TextLayoutResult,
    centerX: Float,
    centerY: Float,
    color: androidx.compose.ui.graphics.Color,
) {
    drawText(
        textLayoutResult = layout,
        color = color,
        topLeft = Offset(
            x = centerX - layout.size.width / 2f,
            y = centerY - layout.size.height / 2f,
        ),
    )
}
