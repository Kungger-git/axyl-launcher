package dev.axyl.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.R
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.ui.press.PressAnchor
import dev.axyl.launcher.ui.press.PressSheetController

/**
 * One held/selected rail section rendered at the fixed group header top; tall lists scroll
 * internally within the group bounds. Letter sections show only that letter's apps; the launcher
 * section shows "Recently Installed" (which expands to the newest apps) and "Home Screen Settings".
 */
@Composable
fun GroupSection(
    section: RailSection,
    metrics: HomeMetrics,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    recentApps: List<AppEntry>,
    scrollEnabled: Boolean,
    pressController: PressSheetController,
    onLaunch: (AppEntry, PressAnchor) -> Unit,
    onHomeSettings: () -> Unit,
    onAppLongPress: (AppEntry, PressAnchor) -> Unit,
    modifier: Modifier = Modifier,
    iconsMasked: Boolean = false,
    notificationCounts: Map<String, Int> = emptyMap(),
    accent: Color = Color(Tuning.DefaultAccentArgb),
) {
    val shadow = rememberAxylShadow()
    val headerStyle = remember(metrics, shadow) {
        axylTextStyle(
            metrics = metrics,
            fontSizeSp = Tuning.GroupHeaderFontSizeSp,
            weight = FontWeight.Medium,
            shadow = shadow,
        )
    }
    val scrollState = rememberScrollState()
    val geometry = metrics.landscapeGeometry
    val landscapeTopDp = geometry.sectionTopDp
    val top = if (metrics.landscape) metrics.dp(landscapeTopDp) else metrics.dp(section.headerTopDp)
    val availableHeight = if (metrics.landscape) {
        metrics.dp(geometry.sectionHeightDp)
    } else {
        (metrics.dp(Tuning.GroupListBottomDp) - top).coerceAtLeast(0.dp)
    }
    val headerBlockDp = if (metrics.landscape) Tuning.LandscapeSectionHeaderBlockDp else Tuning.GroupHeaderBlockDp
    val headerSideDp = if (metrics.landscape) Tuning.LandscapeSectionSidePaddingDp else Tuning.GroupHeaderLeftDp
    val sectionWidthDp = if (metrics.landscape) geometry.paneRegion.width else metrics.widthDp
    val sectionLabelMaxWidthDp = if (metrics.landscape) {
        LandscapeLayout.sectionLabelMaxWidthDp(sectionWidthDp, metrics.iconSizeDp)
    } else {
        Tuning.GroupLabelMaxWidthDp
    }

    Box(modifier) {
        val columnModifier = if (metrics.landscape) {
            Modifier
                .offset(x = metrics.dp(geometry.paneRegion.left), y = top)
                .width(metrics.dp(geometry.paneRegion.width))
                .height(availableHeight)
                .verticalScroll(scrollState, enabled = scrollEnabled)
        } else {
            Modifier
                .offset(y = top)
                .fillMaxWidth()
                .height(availableHeight)
                .verticalScroll(scrollState, enabled = scrollEnabled)
        }
        Column(modifier = columnModifier) {
            // Fixed header block so rows always start at the measured 285.3 dp first-row top
            // (landscape uses its own fixed header block and identical safe top for every section).
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(metrics.dp(headerBlockDp)),
            ) {
                Text(
                    text = section.title,
                    style = headerStyle,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .align(if (metrics.mirrored) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(
                            start = if (metrics.mirrored) 0.dp else metrics.dp(headerSideDp),
                            end = if (metrics.mirrored) metrics.dp(headerSideDp) else 0.dp,
                        ),
                )
            }

            when (val entry = section.entry) {
                is RailEntry.Launcher -> LauncherRows(
                    metrics = metrics,
                    iconVersion = iconVersion,
                    iconFor = iconFor,
                    recentApps = recentApps,
                    pressController = pressController,
                    onLaunch = onLaunch,
                    onAppLongPress = onAppLongPress,
                    onHomeSettings = onHomeSettings,
                    iconsMasked = iconsMasked,
                    notificationCounts = notificationCounts,
                    accent = accent,
                    sectionWidthDp = sectionWidthDp,
                    labelMaxWidthDp = sectionLabelMaxWidthDp,
                )

                else -> SectionApps(
                    apps = section.apps,
                    metrics = metrics,
                    iconVersion = iconVersion,
                    iconFor = iconFor,
                    pressController = pressController,
                    onLaunch = onLaunch,
                    onAppLongPress = onAppLongPress,
                    iconsMasked = iconsMasked,
                    notificationCounts = notificationCounts,
                    accent = accent,
                    labelMaxWidthDp = sectionLabelMaxWidthDp,
                )
            }

            Spacer(Modifier.height(metrics.dp(Tuning.SectionBottomMarginDp)))
        }
    }
}

