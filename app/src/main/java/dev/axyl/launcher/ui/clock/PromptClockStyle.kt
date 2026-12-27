package dev.axyl.launcher.ui.clock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.clock.ClockTimeState
import dev.axyl.launcher.data.ClockAlignment
import dev.axyl.launcher.data.ClockStyleIds
import dev.axyl.launcher.ui.PromptMono
import kotlinx.coroutines.delay

/** Terminal-emulator prompt with a blinking block cursor (paused while not visible). */
object PromptClockStyle : ClockStyle {
    override val id: String = ClockStyleIds.PROMPT
    override val displayName: String = "Prompt"
    override val subtitle: String = "Monospace command prompt"

    override fun tokens(input: ClockTokenInput): ClockTokens {
        val s = input.preferences.sizeScale
        val timeSize = 38f * s
        val dateSize = 11.5f * s
        val shadow = ClockTextShadow(
            offsetXDp = 0f,
            offsetYDp = 2f,
            blurDp = 8f,
            color = Color.Black.copy(alpha = 0.55f),
        )
        val date = if (input.preferences.showDate) {
            ClockDateTokens(
                fontFamily = PromptMono,
                fontWeight = FontWeight.Normal,
                fontSizeSp = dateSize,
                letterSpacingSp = 1.1f * s,
                lineHeightSp = dateSize * 1.35f,
                alpha = 0.88f,
                uppercase = true,
                insetDp = 0f,
                gapDp = 7f * s,
                textShadow = shadow,
            )
        } else {
            null
        }
        return ClockTokens(
            fontFamily = PromptMono,
            fontWeight = FontWeight.Normal,
            fontSizeSp = timeSize,
            letterSpacingSp = 0f,
            lineHeightSp = 44f * s,
            color = Tuning.TextPrimary,
            alpha = 1f,
            textShadow = shadow,
            spacingDp = 8f * s,
            alignment = input.preferences.alignment,
            accent = input.accent,
            mirrored = input.viewport.mirrored,
            date = date,
            scrim = ClockScrim(alpha = 0.24f, paddingDp = 16f),
            fontFeatureSettings = "tnum",
            cursorAnimates = true,
            sizeScale = s,
        )
    }

    @Composable
    override fun Render(time: ClockTimeState, tokens: ClockTokens) {
        val timeStyle = rememberClockTextStyle(tokens)
        val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
        val active = tokens.cursorAnimates &&
            lifecycleState.isAtLeast(Lifecycle.State.STARTED)
        val cursorAlpha = rememberBlinkingCursor(active)
        val density = LocalDensity.current
        val cursorWidth = with(density) { (tokens.fontSizeSp * 0.52f).sp.toDp() }
        val cursorHeight = with(density) { (tokens.fontSizeSp * 0.86f).sp.toDp() }
        val alignment = when {
            tokens.alignment == ClockAlignment.Center -> Alignment.CenterHorizontally
            tokens.mirrored -> Alignment.End
            else -> Alignment.Start
        }
        ClockStyledContent(tokens) {
            Column(horizontalAlignment = alignment) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clockTimeInteraction(),
                ) {
                    Text(
                        text = "> ",
                        style = timeStyle,
                        color = tokens.accent,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = time.timeText,
                        style = timeStyle,
                        color = tokens.color,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Spacer(Modifier.width(2f.dp))
                    Box(
                        modifier = Modifier
                            .size(width = cursorWidth, height = cursorHeight)
                            .background(tokens.color.copy(alpha = 0.9f * cursorAlpha)),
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

@Composable
private fun rememberBlinkingCursor(active: Boolean): Float {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(active) {
        visible = true
        if (!active) return@LaunchedEffect
        while (true) {
            delay(530)
            visible = !visible
        }
    }
    return if (visible) 1f else 0f
}
