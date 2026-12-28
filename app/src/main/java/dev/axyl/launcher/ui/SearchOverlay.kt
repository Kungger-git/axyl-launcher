package dev.axyl.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.R
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.data.IconShape
import dev.axyl.launcher.data.LauncherSettings
import dev.axyl.launcher.search.SearchEngine
import dev.axyl.launcher.search.SettingsShortcut
import dev.axyl.launcher.ui.press.PressAnchor
import dev.axyl.launcher.ui.press.PressSheetController
import dev.axyl.launcher.ui.press.pressAndHold
import kotlinx.coroutines.delay

/**
 * Universal search overlay: visible scrim, rounded panel, auto-focused field with IME padding,
 * ranked app results, live calculator (tap to copy), curated settings shortcuts and a web
 * fallback. Mutually exclusive with the sheet, widget panel, context menu and Today sheet.
 */
@Composable
fun SearchOverlay(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    visibleApps: List<AppEntry>,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    initialQuery: String,
    pressController: PressSheetController,
    onDismiss: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onAppLongPress: (AppEntry, PressAnchor) -> Unit,
    onOpenSetting: (String) -> Unit,
    onWebSearch: (String) -> Unit,
) {
    AxylModalDialog(
        paneTitle = axylString(R.string.search),
        onDismissRequest = onDismiss,
        dismissOnBackPress = false,
    ) {
        SearchOverlayContent(
            metrics = metrics,
            settings = settings,
            visibleApps = visibleApps,
            iconVersion = iconVersion,
            iconFor = iconFor,
            initialQuery = initialQuery,
            pressController = pressController,
            onDismiss = onDismiss,
            onLaunchApp = onLaunchApp,
            onAppLongPress = onAppLongPress,
            onOpenSetting = onOpenSetting,
            onWebSearch = onWebSearch,
        )
    }
}

