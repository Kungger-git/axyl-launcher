package dev.axyl.launcher.ui.clock

import dev.axyl.launcher.R
import dev.axyl.launcher.ui.axylString

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.clock.ClockTimeState
import dev.axyl.launcher.data.ClockAlignment
import dev.axyl.launcher.data.ClockStyleIds
import dev.axyl.launcher.ui.Nunito
import dev.axyl.launcher.ui.PromptMono

/** Brutalist split-flap numerals on a restrained obsidian plate with a 1 dp rule. */
object SplitClockStyle : ClockStyle {
    override val id: String = ClockStyleIds.SPLIT
    override val displayName: String = "Split numeral"
    override val subtitle: String = "Brutalist tabular split-flap"

    override fun tokens(input: ClockTokenInput): ClockTokens {
        val s = input.preferences.sizeScale
        val timeSize = 54f * s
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
                letterSpacingSp = 2.4f * s,
                lineHeightSp = dateSize * 1.35f,
                alpha = 0.92f,
                uppercase = true,
                insetDp = 1f,
                gapDp = 8f * s,
                textShadow = shadow,
            )
        } else {
            null
        }
        return ClockTokens(
            fontFamily = PromptMono,
            fontWeight = FontWeight.Normal,
            fontSizeSp = timeSize,
            letterSpacingSp = -1.2f * s,
            lineHeightSp = 62f * s,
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
    val splitDescription = axylString(R.string.clock_time_accessibility, axylString(R.string.clock_style_name_split), time.timeText)
        val timeStyle = rememberClockTextStyle(tokens)
        val alignment = when {
            tokens.alignment == ClockAlignment.Center -> Alignment.CenterHorizontally
            tokens.mirrored -> Alignment.End
            else -> Alignment.Start
        }
        ClockStyledContent(tokens) {
            Column(horizontalAlignment = alignment) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .semantics { contentDescription = splitDescription }
                        .clockTimeInteraction(),
                ) {
                    SplitFlapCell(text = time.paddedHour, tokens = tokens, style = timeStyle)
                    Text(
                        text = ":",
                        style = timeStyle,
                        color = tokens.accent.copy(alpha = 0.9f),
                        maxLines = 1,
                        softWrap = false,
                    )
                    SplitFlapCell(text = time.paddedMinute, tokens = tokens, style = timeStyle)
                }
                if (tokens.date != null) {
                    Spacer(Modifier.height(tokens.spacingDp.dp))
                    ClockDateLine(time = time, tokens = tokens)
                }
            }
        }
    }
}

@Composable
private fun SplitFlapCell(
    text: String,
    tokens: ClockTokens,
    style: androidx.compose.ui.text.TextStyle,
) {
    val density = LocalDensity.current
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(Tuning.TelemetryObsidian.copy(alpha = 0.14f))
            .border(
                width = 1.dp,
                color = tokens.color.copy(alpha = 0.24f * tokens.alpha),
                shape = shape,
            )
            .drawBehind {
                drawLine(
                    color = tokens.color.copy(alpha = 0.14f * tokens.alpha),
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = with(density) { 1.dp.toPx() },
                )
            }
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = style,
            color = tokens.color.copy(alpha = tokens.color.alpha * tokens.alpha),
            maxLines = 1,
            softWrap = false,
        )
    }
}
