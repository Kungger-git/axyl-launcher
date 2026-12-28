package dev.axyl.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.R
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.notifications.NotificationRules
import dev.axyl.launcher.ui.press.PressAnchor
import dev.axyl.launcher.ui.press.PressMotionSpec
import dev.axyl.launcher.ui.press.PressRowState
import dev.axyl.launcher.ui.press.PressSheetController
import dev.axyl.launcher.ui.press.pressAndHold
import dev.axyl.launcher.ui.press.rememberPressRowState

/**
 * The one row style shared by Home favorites, every letter/launcher section and mirrored
 * left-handed mode: a rounded app icon anchored 49 dp from the leading edge, a gap that keeps
 * labels at x = 110 dp, and a single-line label. Tap and system-timeout press-and-hold come from
 * [pressAndHold]: the highlight pill blooms from the touch x, hold progress deepens it and
 * shrinks the icon slightly, and the long press opens the shared action sheet. Optional
 * notification badge and secondary-profile badge extend the same row.
 */
@Composable
fun AppRow(
    entry: AppEntry,
    icon: ImageBitmap?,
    metrics: HomeMetrics,
    labelFontSizeSp: Float,
    labelMaxWidthDp: Float,
    labelOffsetYDp: Float,
    pressController: PressSheetController,
    onTap: (AppEntry, PressAnchor) -> Unit,
    onLongPress: (AppEntry, PressAnchor) -> Unit,
    modifier: Modifier = Modifier,
    iconsMasked: Boolean = false,
    notificationCount: Int? = null,
    accent: Color = Color(Tuning.DefaultAccentArgb),
) {
    val shadow = rememberAxylShadow()
    val labelStyle = remember(metrics, shadow, labelFontSizeSp, metrics.mirrored) {
        axylTextStyle(
            metrics = metrics,
            fontSizeSp = labelFontSizeSp,
            weight = FontWeight.Medium,
            shadow = shadow,
        ).copy(textAlign = if (metrics.mirrored) TextAlign.End else TextAlign.Start)
    }
    val pressState = rememberPressRowState()
    val iconSize = metrics.dp(metrics.iconSizeDp)
    val rowPitchDp = metrics.effectiveRowSpacingDp
    val rowLeadingDp = if (metrics.landscape) Tuning.LandscapeListRowLeftDp else Tuning.FavoritesLeftDp
    val notificationText = notificationCount?.let { NotificationRules.formatCount(it) }
    val onClickLabel = if (notificationText != null) {
        axylString(R.string.open_app_unread, entry.label, notificationText)
    } else {
        axylString(R.string.open_app, entry.label)
    }
    val label: @Composable () -> Unit = {
        Text(
            text = entry.label,
            style = labelStyle,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .widthIn(max = metrics.dp(labelMaxWidthDp))
                .offset(y = metrics.dp(labelOffsetYDp)),
        )
    }
    val iconSlot: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            AppIcon(
                bitmap = icon,
                size = iconSize,
                masked = iconsMasked,
                modifier = Modifier.graphicsLayer {
                    val s = pressState.iconScale
                    scaleX = s
                    scaleY = s
                },
            )
            if (entry.isSecondaryProfile) {
                ProfileBadge(
                    entry = entry,
                    metrics = metrics,
                    modifier = Modifier.align(
                        if (metrics.mirrored) Alignment.BottomStart else Alignment.BottomEnd,
                    ),
                )
            }
        }
    }
    val badge: @Composable () -> Unit = {
        if (notificationText != null) {
            Spacer(Modifier.width(metrics.dp(Tuning.NotificationBadgeGapDp)))
            NotificationCountBadge(
                text = notificationText,
                count = notificationCount,
                metrics = metrics,
                accent = accent,
            )
        }
    }

    val nudgeDirection = if (metrics.mirrored) -1f else 1f
    val pressModifier = Modifier.pressAndHold(
        key = entry.key,
        controller = pressController,
        onTap = { anchor -> onTap(entry, anchor) },
        onLongPress = { anchor -> onLongPress(entry, anchor) },
        state = pressState,
        nudgeDirection = nudgeDirection,
        onClickLabel = onClickLabel,
        onLongClickLabel = axylString(R.string.app_options, entry.label),
        accent = accent,
        pillFillsBounds = true,
        applyTransform = false,
    )
    PressRowSurface(
        rowHeight = metrics.dp(rowPitchDp),
        mirrored = metrics.mirrored,
        pressState = pressState,
        nudgeDirection = nudgeDirection,
        pressModifier = pressModifier,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(if (metrics.mirrored) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(
                    start = if (metrics.mirrored) 0.dp else metrics.dp(rowLeadingDp),
                    end = if (metrics.mirrored) metrics.dp(rowLeadingDp) else 0.dp,
                )
                .height(metrics.dp(rowPitchDp)),
        ) {
            if (metrics.mirrored) {
                badge()
                label()
                Spacer(Modifier.width(metrics.dp(metrics.iconLabelGapDp)))
                iconSlot()
            } else {
                iconSlot()
                Spacer(Modifier.width(metrics.dp(metrics.iconLabelGapDp)))
                label()
                badge()
            }
        }
    }
}

