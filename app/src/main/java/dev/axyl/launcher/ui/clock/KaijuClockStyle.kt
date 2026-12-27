package dev.axyl.launcher.ui.clock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import dev.axyl.launcher.ui.Anton
import dev.axyl.launcher.ui.Nunito

/** Condensed poster lettering: massive Anton numerals, accent rule, loud tracked date. */
object KaijuClockStyle : ClockStyle {
    override val id: String = ClockStyleIds.KAIJU
    override val displayName: String = "Kaiju poster"
    override val subtitle: String = "Condensed blockbuster type"

    override fun tokens(input: ClockTokenInput): ClockTokens {
        val s = input.preferences.sizeScale
        val timeSize = 76f * s
        val dateSize = 11.5f * s
        val shadow = ClockTextShadow(
            offsetXDp = 0f,
            offsetYDp = 3f,
            blurDp = 12f,
            color = Color.Black.copy(alpha = 0.6f),
        )
        val date = if (input.preferences.showDate) {
            ClockDateTokens(
                fontFamily = Nunito,
                fontWeight = FontWeight.ExtraBold,
                fontSizeSp = dateSize,
                letterSpacingSp = 3f * s,
                lineHeightSp = dateSize * 1.35f,
                alpha = 0.96f,
                uppercase = true,
                insetDp = 1f,
                gapDp = 6f * s,
                textShadow = shadow,
            )
        } else {
            null
        }
        return ClockTokens(
            fontFamily = Anton,
            fontWeight = FontWeight.Normal,
            fontSizeSp = timeSize,
            letterSpacingSp = 0.5f * s,
            lineHeightSp = 78f * s,
            color = Tuning.TextPrimary,
            alpha = 1f,
            textShadow = shadow,
            spacingDp = 5f * s,
            alignment = input.preferences.alignment,
            accent = input.accent,
            mirrored = input.viewport.mirrored,
            date = date,
            scrim = ClockScrim(alpha = 0.26f, paddingDp = 18f),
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
                    text = time.timeText,
                    style = timeStyle,
                    color = tokens.color,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clockTimeInteraction(),
                )
                Spacer(Modifier.height(tokens.spacingDp.dp))
                Box(
                    modifier = Modifier
                        .width(48f.dp)
                        .height(3f.dp)
                        .background(tokens.accent),
                )
                if (tokens.date != null) {
                    Spacer(Modifier.height(tokens.spacingDp.dp))
                    ClockDateLine(time = time, tokens = tokens)
                }
            }
        }
    }
}