@Composable
private fun SectionApps(
    apps: List<AppEntry>,
    metrics: HomeMetrics,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    pressController: PressSheetController,
    onLaunch: (AppEntry, PressAnchor) -> Unit,
    onAppLongPress: (AppEntry, PressAnchor) -> Unit,
    iconsMasked: Boolean,
    notificationCounts: Map<String, Int>,
    accent: Color,
    labelMaxWidthDp: Float,
) {
    val rows = remember(apps, iconVersion) { apps.map { it to iconFor(it.key) } }
    rows.forEach { (entry, icon) ->
        key(entry.key) {
            AppRow(
                entry = entry,
                icon = icon,
                metrics = metrics,
                labelFontSizeSp = metrics.groupLabelSizeSp,
                labelMaxWidthDp = labelMaxWidthDp,
                labelOffsetYDp = Tuning.GroupLabelOffsetYDp,
                pressController = pressController,
                onTap = onLaunch,
                onLongPress = onAppLongPress,
                iconsMasked = iconsMasked,
                notificationCount = notificationCounts[entry.packageName]?.takeIf { it > 0 },
                accent = accent,
            )
        }
    }
}

@Composable
private fun LauncherRows(
    metrics: HomeMetrics,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    recentApps: List<AppEntry>,
    pressController: PressSheetController,
    onLaunch: (AppEntry, PressAnchor) -> Unit,
    onAppLongPress: (AppEntry, PressAnchor) -> Unit,
    onHomeSettings: () -> Unit,
    iconsMasked: Boolean,
    notificationCounts: Map<String, Int>,
    accent: Color,
    sectionWidthDp: Float,
    labelMaxWidthDp: Float,
) {
    var recentExpanded by remember { mutableStateOf(false) }
    val geometry = metrics.landscapeGeometry
    val launcherRowWidthDp = if (metrics.landscape) {
        LandscapeLayout.launcherRowWidthDp(sectionWidthDp)
    } else {
        Tuning.LauncherRowWidthDp
    }
    val rowLeadingDp = if (metrics.landscape) Tuning.LandscapeListRowLeftDp else Tuning.GroupIconLeftDp
    val rowIconGapDp = if (metrics.landscape) Tuning.LandscapeIconLabelGapDp else Tuning.GroupLabelGapDp
    val recentHintLeadingDp = if (metrics.landscape) Tuning.LandscapeListRowLeftDp else Tuning.GroupLabelLeftDp
    val shadow = rememberAxylShadow()
    val labelStyle = remember(metrics, shadow) {
        axylTextStyle(
            metrics = metrics,
            fontSizeSp = metrics.groupLabelSizeSp,
            weight = FontWeight.Medium,
            shadow = shadow,
        )
    }
    val hintStyle = remember(metrics, shadow) {
        axylTextStyle(
            metrics = metrics,
            fontSizeSp = metrics.groupLabelSizeSp,
            weight = FontWeight.Normal,
            shadow = shadow,
        ).copy(color = Tuning.TextPrimary.copy(alpha = Tuning.LauncherHintAlpha))
    }
    val iconTint = Tuning.TextPrimary

    LauncherRow(
        title = axylString(R.string.recently_installed),
        metrics = metrics,
        labelStyle = labelStyle,
        rowWidthDp = launcherRowWidthDp,
        leadingPaddingDp = rowLeadingDp,
        iconGapDp = rowIconGapDp,
        onClick = { recentExpanded = !recentExpanded },
        trailing = {
            ChevronGlyph(
                expanded = recentExpanded,
                modifier = Modifier.size(metrics.dp(Tuning.LauncherRowChevronDp)),
                color = iconTint.copy(alpha = Tuning.LauncherRowChevronAlpha),
            )
        },
        leading = {
            LauncherIconTile(metrics, iconTint) {
                ClockGlyph(
                    modifier = Modifier.size(metrics.dp(Tuning.LauncherRowIconGlyphDp)),
                    color = iconTint,
                )
            }
        },
    )

    if (recentExpanded) {
        if (recentApps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(metrics.dp(metrics.effectiveRowSpacingDp)),
            ) {
                Text(
                    text = axylString(R.string.no_recent_apps),
                    style = hintStyle,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(if (metrics.mirrored) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(
                            start = if (metrics.mirrored) 0.dp else metrics.dp(recentHintLeadingDp),
                            end = if (metrics.mirrored) metrics.dp(recentHintLeadingDp) else 0.dp,
                        )
                        .offset(y = metrics.dp(metrics.effectiveRowSpacingDp * Tuning.LauncherEmptyHintOffsetFraction)),
                )
            }
        } else {
            val recentRows = remember(recentApps, iconVersion) { recentApps.map { it to iconFor(it.key) } }
            recentRows.forEach { (entry, icon) ->
                key(entry.key) {
                    AppRow(
                        entry = entry,
                        icon = icon,
                        metrics = metrics,
                        labelFontSizeSp = metrics.groupLabelSizeSp,
                        labelMaxWidthDp = labelMaxWidthDp,
                        labelOffsetYDp = Tuning.GroupLabelOffsetYDp,
                        pressController = pressController,
                        onTap = onLaunch,
                        onLongPress = onAppLongPress,
                        iconsMasked = iconsMasked,
                        notificationCount = notificationCounts[entry.packageName]?.takeIf { it > 0 },
                        accent = accent,
                    )
                }
            }
        }
    }

    LauncherRow(
        title = axylString(R.string.home_screen_settings),
        metrics = metrics,
        labelStyle = labelStyle,
        rowWidthDp = launcherRowWidthDp,
        leadingPaddingDp = rowLeadingDp,
        iconGapDp = rowIconGapDp,
        onClick = onHomeSettings,
        trailing = {
            ChevronGlyph(
                expanded = false,
                modifier = Modifier.size(metrics.dp(Tuning.LauncherRowChevronDp)),
                color = iconTint.copy(alpha = Tuning.LauncherRowChevronAlpha),
            )
        },
        leading = {
            LauncherIconTile(metrics, iconTint) {
                GearGlyph(
                    modifier = Modifier.size(metrics.dp(Tuning.LauncherRowIconGlyphDp)),
                    color = iconTint,
                )
            }
        },
    )
}

