package dev.axyl.launcher.ui.clock

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.clock.ClockTimeState
import dev.axyl.launcher.data.ClockAlignment
import dev.axyl.launcher.data.ClockStyleIds

/**
 * The original Home clock, preserved at its measured coordinates, type sizes and optical date
 * offset. Its typeface still follows the launcher font (monospace when Mono is selected).
 */
object TerminalClockStyle : ClockStyle {
    override val id: String = ClockStyleIds.TERMINAL
    override val displayName: String = "Terminal"
    override val subtitle: String = "The original measured clock"

    override fun tokens(input: ClockTokenInput): ClockTokens {
        val viewport = input.viewport
        val prefs = input.preferences
        val s = prefs.sizeScale
        val alignment = prefs.alignment
        val startAligned = alignment == ClockAlignment.Start
        val portraitDateInset = if (viewport.landscape || !startAligned) 0f else {
            (Tuning.DateLeftDp - Tuning.ClockLeftDp) * s
        }
        val date = input.launcherFont
        val shadow = ClockTextShadow(
            offsetXDp = 0f,
            offsetYDp = Tuning.TextShadowOffsetYDp,
            blurDp = Tuning.TextShadowBlurDp,
            color = Tuning.TextShadow,
        )
        val timeSize = Tuning.ClockFontSizeSp * s
        val dateSize = Tuning.DateFontSizeSp * s
        val gap = (if (viewport.landscape) {
            Tuning.LandscapeDateTopDp - Tuning.LandscapeClockTopDp
        } else {
            Tuning.DateTopDp - Tuning.ClockTopDp
        }) * s
        return ClockTokens(
            fontFamily = input.launcherFont,
            fontWeight = FontWeight.Normal,
            fontSizeSp = timeSize,
            letterSpacingSp = 0f,
            lineHeightSp = timeSize * 1.2f,
            color = Tuning.TextPrimary,
            alpha = 1f,
            textShadow = shadow,
            spacingDp = gap,
            alignment = alignment,
            accent = input.accent,
            mirrored = viewport.mirrored,
            date = if (prefs.showDate) {
                ClockDateTokens(
                    fontFamily = date,
                    fontWeight = FontWeight.Medium,
                    fontSizeSp = dateSize,
                    letterSpacingSp = 0f,
                    lineHeightSp = dateSize * 1.25f,
                    alpha = 1f,
                    insetDp = portraitDateInset,
                    gapDp = gap,
                    textShadow = shadow,
                )
            } else {
                null
            },
            scrim = null,
            fontFeatureSettings = "tnum",
            cursorAnimates = false,
            sizeScale = s,
        )
    }

    @Composable
    override fun Render(time: ClockTimeState, tokens: ClockTokens) {
        RenderMeasuredClock(time, tokens)
    }
}

