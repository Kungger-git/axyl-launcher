package dev.axyl.launcher.ui.clock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import dev.axyl.launcher.ui.PlayfairDisplay

/** Magazine serif clock with a small accent rule over the tracked date line. */
object EditorialClockStyle : ClockStyle {
    override val id: String = ClockStyleIds.EDITORIAL
    override val displayName: String = "Editorial"
    override val subtitle: String = "Playfair Display serif"

    override fun tokens(input: ClockTokenInput): ClockTokens {
        val s = input.preferences.sizeScale
        val timeSize = 66f * s
        val dateSize = 11.5f * s
        val shadow = ClockTextShadow(
            offsetXDp = 0f,
            offsetYDp = 2.2f,
            blurDp = 8f,
            color = Color.Black.copy(alpha = 0.52f),
        )
        val date = if (input.preferences.showDate) {
            ClockDateTokens(
                fontFamily = PlayfairDisplay,
                fontWeight = FontWeight.SemiBold,
                fontSizeSp = dateSize,
                letterSpacingSp = 2f * s,
                lineHeightSp = dateSize * 1.35f,
                alpha = 0.95f,
                uppercase = true,
                insetDp = 2f,
                gapDp = 4f * s,
                textShadow = shadow,
            )
        } else {
            null
        }
        return ClockTokens(
            fontFamily = PlayfairDisplay,
            fontWeight = FontWeight.Medium,
            fontSizeSp = timeSize,
            letterSpacingSp = -0.5f * s,
            lineHeightSp = 70f * s,
            color = Tuning.TextPrimary,
            alpha = 1f,
            textShadow = shadow,
            spacingDp = 4f * s,
            alignment = input.preferences.alignment,
            accent = input.accent,
            mirrored = input.viewport.mirrored,
            date = date,
            scrim = ClockScrim(alpha = 0.2f, paddingDp = 16f),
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
                androidx.compose.material3.Text(
                    text = time.timeText,
                    style = timeStyle,
                    color = tokens.color,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clockTimeInteraction(),
                )
                if (tokens.date != null) {
                    Spacer(Modifier.height(tokens.spacingDp.dp))
                    Box(
                        modifier = Modifier
                            .width(26f.dp)
                            .height(1.5f.dp)
                            .background(tokens.accent.copy(alpha = 0.9f)),
                    )
                    Spacer(Modifier.height((tokens.spacingDp + 1f).dp))
                    ClockDateLine(time = time, tokens = tokens)
                }
            }
        }
    }
}
