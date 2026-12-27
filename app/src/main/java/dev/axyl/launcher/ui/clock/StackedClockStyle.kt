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
import dev.axyl.launcher.data.ClockAlignment
import dev.axyl.launcher.data.ClockStyleIds
import dev.axyl.launcher.ui.Nunito

/** Oversized stacked hour/minute treatment with a compact tracked label beneath. */
object StackedClockStyle : ClockStyle {
    override val id: String = ClockStyleIds.STACKED
    override val displayName: String = "Stacked"
    override val subtitle: String = "Two-line poster numerals"

    override fun tokens(input: ClockTokenInput): ClockTokens {
        val s = input.preferences.sizeScale
        val timeSize = 74f * s
        val dateSize = 11.5f * s
        val shadow = ClockTextShadow(
            offsetXDp = 0f,
            offsetYDp = 2.5f,
            blurDp = 9f,
            color = Color.Black.copy(alpha = 0.55f),
        )
        val date = if (input.preferences.showDate) {
            ClockDateTokens(
                fontFamily = Nunito,
                fontWeight = FontWeight.Bold,
                fontSizeSp = dateSize,
                letterSpacingSp = 2.4f * s,
                lineHeightSp = dateSize * 1.3f,
                alpha = 0.94f,
                uppercase = true,
                insetDp = 1f,
                gapDp = 6f * s,
                textShadow = shadow,
            )
        } else {
            null
        }
        return ClockTokens(
            fontFamily = Nunito,
            fontWeight = FontWeight.Black,
            fontSizeSp = timeSize,
            letterSpacingSp = -1.4f * s,
            lineHeightSp = 64f * s,
            color = Tuning.TextPrimary,
            alpha = 1f,
            textShadow = shadow,
            spacingDp = 4f * s,
            alignment = input.preferences.alignment,
            accent = input.accent,
            mirrored = input.viewport.mirrored,
            date = date,
            scrim = ClockScrim(alpha = 0.18f, paddingDp = 14f),
            fontFeatureSettings = "tnum",
            cursorAnimates = false,
            sizeScale = s,
        )
    }

    @Composable
    override fun Render(time: ClockTimeState, tokens: ClockTokens) {
        val timeStyle = rememberClockTextStyle(tokens)
        val alignment = when {
            tokens.alignment == ClockAlignment.Center -> Alignment.CenterHorizontally
            tokens.mirrored -> Alignment.End
            else -> Alignment.Start
        }
        ClockStyledContent(tokens) {
            Column(horizontalAlignment = alignment) {
                Text(
                    text = time.paddedHour,
                    style = timeStyle,
                    color = tokens.color,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clockTimeInteraction(),
                )
                Text(
                    text = time.paddedMinute,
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
