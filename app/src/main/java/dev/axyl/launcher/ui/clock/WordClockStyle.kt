package dev.axyl.launcher.ui.clock

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.clock.ClockTimeState
import dev.axyl.launcher.clock.ClockWordFormatter
import dev.axyl.launcher.data.ClockAlignment
import dev.axyl.launcher.data.ClockStyleIds
import dev.axyl.launcher.ui.Nunito

/** Spelled-out hour and minute in two calm lines. */
object WordClockStyle : ClockStyle {
    override val id: String = ClockStyleIds.WORD
    override val displayName: String = "Word clock"
    override val subtitle: String = "The time written in words"

    override fun tokens(input: ClockTokenInput): ClockTokens {
        val s = input.preferences.sizeScale
        val timeSize = 34f * s
        val dateSize = 12f * s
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
                letterSpacingSp = 0.4f * s,
                lineHeightSp = dateSize * 1.35f,
                alpha = 0.92f,
                insetDp = 1f,
                gapDp = 8f * s,
                textShadow = shadow,
            )
        } else {
            null
        }
        return ClockTokens(
            fontFamily = Nunito,
            fontWeight = FontWeight.SemiBold,
            fontSizeSp = timeSize,
            letterSpacingSp = -0.4f * s,
            lineHeightSp = 31f * s,
            color = Tuning.TextPrimary,
            alpha = 1f,
            textShadow = shadow,
            spacingDp = 8f * s,
            alignment = input.preferences.alignment,
            accent = input.accent,
            mirrored = input.viewport.mirrored,
            date = date,
            scrim = ClockScrim(alpha = 0.22f, paddingDp = 18f),
            fontFeatureSettings = "tnum",
            cursorAnimates = false,
            sizeScale = s,
        )
    }

    @Composable
    override fun Render(time: ClockTimeState, tokens: ClockTokens) {
        val words = ClockWordFormatter.words(time)
        val timeStyle = rememberClockTextStyle(tokens, color = tokens.color)
        val alignment = when {
            tokens.alignment == ClockAlignment.Center -> Alignment.CenterHorizontally
            tokens.mirrored -> Alignment.End
            else -> Alignment.Start
        }
        ClockStyledContent(tokens) {
            Column(horizontalAlignment = alignment) {
                Text(
                    text = words.hour,
                    style = timeStyle,
                    color = tokens.color,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clockTimeInteraction(),
                )
                Text(
                    text = words.minute,
                    style = timeStyle,
                    color = tokens.color,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clockTimeInteraction(),
                )
                if (tokens.date != null) {
                    Spacer(Modifier.height(tokens.spacingDp.dp))
                    ClockDateLine(time = time, tokens = tokens)
                }
            }
        }
    }
}
