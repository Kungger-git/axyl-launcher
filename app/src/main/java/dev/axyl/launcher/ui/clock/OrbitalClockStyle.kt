package dev.axyl.launcher.ui.clock

import dev.axyl.launcher.R
import dev.axyl.launcher.ui.axylString

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.clock.ClockTimeState
import dev.axyl.launcher.data.ClockAlignment
import dev.axyl.launcher.data.ClockStyleIds
import dev.axyl.launcher.ui.Nunito
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Hollow analog dial with a segmented battery ring and a Stormline date bar beneath it.
 * The dial keeps the wallpaper visible; the only fills are hairline strokes, hands and pips.
 */
object OrbitalClockStyle : ClockStyle {
    override val id: String = ClockStyleIds.ORBITAL
    override val displayName: String = "Orbital"
    override val subtitle: String = "Battery-arc dial + stormline date"

    override fun tokens(input: ClockTokenInput): ClockTokens {
        val s = input.preferences.sizeScale
        val dateSize = 11.5f * s
        val shadow = ClockTextShadow(
            offsetXDp = 0f,
            offsetYDp = 2f,
            blurDp = 8f,
            color = Color.Black.copy(alpha = 0.55f),
        )
        val date = if (input.preferences.showDate) {
            ClockDateTokens(
                fontFamily = Nunito,
                fontWeight = FontWeight.SemiBold,
                fontSizeSp = dateSize,
                letterSpacingSp = 2.7f * s,
                lineHeightSp = dateSize * 1.35f,
                alpha = 0.94f,
                uppercase = true,
                insetDp = 0f,
                gapDp = 8f * s,
                textShadow = shadow,
            )
        } else {
            null
        }
        return ClockTokens(
            fontFamily = Nunito,
            fontWeight = FontWeight.SemiBold,
            fontSizeSp = 26f * s,
            letterSpacingSp = 2.2f * s,
            lineHeightSp = 31f * s,
            color = Tuning.TextPrimary,
            alpha = 1f,
            textShadow = shadow,
            spacingDp = 8f * s,
            alignment = input.preferences.alignment,
            accent = input.accent,
            mirrored = input.viewport.mirrored,
            date = date,
            scrim = ClockScrim(alpha = 0.14f, paddingDp = 14f),
            fontFeatureSettings = "tnum",
            cursorAnimates = false,
            sizeScale = s,
            telemetry = input.telemetry,
        )
    }