/**
 * Shared outer row layout and press-animated surface. The rounded highlight box is the one and
 * only gesture target for the row, so its resting bounds, rounded shape and drawn pill can never
 * drift apart; touches outside it fall through to the background and the rest of the row.
 */
@Composable
internal fun PressRowSurface(
    rowHeight: Dp,
    mirrored: Boolean,
    pressState: PressRowState,
    nudgeDirection: Float,
    pressModifier: Modifier,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(rowHeight)
            .graphicsLayer {
                val s = pressState.scale
                scaleX = s
                scaleY = s
                translationX = pressState.nudgeFraction *
                    PressMotionSpec.RowNudgeDp.dp.toPx() *
                    nudgeDirection
            },
    ) {
        Box(
            modifier = Modifier
                .align(if (mirrored) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(
                    start = if (mirrored) 0.dp else PressMotionSpec.PillLeadingDp.dp,
                    end = if (mirrored) PressMotionSpec.PillLeadingDp.dp else 0.dp,
                )
                .size(
                    width = PressMotionSpec.PillWidthDp.dp,
                    height = PressMotionSpec.PillHeightDp.dp,
                )
                .clip(RoundedCornerShape(PressMotionSpec.PillCornerDp.dp))
                .then(pressModifier),
        )
        content()
    }
}

@Composable
fun NotificationCountBadge(
    text: String,
    count: Int,
    metrics: HomeMetrics,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(percent = 50)
    val description = axylString(R.string.notifications_count, count.toString())
    Box(
        modifier = modifier
            .height(metrics.dp(Tuning.NotificationBadgeHeightDp))
            .widthIn(min = metrics.dp(Tuning.NotificationBadgeMinWidthDp))
            .clip(shape)
            .background(accent)
            .padding(horizontal = metrics.dp(Tuning.NotificationBadgeHorizontalPaddingDp))
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.NotificationBadgeFontSizeSp,
                weight = FontWeight.Bold,
                color = contentColorOn(accent),
                lineHeightSp = Tuning.NotificationBadgeFontSizeSp * 1.1f,
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun ProfileBadge(
    entry: AppEntry,
    metrics: HomeMetrics,
    modifier: Modifier = Modifier,
) {
    val label = entry.profileLabel ?: axylString(R.string.profile_default_label)
    val initial = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "W"
    val description = axylString(R.string.profile_label, label)
    val size = metrics.dp(Tuning.ProfileBadgeSizeDp)
    val bg = Color(Tuning.DefaultAccentArgb)
    Box(
        modifier = modifier
            .offset(x = metrics.dp(3f), y = metrics.dp(3f))
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(metrics.dp(1f), Tuning.SheetBackground, CircleShape)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.ProfileBadgeFontSizeSp,
                weight = FontWeight.Bold,
                color = contentColorOn(bg),
                lineHeightSp = Tuning.ProfileBadgeFontSizeSp * 1.05f,
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun AppIcon(
    bitmap: ImageBitmap?,
    size: Dp,
    modifier: Modifier = Modifier,
    masked: Boolean = false,
) {
    val legacyShape = RoundedCornerShape(size * Tuning.FavoriteIconCornerFraction)
    val iconModifier = if (masked && bitmap != null) {
        modifier.size(size)
    } else {
        modifier.size(size).clip(legacyShape)
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = iconModifier,
        )
    } else {
        Box(iconModifier.background(Tuning.IconPlaceholder))
    }
}

@Suppress("unused")
private val UnusedOffset = Offset.Zero
