package dev.axyl.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.widgets.PinnedWidgetInfo
import dev.axyl.launcher.widgets.WidgetHostManager

/** Slim edge handle opposite the rail; appears only after at least one custom widget is pinned. */
@Composable
fun BoxScope.WidgetsTab(
    metrics: HomeMetrics,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = if (metrics.mirrored) {
        RoundedCornerShape(
            topStart = metrics.dp(Tuning.WidgetsTabCornerDp),
            bottomStart = metrics.dp(Tuning.WidgetsTabCornerDp),
        )
    } else {
        RoundedCornerShape(
            topEnd = metrics.dp(Tuning.WidgetsTabCornerDp),
            bottomEnd = metrics.dp(Tuning.WidgetsTabCornerDp),
        )
    }
    val interaction = remember { MutableInteractionSource() }
    val geometry = metrics.landscapeGeometry
    val tabModifier = if (metrics.landscape) {
        val bounds = LandscapeLayout.widgetsTabBounds(geometry)
        Modifier
            .align(Alignment.TopStart)
            .offset(x = metrics.dp(bounds.left), y = metrics.dp(bounds.top))
            .size(
                width = metrics.dp(bounds.width),
                height = metrics.dp(bounds.height),
            )
    } else {
        Modifier
            .align(if (metrics.mirrored) Alignment.TopEnd else Alignment.TopStart)
            .padding(top = metrics.dp(Tuning.WidgetsTabTopDp))
            .size(
                width = metrics.dp(metrics.touchSizeDp(Tuning.WidgetsTabWidthDp)),
                height = metrics.dp(metrics.touchSizeDp(Tuning.WidgetsTabHeightDp)),
            )
    }
    Box(
        modifier = modifier
            .then(tabModifier)
            .clip(shape)
            .background(Tuning.WidgetsTabBackground)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = "Open Widgets",
                onClick = onOpen,
            )
            .semantics { contentDescription = "Open Widgets" },
        contentAlignment = Alignment.Center,
    ) {
        WidgetsTabGlyph(
            modifier = Modifier.size(metrics.dp(Tuning.WidgetsTabGlyphDp)),
            color = Tuning.SheetText,
        )
    }
}

/** Hosted AppWidgetHostViews in a dark, scrollable panel opened from the Home edge tab. */
@Composable
fun WidgetsPanel(
    metrics: HomeMetrics,
    pinnedWidgets: List<PinnedWidgetInfo>,
    widgetHost: WidgetHostManager,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    refreshRevision: Int = 0,
) {
    AxylModalDialog(
        paneTitle = "Widgets",
        onDismissRequest = onClose,
        dismissOnBackPress = true,
    ) {
        WidgetsPanelContent(
            metrics = metrics,
            pinnedWidgets = pinnedWidgets,
            widgetHost = widgetHost,
            onClose = onClose,
            modifier = modifier,
            refreshRevision = refreshRevision,
        )
    }
}