    @Composable
    override fun Render(time: ClockTimeState, tokens: ClockTokens) {
        val viewport = LocalClockViewport.current
        val density = LocalDensity.current
        val dateBlock = if (tokens.date != null) {
            tokens.date.lineHeightSp + tokens.spacingDp + 8f
        } else {
            0f
        }
        val diameter = min(
            150f * tokens.sizeScale,
            viewport.heightDp - dateBlock - 8f,
        ).coerceAtLeast(48f)
        val alignment = when {
            tokens.alignment == ClockAlignment.Center -> Alignment.CenterHorizontally
            tokens.mirrored -> Alignment.End
            else -> Alignment.Start
        }
        val telemetry = tokens.telemetry
        val dialDescription = buildString {
            append(axylString(R.string.analog_clock_accessibility, time.timeText))
            telemetry.batteryPercent?.let { append(", "); append(axylString(R.string.battery_percent_accessibility, it)) }
        }
        ClockStyledContent(tokens) {
            Column(horizontalAlignment = alignment) {
                Canvas(
                    modifier = Modifier
                        .size(diameter.dp)
                        .semantics { contentDescription = dialDescription }
                        .clockTimeInteraction(),
                ) {
                    val w = size.width
                    val h = size.height
                    val center = Offset(w / 2f, h / 2f)
                    val outerRadius = min(w, h) / 2f
                    val batteryWidth = with(density) { 2.2.dp.toPx() }
                    val batteryRadius = (outerRadius - batteryWidth / 2f - 1.dp.toPx()).coerceAtLeast(1f)
                    val dialRadius = (batteryRadius - with(density) { 6.5.dp.toPx() }).coerceAtLeast(1f)
                    val ink = tokens.color.copy(alpha = tokens.alpha)
                    val shadow = Color.Black.copy(alpha = 0.32f)
                    val shadowOffset = with(density) { 1.8.dp.toPx() }

                    // Segmented outer battery gauge.
                    val segments = 28
                    val battery = telemetry.batteryPercent?.coerceIn(0, 100)
                    val filled = if (battery == null) {
                        0
                    } else {
                        (battery / 100f * segments).roundToInt().coerceIn(0, segments)
                    }
                    val segmentStep = 360f / segments
                    val segmentSweep = segmentStep - 3.2f
                    for (i in 0 until segments) {
                        drawArc(
                            color = if (i < filled) {
                                Tuning.TelemetryTeal.copy(alpha = 0.96f)
                            } else {
                                Tuning.TelemetryTeal.copy(alpha = 0.24f)
                            },
                            startAngle = -90f + i * segmentStep + 1.6f,
                            sweepAngle = segmentSweep,
                            useCenter = false,
                            topLeft = Offset(
                                center.x - batteryRadius,
                                center.y - batteryRadius,
                            ),
                            size = androidx.compose.ui.geometry.Size(
                                batteryRadius * 2f,
                                batteryRadius * 2f,
                            ),
                            style = Stroke(width = batteryWidth, cap = StrokeCap.Butt),
                        )
                    }

                    // Soft offset ring shadow, outer ring and quiet inner hairline.
                    drawCircle(
                        color = shadow,
                        radius = dialRadius,
                        center = center + Offset(0f, shadowOffset),
                        style = Stroke(width = with(density) { 1.8.dp.toPx() }),
                    )
                    drawCircle(
                        color = ink.copy(alpha = 0.82f),
                        radius = dialRadius,
                        center = center,
                        style = Stroke(width = with(density) { 1.4.dp.toPx() }),
                    )
                    drawCircle(
                        color = ink.copy(alpha = 0.14f),
                        radius = dialRadius * 0.72f,
                        center = center,
                        style = Stroke(width = with(density) { 1.dp.toPx() }),
                    )

                    // Twelve micro hour pips.
                    for (i in 0 until 12) {
                        val angle = (i * 30f - 90f) * (PI / 180f)
                        val pipRadius = if (i % 3 == 0) dialRadius * 0.048f else dialRadius * 0.028f
                        val dist = dialRadius * 0.84f
                        val pos = Offset(
                            center.x + cos(angle).toFloat() * dist,
                            center.y + sin(angle).toFloat() * dist,
                        )
                        drawCircle(
                            color = ink.copy(alpha = if (i % 3 == 0) 0.72f else 0.4f),
                            radius = pipRadius,
                            center = pos,
                        )
                    }

                    val minuteAngle = (time.minute * 6f - 90f) * (PI / 180f)
                    val hourAngle = ((time.hour % 12 + time.minute / 60f) * 30f - 90f) * (PI / 180f)

                    fun handPath(
                        origin: Offset,
                        angle: Double,
                        length: Float,
                        halfBase: Float,
                    ): Path {
                        val dx = cos(angle).toFloat()
                        val dy = sin(angle).toFloat()
                        val nx = -dy
                        val ny = dx
                        val tip = Offset(origin.x + dx * length, origin.y + dy * length)
                        val base = Offset(origin.x - dx * halfBase * 0.5f, origin.y - dy * halfBase * 0.5f)
                        return Path().apply {
                            moveTo(base.x + nx * halfBase, base.y + ny * halfBase)
                            lineTo(tip.x, tip.y)
                            lineTo(base.x - nx * halfBase, base.y - ny * halfBase)
                            lineTo(base.x, base.y)
                            close()
                        }
                    }

                    val minuteLength = dialRadius * 0.68f
                    val hourLength = dialRadius * 0.46f
                    val minuteHalfBase = with(density) { 2.3.dp.toPx() }
                    val hourHalfBase = with(density) { 3.1.dp.toPx() }
                    val shadowOrigin = center + Offset(0f, shadowOffset)

                    drawPath(
                        handPath(shadowOrigin, minuteAngle, minuteLength, minuteHalfBase),
                        color = shadow,
                    )
                    drawPath(
                        handPath(shadowOrigin, hourAngle, hourLength, hourHalfBase),
                        color = shadow,
                    )
                    drawPath(
                        handPath(center, minuteAngle, minuteLength, minuteHalfBase),
                        color = ink,
                    )
                    drawPath(
                        handPath(center, hourAngle, hourLength, hourHalfBase),
                        color = ink,
                    )

                    drawCircle(
                        color = tokens.accent,
                        radius = with(density) { 3.8.dp.toPx() },
                        center = center,
                    )
                    drawCircle(
                        color = ink,
                        radius = with(density) { 1.2.dp.toPx() },
                        center = center,
                    )
                }
                if (tokens.date != null) {
                    Spacer(Modifier.height(tokens.spacingDp.dp))
                    StormlineDateBar(time = time, tokens = tokens)
                }
            }
        }
    }
}

@Composable
private fun StormlineDateBar(time: ClockTimeState, tokens: ClockTokens) {
    val date = tokens.date ?: return
    val style = rememberClockTextStyle(
        tokens = tokens,
        fontFamily = date.fontFamily,
        fontWeight = date.fontWeight,
        fontSizeSp = date.fontSizeSp,
        letterSpacingSp = date.letterSpacingSp,
        lineHeightSp = date.lineHeightSp,
        alpha = date.alpha,
        shadowSpec = date.textShadow ?: tokens.textShadow,
    )
    val alignment = when {
        tokens.alignment == ClockAlignment.Center -> Alignment.CenterHorizontally
        tokens.mirrored -> Alignment.End
        else -> Alignment.Start
    }
    val ruleWidth = (118f * tokens.sizeScale).coerceAtLeast(64f)
    val sunrise = tokens.telemetry.sunriseMillis
    val sunset = tokens.telemetry.sunsetMillis
    Column(horizontalAlignment = alignment) {
        Row(
            modifier = Modifier.width(ruleWidth.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (sunrise != null) SunTickMarker(rising = true)
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(tokens.color.copy(alpha = 0.42f * tokens.alpha)),
            )
            if (sunset != null) SunTickMarker(rising = false)
        }
        Spacer(Modifier.height((4f * tokens.sizeScale).dp))
        Text(
            text = date.displayText(time),
            style = style,
            color = tokens.color.copy(alpha = tokens.color.alpha * date.alpha),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.clockDateInteraction(),
        )
    }
}

/** Tiny amber sunrise/sunset tick: a triangle above or below the hairline. */
@Composable
private fun SunTickMarker(rising: Boolean) {
    val description = axylString(if (rising) R.string.sunrise else R.string.sunset)
    Canvas(
        modifier = Modifier
            .size(width = 7.dp, height = 8.dp)
            .semantics { contentDescription = description },
    ) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (rising) {
                moveTo(w / 2f, 0f)
                lineTo(w, h * 0.8f)
                lineTo(0f, h * 0.8f)
            } else {
                moveTo(w / 2f, h)
                lineTo(w, h * 0.2f)
                lineTo(0f, h * 0.2f)
            }
            close()
        }
        drawPath(path, color = Tuning.TelemetryAmber)
    }
}
