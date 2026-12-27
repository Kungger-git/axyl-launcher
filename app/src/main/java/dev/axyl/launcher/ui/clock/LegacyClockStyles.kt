package dev.axyl.launcher.ui.clock

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.clock.ClockTimeState
import dev.axyl.launcher.data.ClockStyleIds

/**
 * Pre-registry Clock Style presets. Existing installs that picked Bold, Light or Wide keep
 * rendering exactly these weights; they are intentionally hidden from the new picker.
 */
class LegacyClockStyle private constructor(
    override val id: String,
    override val displayName: String,
    private val weight: FontWeight,
    private val sizeSp: Float,
    private val letterSpacingSp: Float,
    private val alpha: Float,
) : ClockStyle {
    override val subtitle: String = "Legacy preset"
    override val showInPicker: Boolean = false

    override fun tokens(input: ClockTokenInput): ClockTokens {
        val base = TerminalClockStyle.tokens(input)
        val s = input.preferences.sizeScale
        val size = sizeSp * s
        return base.copy(
            fontWeight = weight,
            fontSizeSp = size,
            letterSpacingSp = letterSpacingSp * s,
            alpha = alpha,
            lineHeightSp = size * 1.2f,
        )
    }

    @Composable
    override fun Render(time: ClockTimeState, tokens: ClockTokens) {
        RenderMeasuredClock(time, tokens)
    }

    companion object {
        val Bold = LegacyClockStyle(
            id = ClockStyleIds.BOLD,
            displayName = "Bold",
            weight = FontWeight.Bold,
            sizeSp = Tuning.ClockFontSizeSp,
            letterSpacingSp = 0f,
            alpha = 1f,
        )
        val Light = LegacyClockStyle(
            id = ClockStyleIds.LIGHT,
            displayName = "Light",
            weight = FontWeight.Light,
            sizeSp = Tuning.ClockFontSizeSp,
            letterSpacingSp = 0f,
            alpha = 0.94f,
        )
        val Wide = LegacyClockStyle(
            id = ClockStyleIds.WIDE,
            displayName = "Wide",
            weight = FontWeight.SemiBold,
            sizeSp = Tuning.ClockWideFontSizeSp,
            letterSpacingSp = Tuning.ClockWideLetterSpacingSp,
            alpha = 1f,
        )
    }
}