@Composable
private fun SearchOverlayContent(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    visibleApps: List<AppEntry>,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    initialQuery: String,
    pressController: PressSheetController,
    onDismiss: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onAppLongPress: (AppEntry, PressAnchor) -> Unit,
    onOpenSetting: (String) -> Unit,
    onWebSearch: (String) -> Unit,
) {
    var query by remember { mutableStateOf(initialQuery) }
    val results = remember(query, visibleApps) { SearchEngine.build(query, visibleApps) }
    val accent = Color(settings.accentColorArgb)
    val iconsMasked = settings.iconShape != IconShape.System
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    fun dismiss() {
        keyboard?.hide()
        onDismiss()
    }

    BackHandler { dismiss() }

    DisposableEffect(Unit) {
        onDispose { keyboard?.hide() }
    }

    LaunchedEffect(Unit) {
        delay(60)
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
            // Field may not be attached yet on slow frames.
        }
        keyboard?.show()
    }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1400)
            copied = false
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Tuning.SheetScrim)
                .pointerInput(Unit) { detectTapGestures { dismiss() } },
        )
        val landscapeBounds = if (metrics.landscape) {
            LandscapeLayout.searchBounds(metrics.landscapeGeometry)
        } else {
            null
        }
        val panelTop = if (landscapeBounds != null) {
            metrics.dp(landscapeBounds.top)
        } else {
            metrics.dp(Tuning.SearchPanelTopDp)
        }
        val bottomGap = if (metrics.landscape) {
            metrics.dp(Tuning.LandscapeSearchBottomGapDp)
        } else {
            metrics.dp(28f)
        }
        val panelMax = (maxHeight - panelTop - bottomGap).coerceAtLeast(0.dp)
        val shape = RoundedCornerShape(metrics.dp(Tuning.SearchPanelCornerDp))
        val fieldShape = RoundedCornerShape(metrics.dp(Tuning.SearchFieldCornerDp))
        val panelPaddingDp = if (metrics.landscape) 4f else Tuning.SearchPanelPaddingDp
        val fieldHeightDp = if (metrics.landscape) {
            Tuning.LandscapeMinTouchDp
        } else {
            metrics.touchSizeDp(Tuning.SearchFieldHeightDp)
        }
        val fieldSpacerDp = if (metrics.landscape) 2f else 8f
        val panelModifier = if (landscapeBounds != null) {
            Modifier
                .offset(x = metrics.dp(landscapeBounds.left), y = 0.dp)
                .width(metrics.dp(landscapeBounds.width))
                .padding(top = panelTop)
                .heightIn(max = panelMax)
        } else {
            Modifier
                .align(Alignment.TopCenter)
                .padding(
                    top = panelTop,
                    start = metrics.dp(Tuning.SearchPanelSideMarginDp),
                    end = metrics.dp(Tuning.SearchPanelSideMarginDp),
                )
                .fillMaxWidth()
                .heightIn(max = panelMax)
        }

        Column(
            modifier = panelModifier
                .clip(shape)
                .background(Tuning.SheetBackground)
                .pointerInput(Unit) {
                    // Panel surface is a hit target; the scrim behind closes only outside taps.
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent()
                    }
                }
                .padding(metrics.dp(panelPaddingDp)),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(metrics.dp(fieldHeightDp))
                    .clip(fieldShape)
                    .background(Tuning.SheetCard)
                    .padding(start = metrics.dp(Tuning.SearchFieldHorizontalPaddingDp)),
            ) {
                SearchGlyph(
                    modifier = Modifier.size(metrics.dp(Tuning.SearchCloseGlyphDp)),
                    color = axylSecondaryText,
                )
                Spacer(Modifier.width(metrics.dp(Tuning.SearchGlyphGapDp)))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = axylString(R.string.search_hint),
                            style = customTextStyle(
                                metrics = metrics,
                                fontSizeSp = Tuning.SearchFieldFontSizeSp,
                                weight = FontWeight.Normal,
                                color = axylSecondaryText,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it.take(80) },
                        singleLine = true,
                        textStyle = customTextStyle(
                            metrics = metrics,
                            fontSizeSp = Tuning.SearchFieldFontSizeSp,
                            weight = FontWeight.Medium,
                            color = axylPrimaryText,
                        ),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                    )
                }
                val cancelInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .height(metrics.dp(fieldHeightDp))
                        .clickable(
                            interactionSource = cancelInteraction,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = axylString(R.string.cancel_search),
                        ) { dismiss() }
                        .padding(horizontal = metrics.dp(Tuning.SearchFieldHorizontalPaddingDp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = axylString(R.string.cancel),
                        style = customTextStyle(
                            metrics = metrics,
                            fontSizeSp = Tuning.SearchResultTitleFontSizeSp,
                            weight = FontWeight.SemiBold,
                            color = accent,
                        ),
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(metrics.dp(fieldSpacerDp)))

            val resultsMax = (panelMax - metrics.dp(
                panelPaddingDp * 2 + fieldHeightDp + fieldSpacerDp,
            )).coerceAtLeast(0.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = resultsMax)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (query.isBlank()) {
                    Text(
                        text = axylString(R.string.search_help),
                        style = customTextStyle(
                            metrics = metrics,
                            fontSizeSp = Tuning.SearchHintFontSizeSp,
                            weight = FontWeight.Normal,
                            color = axylSecondaryText,
                            lineHeightSp = Tuning.SearchHintLineHeightSp,
                        ),
                        modifier = Modifier.padding(
                            horizontal = metrics.dp(4f),
                            vertical = metrics.dp(Tuning.SearchHintPaddingDp),
                        ),
                    )
                } else {
                    if (results.apps.isNotEmpty()) {
                        SearchSectionHeader(axylString(R.string.search_section_apps), metrics)
                        results.apps.forEach { entry ->
                            val icon = remember(entry.key, iconVersion) { iconFor(entry.key) }
                            val subtitle = if (entry.isSecondaryProfile) {
                                axylString(R.string.search_result_subtitle, entry.packageName, entry.profileLabel ?: axylString(R.string.profile_default_label))
                            } else {
                                entry.packageName
                            }
                            SearchResultRow(
                                title = entry.label,
                                subtitle = subtitle,
                                metrics = metrics,
                                accent = accent,
                                onClickLabel = axylString(R.string.open_app, entry.label),
                                onClick = {
                                    dismiss()
                                    onLaunchApp(entry)
                                },
                                pressController = pressController,
                                onLongPress = { anchor -> onAppLongPress(entry, anchor) },
                                longClickLabel = axylString(R.string.app_options, entry.label),
                                leading = {
                                    AppIcon(
                                        bitmap = icon,
                                        size = metrics.dp(Tuning.SearchResultIconDp),
                                        masked = iconsMasked,
                                    )
                                },
                            )
                        }
                    }
                    results.calculator?.let { value ->
                        SearchSectionHeader(axylString(R.string.search_section_calculator), metrics)
                        SearchResultRow(
                            title = "= $value",
                            subtitle = if (copied) axylString(R.string.search_copied) else axylString(R.string.search_copy_hint),
                            metrics = metrics,
                            onClickLabel = axylString(R.string.search_copy_result, value),
                            onClick = {
                                clipboard.setText(AnnotatedString(value))
                                copied = true
                            },
                            leading = {
                                CalculatorGlyph(
                                    modifier = Modifier.size(metrics.dp(Tuning.SearchResultIconDp)),
                                    color = accent,
                                )
                            },
                        )
                    }
                    if (results.settings.isNotEmpty()) {
                        SearchSectionHeader(axylString(R.string.search_section_settings), metrics)
                        results.settings.forEach { shortcut ->
                            SettingsShortcutRow(
                                shortcut = shortcut,
                                metrics = metrics,
                                accent = accent,
                                onClick = {
                                    dismiss()
                                    onOpenSetting(shortcut.action)
                                },
                            )
                        }
                    }
                    results.webQuery?.let { web ->
                        SearchSectionHeader(axylString(R.string.search_section_web), metrics)
                        SearchResultRow(
                            title = axylString(R.string.search_web_title, web),
                            subtitle = axylString(R.string.browser),
                            metrics = metrics,
                            onClickLabel = axylString(R.string.search_web, web),
                            onClick = {
                                dismiss()
                                onWebSearch(web)
                            },
                            leading = {
                                WebGlyph(
                                    modifier = Modifier.size(metrics.dp(Tuning.SearchResultIconDp)),
                                    color = axylPrimaryText,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionHeader(text: String, metrics: HomeMetrics) {
    if (metrics.landscape) return
    Text(
        text = text,
        style = customTextStyle(
            metrics = metrics,
            fontSizeSp = Tuning.SearchSectionLabelFontSizeSp,
            weight = FontWeight.SemiBold,
            color = axylSecondaryText,
        ),
        modifier = Modifier.padding(
            start = metrics.dp(4f),
            top = metrics.dp(Tuning.SearchSectionLabelTopDp),
            bottom = metrics.dp(Tuning.SearchSectionLabelBottomDp),
        ),
    )
}

@Composable
private fun SettingsShortcutRow(
    shortcut: SettingsShortcut,
    metrics: HomeMetrics,
    accent: Color,
    onClick: () -> Unit,
) {
    val title = settingsShortcutTitle(shortcut.id)
    SearchResultRow(
        title = title,
        subtitle = axylString(R.string.settings_shortcut),
        metrics = metrics,
        onClickLabel = axylString(R.string.open_settings_shortcut, title),
        onClick = onClick,
        leading = {
            SettingsShortcutGlyph(
                modifier = Modifier.size(metrics.dp(Tuning.SearchResultIconDp)),
                color = accent,
            )
        },
    )
}

@Composable
private fun SearchResultRow(
    title: String,
    subtitle: String,
    metrics: HomeMetrics,
    onClickLabel: String,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    accent: Color = Color(Tuning.DefaultAccentArgb),
    pressController: PressSheetController? = null,
    onLongPress: ((PressAnchor) -> Unit)? = null,
    longClickLabel: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val iconSlot: @Composable () -> Unit = {
        Box(
            modifier = Modifier.size(metrics.dp(Tuning.SearchResultIconDp)),
            contentAlignment = Alignment.Center,
        ) { leading() }
    }
    val textSlot: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            Text(
                text = title,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SearchResultTitleFontSizeSp,
                    weight = FontWeight.SemiBold,
                    color = axylPrimaryText,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (metrics.mirrored) TextAlign.End else TextAlign.Start,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = subtitle,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SearchResultSubtitleFontSizeSp,
                    weight = FontWeight.Normal,
                    color = axylSecondaryText,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (metrics.mirrored) TextAlign.End else TextAlign.Start,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    val interactionModifier = if (pressController != null && onLongPress != null) {
        Modifier.pressAndHold(
            key = "search:$title:$subtitle",
            controller = pressController,
            onTap = { onClick() },
            onLongPress = onLongPress,
            onClickLabel = onClickLabel,
            onLongClickLabel = longClickLabel,
            accent = accent,
        )
    } else {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            role = Role.Button,
            onClickLabel = onClickLabel,
            onClick = onClick,
        )
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(
                metrics.dp(
                    metrics.touchSizeDp(
                        if (metrics.landscape) Tuning.LandscapeMinTouchDp else Tuning.SearchResultRowHeightDp,
                    ),
                ),
            )
            .clip(RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp)))
            .then(interactionModifier)
            .padding(horizontal = metrics.dp(8f)),
    ) {
        if (metrics.mirrored) {
            textSlot(Modifier.weight(1f))
            Spacer(Modifier.width(metrics.dp(Tuning.SearchResultIconGapDp)))
            iconSlot()
        } else {
            iconSlot()
            Spacer(Modifier.width(metrics.dp(Tuning.SearchResultIconGapDp)))
            textSlot(Modifier.weight(1f))
        }
    }
}
