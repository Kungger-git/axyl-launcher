package dev.axyl.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.notifications.NotificationRules

/**
 * The one row style shared by Home favorites, every letter/launcher section and mirrored
 * left-handed mode: a rounded app icon anchored 49 dp from the leading edge, a gap that keeps
 * labels at x = 110 dp, and a single-line label. Long-press opens the app menu. Optional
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
    onLaunch: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: ((AppEntry) -> Unit)? = null,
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
    val interactionSource = remember { MutableInteractionSource() }
    val iconSize = metrics.dp(metrics.iconSizeDp)
    val rowPitchDp = metrics.effectiveRowSpacingDp
    val rowLeadingDp = if (metrics.landscape) Tuning.LandscapeListRowLeftDp else Tuning.FavoritesLeftDp
    val notificationText = notificationCount?.let { NotificationRules.formatCount(it) }
    val onClickLabel = if (notificationText != null) {
        "Open ${entry.label}, $notificationText unread notifications"
    } else {
        "Open ${entry.label}"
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
            AppIcon(bitmap = icon, size = iconSize, masked = iconsMasked)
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

    Box(
        modifier
            .fillMaxWidth()
            .height(metrics.dp(rowPitchDp))
            .pointerInput(Unit) {
                // Observe touches across the full row so background double-tap/swipe gestures
                // never fire from the empty label area beside a favorite or list row.
                awaitPointerEventScope {
                    while (true) awaitPointerEvent()
                }
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(if (metrics.mirrored) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(
                    start = if (metrics.mirrored) 0.dp else metrics.dp(rowLeadingDp),
                    end = if (metrics.mirrored) metrics.dp(rowLeadingDp) else 0.dp,
                )
                .height(metrics.dp(rowPitchDp))
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = onClickLabel,
                    onLongClickLabel = if (onLongPress != null) "App options for ${entry.label}" else null,
                    onLongClick = onLongPress?.let { callback -> { callback(entry) } },
                    onClick = { onLaunch(entry) },
                ),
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

@Composable
fun NotificationCountBadge(
    text: String,
    count: Int,
    metrics: HomeMetrics,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(percent = 50)
    Box(
        modifier = modifier
            .height(metrics.dp(Tuning.NotificationBadgeHeightDp))
            .widthIn(min = metrics.dp(Tuning.NotificationBadgeMinWidthDp))
            .clip(shape)
            .background(accent)
            .padding(horizontal = metrics.dp(Tuning.NotificationBadgeHorizontalPaddingDp))
            .semantics { contentDescription = "$count notifications" },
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
    val label = entry.profileLabel ?: Tuning.ProfileDefaultLabel
    val initial = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "W"
    val size = metrics.dp(Tuning.ProfileBadgeSizeDp)
    val bg = Color(Tuning.DefaultAccentArgb)
    Box(
        modifier = modifier
            .offset(x = metrics.dp(3f), y = metrics.dp(3f))
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(metrics.dp(1f), Tuning.SheetBackground, CircleShape)
            .semantics { contentDescription = "$label profile" },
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
