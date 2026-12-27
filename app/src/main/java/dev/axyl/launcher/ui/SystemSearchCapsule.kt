package dev.axyl.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.system.SystemStatus
import dev.axyl.launcher.system.SystemStatusMath

/**
 * One compact search target: magnifier glyph plus a live system readout (network dot and
 * battery percent). The visited tint stays at or below 15% so the wallpaper remains visible.
 * The whole 48dp-tall pill is a single accessible Search button.
 */
@Composable
fun SystemSearchCapsule(
    metrics: HomeMetrics,
    status: SystemStatus,
    batteryPercent: Int?,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(metrics.dp(Tuning.SearchCapsuleCornerDp))
    val shadow = rememberAxylShadow()
    val labelStyle = remember(metrics, shadow) {
        axylTextStyle(
            metrics = metrics,
            fontSizeSp = Tuning.SystemCapsuleTextFontSizeSp,
            weight = FontWeight.SemiBold,
            shadow = shadow,
        ).copy(
            color = Tuning.TextPrimary.copy(alpha = 0.88f),
            fontFamily = PromptMono,
            lineHeight = metrics.sp(Tuning.SystemCapsuleTextLineHeightSp),
            letterSpacing = metrics.sp(0.2f),
        )
    }
    val dotColor: Color = when (status.networkOnline) {
        true -> Tuning.TelemetryTeal
        false -> Tuning.TelemetryAmber
        null -> Tuning.TelemetrySage
    }
    val label = SystemStatusMath.capsuleLabel(batteryPercent, status.networkOnline)
    val description = SystemStatusMath.capsuleDescription(status, batteryPercent)

    Box(
        modifier = modifier
            .clip(shape)
            .background(Tuning.SearchCapsuleBackground)
            .border(
                width = metrics.dp(Tuning.SearchCapsuleStrokeDp),
                color = Tuning.SearchCapsuleStroke,
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = "Search",
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = description
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = metrics.dp(Tuning.SearchCapsuleHorizontalPaddingDp)),
        ) {
            SearchGlyph(
                modifier = Modifier.size(metrics.dp(Tuning.SearchCapsuleGlyphDp)),
                color = Tuning.TextPrimary.copy(alpha = 0.82f),
            )
            if (compact) {
                Spacer(Modifier.width(metrics.dp(4f)))
                Box(
                    modifier = Modifier
                        .size(metrics.dp(Tuning.SystemCapsuleDotDp))
                        .clip(CircleShape)
                        .background(dotColor),
                )
            } else {
                Spacer(Modifier.width(metrics.dp(Tuning.SystemCapsuleGlyphGapDp)))
                Box(
                    modifier = Modifier
                        .width(metrics.dp(1f))
                        .height(metrics.dp(Tuning.SystemCapsuleDividerHeightDp))
                        .background(Tuning.SearchCapsuleStroke),
                )
                Spacer(Modifier.width(metrics.dp(Tuning.SystemCapsuleDividerGapDp)))
                Box(
                    modifier = Modifier
                        .size(metrics.dp(Tuning.SystemCapsuleDotDp))
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Spacer(Modifier.width(metrics.dp(Tuning.SystemCapsuleDotGapDp)))
                Text(
                    text = label,
                    style = labelStyle,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
