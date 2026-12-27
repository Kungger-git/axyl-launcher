package dev.axyl.launcher.ui.clock

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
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

/** Airy light-weight treatment with generous tracking. */
object ThinClockStyle : ClockStyle {
    override val id: String = ClockStyleIds.THIN
    override val displayName: String = "Thin"
    override val subtitle: String = "Light strokes, wide tracking"

    override fun tokens(input: ClockTokenInput): ClockTokens {
        val s = input.preferences.sizeScale
        val timeSize = 64f * s
        val dateSize = 11f * s
        val shadow = ClockTextShadow(
            offsetXDp = 0f,
            offsetYDp = 2f,
            blurDp = 10f,
            color = Color.Black.copy(alpha = 0.5f),
        )
        val date = if (input.preferences.showDate) {
            ClockDateTokens(
                fontFamily = Nunito,
                fontWeight = FontWeight.Light,
                fontSizeSp = dateSize,
                letterSpacingSp = 2.8f * s,
                lineHeightSp = dateSize * 1.35f,
                alpha = 0.9f,
                uppercase = true,
                insetDp = 1f,
                gapDp = 8f * s,
                textShadow = shadow,
            )
        } else {
            null
        }
        return ClockTokens(
            fontFamily = Nunito,
            fontWeight = FontWeight.ExtraLight,
            fontSizeSp = timeSize,
            letterSpacingSp = 2.5f * s,
            lineHeightSp = 66f * s,
            color = Tuning.TextPrimary,
            alpha = 0.96f,
            textShadow = shadow,
            spacingDp = 6f * s,
            alignment = input.preferences.alignment,
            accent = input.accent,
            mirrored = input.viewport.mirrored,
            date = date,
            scrim = ClockScrim(alpha = 0.16f, paddingDp = 16f),
            fontFeatureSettings = "tnum",
            cursorAnimates = false,
            sizeScale = s,
        )
    }

    @Composable
    override fun Render(time: ClockTimeState, tokens: ClockTokens) {
        val alignment = when {
            tokens.alignment == ClockAlignment.Center -> Alignment.CenterHorizontally
            tokens.mirrored -> Alignment.End
            else -> Alignment.Start
        }
        ClockStyledContent(tokens) {
            Column(horizontalAlignment = alignment) {
                ClockTimeLine(
                    text = time.timeText,
                    tokens = tokens,
                    textAlign = tokens.dateAlignment(),
                )
                if (tokens.date != null) {
                    Spacer(Modifier.height(tokens.spacingDp.dp))
                    ClockDateLine(time = time, tokens = tokens)
                }
            }
        }
    }
}