@Composable
private fun LauncherIconTile(metrics: HomeMetrics, tint: androidx.compose.ui.graphics.Color, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(metrics.dp(metrics.iconSizeDp))
            .clip(RoundedCornerShape(metrics.dp(metrics.iconSizeDp) * Tuning.FavoriteIconCornerFraction))
            .background(Tuning.IconPlaceholder),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun LauncherRow(
    title: String,
    metrics: HomeMetrics,
    labelStyle: androidx.compose.ui.text.TextStyle,
    rowWidthDp: Float,
    leadingPaddingDp: Float,
    iconGapDp: Float,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(metrics.dp(metrics.effectiveRowSpacingDp)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(if (metrics.mirrored) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(
                    start = if (metrics.mirrored) 0.dp else metrics.dp(leadingPaddingDp),
                    end = if (metrics.mirrored) metrics.dp(leadingPaddingDp) else 0.dp,
                )
                .width(metrics.dp(rowWidthDp))
                .height(metrics.dp(metrics.effectiveRowSpacingDp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                ) { onClick() },
        ) {
            val label: @Composable () -> Unit = {
                Text(
                    text = title,
                    style = labelStyle.copy(
                        textAlign = if (metrics.mirrored) androidx.compose.ui.text.style.TextAlign.End else androidx.compose.ui.text.style.TextAlign.Start,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .offset(y = metrics.dp(Tuning.GroupLabelOffsetYDp)),
                )
            }
            if (metrics.mirrored) {
                trailing()
                Spacer(Modifier.width(metrics.dp(Tuning.LauncherRowTrailingGapDp)))
                label()
                Spacer(Modifier.width(metrics.dp(iconGapDp)))
                leading()
            } else {
                leading()
                Spacer(Modifier.width(metrics.dp(iconGapDp)))
                label()
                Spacer(Modifier.width(metrics.dp(Tuning.LauncherRowTrailingGapDp)))
                trailing()
            }
        }
    }
}