@Composable
private fun WidgetsPanelContent(
    metrics: HomeMetrics,
    pinnedWidgets: List<PinnedWidgetInfo>,
    widgetHost: WidgetHostManager,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    refreshRevision: Int = 0,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Tuning.SheetScrim),
    ) {
        // Sibling scrim (not a parent pointer handler) so hosted widget views keep all gestures.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { onClose() }
                },
        )
        val panelModifier = if (metrics.landscape) {
            val bounds = LandscapeLayout.widgetsPanelBounds(metrics.landscapeGeometry)
            Modifier
                .offset(x = metrics.dp(bounds.left), y = metrics.dp(bounds.top))
                .size(
                    width = metrics.dp(bounds.width),
                    height = metrics.dp(bounds.height),
                )
        } else {
            Modifier
                .fillMaxSize()
                .padding(
                    start = metrics.dp(Tuning.WidgetsPanelHorizontalDp),
                    end = metrics.dp(Tuning.WidgetsPanelHorizontalDp),
                    top = metrics.dp(Tuning.WidgetsPanelTopDp),
                    bottom = metrics.dp(Tuning.WidgetsPanelBottomDp),
                )
        }
        Column(
            modifier = panelModifier
                .clip(RoundedCornerShape(metrics.dp(Tuning.WidgetsPanelCornerDp)))
                .background(Tuning.WidgetPanelBackground)
                .pointerInput(Unit) {
                    // Make the panel surface a hit target without consuming child gestures.
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent()
                    }
                }
                .padding(metrics.dp(Tuning.WidgetsPanelPaddingDp)),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Widgets",
                    style = customTextStyle(
                        metrics = metrics,
                        fontSizeSp = Tuning.WidgetsHeaderTitleFontSizeSp,
                        weight = FontWeight.Bold,
                        color = Tuning.SheetText,
                        lineHeightSp = Tuning.WidgetsHeaderTitleLineHeightSp,
                    ),
                    modifier = Modifier.weight(1f),
                )
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .height(metrics.dp(metrics.touchSizeDp(Tuning.WidgetsHeaderButtonHeightDp)))
                        .clip(RoundedCornerShape(metrics.dp(Tuning.WidgetsHeaderButtonCornerDp)))
                        .background(Tuning.SheetChipIdle)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = "Close Widgets",
                            onClick = onClose,
                        )
                        .padding(horizontal = metrics.dp(Tuning.WidgetsHeaderButtonPaddingDp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Done",
                        style = customTextStyle(
                            metrics = metrics,
                            fontSizeSp = Tuning.SheetChipFontSizeSp,
                            weight = FontWeight.SemiBold,
                            color = Tuning.SheetText,
                        ),
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(metrics.dp(12f)))
            if (pinnedWidgets.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(metrics.dp(40f)))
                    Text(
                        text = "No custom widgets yet",
                        style = customTextStyle(
                            metrics = metrics,
                            fontSizeSp = Tuning.WidgetsEmptyTitleFontSizeSp,
                            weight = FontWeight.SemiBold,
                            color = Tuning.SheetText,
                            lineHeightSp = Tuning.WidgetsEmptyTitleLineHeightSp,
                        ),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(metrics.dp(8f)))
                    Text(
                        text = "Long-press the clock, open Add Custom Widget, and tap a widget provider to pin it here.",
                        style = customTextStyle(
                            metrics = metrics,
                            fontSizeSp = Tuning.WidgetsEmptyBodyFontSizeSp,
                            weight = FontWeight.Normal,
                            color = Tuning.SheetTextSecondary,
                            lineHeightSp = Tuning.WidgetsEmptyBodyLineHeightSp,
                        ),
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(metrics.dp(Tuning.WidgetsPanelItemGapDp)),
                ) {
                    pinnedWidgets.forEach { widget ->
                        key(widget.id) {
                            PinnedWidgetSlot(
                                widget = widget,
                                metrics = metrics,
                                widgetHost = widgetHost,
                                refreshRevision = refreshRevision,
                                modifier = if (widget.compact) {
                                    Modifier.align(Alignment.CenterHorizontally)
                                } else {
                                    Modifier.fillMaxWidth()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinnedWidgetSlot(
    widget: PinnedWidgetInfo,
    metrics: HomeMetrics,
    widgetHost: WidgetHostManager,
    refreshRevision: Int,
    modifier: Modifier = Modifier,
) {
    val view = remember(widget.id, widget.available, refreshRevision) {
        if (widget.available) widgetHost.createView(widget.id) else null
    }
    val slotModifier = if (widget.compact) {
        modifier
            .size(metrics.dp(Tuning.WidgetCompactSlotDp))
    } else {
        modifier
            .fillMaxWidth()
            .height(metrics.dp(widget.minHeightDp.toFloat()))
    }
    if (view != null) {
        AndroidView(
            factory = { view },
            modifier = slotModifier.clip(RoundedCornerShape(metrics.dp(16f))),
        )
    } else {
        Column(
            modifier = slotModifier
                .clip(RoundedCornerShape(metrics.dp(Tuning.WidgetRowCornerDp)))
                .background(Tuning.SheetCard)
                .padding(metrics.dp(Tuning.WidgetsPanelPaddingDp)),
        ) {
            Text(
                text = widget.label,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                    weight = FontWeight.SemiBold,
                    color = Tuning.SheetText,
                    lineHeightSp = Tuning.SheetRowTitleLineHeightSp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(metrics.dp(4f)))
            Text(
                text = widget.subtitle,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetNoteFontSizeSp,
                    weight = FontWeight.Normal,
                    color = Tuning.SheetTextSecondary,
                    lineHeightSp = Tuning.SheetNoteLineHeightSp,
                ),
            )
        }
    }
}