/** Shared measured-layout renderer for Terminal and the hidden legacy weight presets. */
@Composable
internal fun RenderMeasuredClock(time: ClockTimeState, tokens: ClockTokens) {
    val viewport = LocalClockViewport.current
    val s = tokens.sizeScale
    val date = tokens.date
    val shadow = rememberClockShadow(tokens.date?.textShadow ?: tokens.textShadow)
    val timeStyle = TextStyle(
        color = tokens.color.copy(alpha = tokens.alpha),
        fontFamily = tokens.fontFamily,
        fontSize = tokens.fontSizeSp.sp,
        fontWeight = tokens.fontWeight,
        letterSpacing = tokens.letterSpacingSp.sp,
        shadow = shadow,
        fontFeatureSettings = tokens.fontFeatureSettings,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val dateStyle = date?.let {
        TextStyle(
            color = tokens.color.copy(alpha = it.alpha),
            fontFamily = it.fontFamily,
            fontSize = it.fontSizeSp.sp,
            fontWeight = it.fontWeight,
            letterSpacing = it.letterSpacingSp.sp,
            shadow = shadow,
            fontFeatureSettings = tokens.fontFeatureSettings,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }

    val localBaseTop = if (viewport.landscape) {
        Tuning.LandscapeClockTopDp
    } else {
        Tuning.ClockTopDp - viewport.slotTopDp
    }
    // Non-default sizes grow upward into the empty space above the measured block so the
    // date keeps its position above Favorites. At 1.0 this term is zero.
    val growthLift = (s - 1f) * 80f
    val topDp = (localBaseTop - growthLift).coerceAtLeast(0f)
    val center = tokens.alignment == ClockAlignment.Center

    val group: @Composable () -> Unit = {
        TerminalGroup(
            timeText = time.timeText,
            dateText = date?.displayText(time),
            timeStyle = timeStyle,
            dateStyle = dateStyle,
            dateTopDp = date?.gapDp ?: 0f,
            dateInsetDp = date?.insetDp ?: 0f,
            center = center,
            mirrored = tokens.mirrored,
        )
    }

    if (center) {
        ClockFitBox(
            alignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topDp.dp),
        ) {
            group()
        }
    } else if (tokens.mirrored) {
        val slotRight = viewport.slotLeftDp + viewport.widthDp
        val anchor = viewport.windowWidthDp - Tuning.ClockLeftDp
        val endInset = (slotRight - anchor).coerceAtLeast(0f)
        ClockFitBox(
            alignment = Alignment.TopEnd,
            modifier = Modifier
                .fillMaxSize()
                .padding(end = endInset.dp, top = topDp.dp),
        ) {
            group()
        }
    } else {
        val anchorX = (if (viewport.landscape) 0f else Tuning.ClockLeftDp - viewport.slotLeftDp)
            .coerceAtLeast(0f)
        ClockFitBox(
            alignment = Alignment.TopStart,
            modifier = Modifier
                .fillMaxSize()
                .padding(start = anchorX.dp, top = topDp.dp),
        ) {
            group()
        }
    }
}

/** Exact current geometry: absolute date top, optical date inset, no invented line height. */
@Composable
private fun TerminalGroup(
    timeText: String,
    dateText: String?,
    timeStyle: TextStyle,
    dateStyle: TextStyle?,
    dateTopDp: Float,
    dateInsetDp: Float,
    center: Boolean,
    mirrored: Boolean,
) {
    Layout(
        content = {
            Text(
                text = timeText,
                style = timeStyle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.clockTimeInteraction(),
            )
            if (dateText != null && dateStyle != null) {
                Text(
                    text = dateText,
                    style = dateStyle,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clockDateInteraction(),
                )
            }
        },
    ) { measurables, _ ->
        val timePlaceable = measurables[0].measure(Constraints())
        val datePlaceable = measurables.getOrNull(1)?.measure(Constraints())
        val insetPx = dateInsetDp.dp.roundToPx()
        val dateTopPx = dateTopDp.dp.roundToPx()
        val dateWidth = datePlaceable?.width ?: 0
        val width = when {
            datePlaceable == null -> timePlaceable.width
            center -> maxOf(timePlaceable.width, dateWidth)
            else -> maxOf(timePlaceable.width, dateWidth + insetPx)
        }
        val height = if (datePlaceable == null) {
            timePlaceable.height
        } else {
            maxOf(timePlaceable.height, dateTopPx + datePlaceable.height)
        }
        layout(width, height) {
            val timeX = when {
                center -> (width - timePlaceable.width) / 2
                mirrored -> width - timePlaceable.width
                else -> 0
            }
            timePlaceable.placeRelative(timeX, 0)
            if (datePlaceable != null) {
                val dateX = when {
                    center -> (width - datePlaceable.width) / 2
                    mirrored -> width - datePlaceable.width - insetPx
                    else -> insetPx
                }
                datePlaceable.placeRelative(dateX, dateTopPx)
            }
        }
    }
}
