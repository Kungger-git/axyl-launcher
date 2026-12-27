package dev.axyl.launcher.ui.clock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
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
import kotlin.math.sin

/** Minimal analog dial with no numerals: thin ring, two hands, accent hub. */
object AnalogClockStyle : ClockStyle {
    override val id: String = ClockStyleIds.ANALOG
    override val displayName: String = "Analog minimal"
    override val subtitle: String = "Quiet analog dial"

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
                letterSpacingSp = 2.2f * s,
                lineHeightSp = dateSize * 1.35f,
                alpha = 0.92f,
                uppercase = true,
                insetDp = 0f,
                gapDp = 6f * s,
                textShadow = shadow,
            )
        } else {
            null
        }
        return ClockTokens(
            fontFamily = Nunito,
            fontWeight = FontWeight.SemiBold,
            fontSizeSp = dateSize,
            letterSpacingSp = 2.2f * s,
            lineHeightSp = dateSize * 1.35f,
            color = Tuning.TextPrimary,
            alpha = 1f,
            textShadow = shadow,
            spacingDp = 6f * s,
            alignment = input.preferences.alignment,
            accent = input.accent,
            mirrored = input.viewport.mirrored,
            date = date,
            scrim = ClockScrim(alpha = 0.2f, paddingDp = 18f),
            fontFeatureSettings = "tnum",
            cursorAnimates = false,
            sizeScale = s,
        )
    }

    @Composable
    override fun Render(time: ClockTimeState, tokens: ClockTokens) {
        val viewport = LocalClockViewport.current
        val density = LocalDensity.current
        val dateHeight = if (tokens.date != null) (tokens.date.fontSizeSp * 1.35f + tokens.spacingDp) else 0f
        val maxDiameter = min(176f * tokens.sizeScale, viewport.heightDp - dateHeight - 8f)
        val diameter = maxDiameter.coerceAtLeast(48f)
        val alignment = when {
            tokens.alignment == ClockAlignment.Center -> Alignment.CenterHorizontally
            tokens.mirrored -> Alignment.End
            else -> Alignment.Start
        }
        ClockStyledContent(tokens) {
            Column(horizontalAlignment = alignment) {
                Canvas(
                    modifier = Modifier
                        .size(diameter.dp)
                        .clockTimeInteraction(),
                ) {
                    val w = size.width
                    val h = size.height
                    val center = Offset(w / 2f, h / 2f)
                    val radius = min(w, h) / 2f - with(density) { 3.dp.toPx() }
                    val ring = with(density) { 1.6.dp.toPx() }
                    val shadowOffset = with(density) { 1.6.dp.toPx() }
                    val ink = tokens.color.copy(alpha = tokens.alpha)
                    val shadow = Color.Black.copy(alpha = 0.32f)

                    // Soft offset ring shadow for light wallpapers.
                    drawCircle(
                        color = shadow,
                        radius = radius,
                        center = center + Offset(0f, shadowOffset),
                        style = Stroke(width = ring * 1.4f),
                    )
                    drawCircle(
                        color = ink.copy(alpha = 0.82f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = ring),
                    )

                    // Twelve minimal hour pips.
                    for (i in 0 until 12) {
                        val angle = (i * 30f - 90f) * (PI / 180f)
                        val pipRadius = if (i % 3 == 0) radius * 0.055f else radius * 0.032f
                        val dist = radius * 0.84f
                        val pos = Offset(
                            center.x + cos(angle).toFloat() * dist,
                            center.y + sin(angle).toFloat() * dist,
                        )
                        drawCircle(
                            color = ink.copy(alpha = if (i % 3 == 0) 0.72f else 0.42f),
                            radius = pipRadius,
                            center = pos,
                        )
                    }

                    val minuteAngle = (time.minute * 6f - 90f) * (PI / 180f)
                    val hourAngle = ((time.hour % 12 + time.minute / 60f) * 30f - 90f) * (PI / 180f)
                    fun handEnd(angle: Double, length: Float): Offset = Offset(
                        center.x + cos(angle).toFloat() * radius * length,
                        center.y + sin(angle).toFloat() * radius * length,
                    )

                    val minuteEnd = handEnd(minuteAngle, 0.72f)
                    val hourEnd = handEnd(hourAngle, 0.48f)
                    val minuteStroke = with(density) { 2.4.dp.toPx() }
                    val hourStroke = with(density) { 4.2.dp.toPx() }

                    // Hand shadows.
                    drawLine(
                        color = shadow,
                        start = center + Offset(0f, shadowOffset),
                        end = minuteEnd + Offset(0f, shadowOffset),
                        strokeWidth = minuteStroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = shadow,
                        start = center + Offset(0f, shadowOffset),
                        end = hourEnd + Offset(0f, shadowOffset),
                        strokeWidth = hourStroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = ink,
                        start = center,
                        end = minuteEnd,
                        strokeWidth = minuteStroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = ink,
                        start = center,
                        end = hourEnd,
                        strokeWidth = hourStroke,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = tokens.accent,
                        radius = with(density) { 4.2.dp.toPx() },
                        center = center,
                    )
                    drawCircle(
                        color = ink,
                        radius = with(density) { 1.5.dp.toPx() },
                        center = center,
                    )
                }
                if (tokens.date != null) {
                    Spacer(Modifier.height(tokens.spacingDp.dp))
                    ClockDateLine(time = time, tokens = tokens)
                }
            }
        }
    }
}
