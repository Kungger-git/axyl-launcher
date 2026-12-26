package dev.axyl.launcher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.ClockText
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.data.ClockStyle

data class ClockStyleSpec(
    val fontSizeSp: Float,
    val weight: FontWeight,
    val letterSpacingSp: Float,
    val alpha: Float = 1f,
)

fun clockStyleSpec(style: ClockStyle): ClockStyleSpec = when (style) {
    ClockStyle.Classic -> ClockStyleSpec(
        fontSizeSp = Tuning.ClockFontSizeSp,
        weight = FontWeight.Normal,
        letterSpacingSp = 0f,
    )
    ClockStyle.Bold -> ClockStyleSpec(
        fontSizeSp = Tuning.ClockFontSizeSp,
        weight = FontWeight.Bold,
        letterSpacingSp = 0f,
    )
    ClockStyle.Light -> ClockStyleSpec(
        fontSizeSp = Tuning.ClockFontSizeSp,
        weight = FontWeight.Light,
        letterSpacingSp = 0f,
        alpha = 0.94f,
    )
    ClockStyle.Wide -> ClockStyleSpec(
        fontSizeSp = Tuning.ClockWideFontSizeSp,
        weight = FontWeight.SemiBold,
        letterSpacingSp = Tuning.ClockWideLetterSpacingSp,
    )
}

@Composable
fun ClockWidget(
    clock: ClockText,
    metrics: HomeMetrics,
    clockStyle: ClockStyle,
    showDate: Boolean,
    modifier: Modifier = Modifier,
) {
    val shadow = rememberAxylShadow()
    val spec = clockStyleSpec(clockStyle)
    val timeStyle = remember(metrics, shadow, spec) {
        TextStyle(
            color = Tuning.TextPrimary.copy(alpha = spec.alpha),
            fontFamily = metrics.fontFamily,
            fontSize = metrics.sp(spec.fontSizeSp),
            fontWeight = spec.weight,
            letterSpacing = metrics.sp(spec.letterSpacingSp),
            shadow = shadow,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }
    val dateStyle = remember(metrics, shadow) {
        axylTextStyle(
            metrics = metrics,
            fontSizeSp = Tuning.DateFontSizeSp,
            weight = FontWeight.Medium,
            shadow = shadow,
        )
    }
    val alignment = if (metrics.mirrored) Alignment.CenterEnd else Alignment.CenterStart
    val landscape = metrics.landscape
    val geometry = metrics.landscapeGeometry
    val pane = geometry.primaryPane
    val clockTop = if (landscape) pane.top + Tuning.LandscapeClockTopDp else Tuning.ClockTopDp
    val dateTop = if (landscape) pane.top + Tuning.LandscapeDateTopDp else Tuning.DateTopDp
    val boxModifier = if (landscape) {
        Modifier
            .offset(x = metrics.dp(pane.left), y = metrics.dp(clockTop))
            .width(metrics.dp(pane.width))
    } else {
        Modifier
            .fillMaxWidth()
            .offset(y = metrics.dp(clockTop))
            .padding(
                start = if (metrics.mirrored) 0.dp else metrics.dp(Tuning.ClockLeftDp),
                end = if (metrics.mirrored) metrics.dp(Tuning.ClockLeftDp) else 0.dp,
            )
    }

    Box(modifier) {
        Box(
            modifier = boxModifier,
            contentAlignment = alignment,
        ) {
            Text(
                text = clock.time,
                style = timeStyle,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (showDate) {
            val dateModifier = if (landscape) {
                Modifier
                    .offset(x = metrics.dp(pane.left), y = metrics.dp(dateTop))
                    .width(metrics.dp(pane.width))
            } else {
                Modifier
                    .fillMaxWidth()
                    .offset(y = metrics.dp(dateTop))
                    .padding(
                        start = if (metrics.mirrored) 0.dp else metrics.dp(Tuning.DateLeftDp),
                        end = if (metrics.mirrored) metrics.dp(Tuning.DateLeftDp) else 0.dp,
                    )
            }
            Box(
                modifier = dateModifier,
                contentAlignment = alignment,
            ) {
                Text(
                    text = clock.date,
                    style = dateStyle,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
