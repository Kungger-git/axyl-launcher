package dev.axyl.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.R
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.apps.AppShortcut
import dev.axyl.launcher.apps.ShortcutLoader
import dev.axyl.launcher.data.IconShape
import dev.axyl.launcher.data.SettingsCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Long-press menu shared by home favorites, letter/launcher lists and the Favorites editor:
 * add/remove favorite, rename, hide, app info and uninstall. It renders above the settings sheet.
 */
@Composable
fun AppContextMenu(
    app: AppEntry,
    isFavorite: Boolean,
    isRenamed: Boolean,
    icon: ImageBitmap?,
    metrics: HomeMetrics,
    accent: Color,
    onDismiss: () -> Unit,
    onToggleFavorite: (Boolean) -> Unit,
    onRename: (String?) -> Unit,
    onHide: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onLaunchShortcut: (String) -> Unit = {},
    iconsMasked: Boolean = false,
    startRenaming: Boolean = false,
) {
    AxylModalDialog(
        paneTitle = axylString(R.string.pane_app_options, app.label),
        onDismissRequest = onDismiss,
        dismissOnBackPress = false,
    ) {
        AppContextMenuContent(
            app = app,
            isFavorite = isFavorite,
            isRenamed = isRenamed,
            icon = icon,
            metrics = metrics,
            accent = accent,
            onDismiss = onDismiss,
            onToggleFavorite = onToggleFavorite,
            onRename = onRename,
            onHide = onHide,
            onAppInfo = onAppInfo,
            onUninstall = onUninstall,
            onLaunchShortcut = onLaunchShortcut,
            iconsMasked = iconsMasked,
            startRenaming = startRenaming,
        )
    }
}

@Composable
private fun AppContextMenuContent(
    app: AppEntry,
    isFavorite: Boolean,
    isRenamed: Boolean,
    icon: ImageBitmap?,
    metrics: HomeMetrics,
    accent: Color,
    onDismiss: () -> Unit,
    onToggleFavorite: (Boolean) -> Unit,
    onRename: (String?) -> Unit,
    onHide: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onLaunchShortcut: (String) -> Unit = {},
    iconsMasked: Boolean = false,
    startRenaming: Boolean = false,
) {
    var renaming by remember(app.key, startRenaming) { mutableStateOf(startRenaming) }
    var draft by remember(app.key) { mutableStateOf(app.label) }
    var shortcuts by remember(app.key) { mutableStateOf(emptyList<AppShortcut>()) }
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val shape = RoundedCornerShape(metrics.dp(Tuning.ContextMenuCornerDp))

    LaunchedEffect(app.key) {
        shortcuts = withContext(Dispatchers.IO) {
            ShortcutLoader.load(context, app)
        }
    }

    BackHandler {
        if (renaming) {
            renaming = false
            keyboard?.hide()
        } else {
            onDismiss()
        }
    }

    LaunchedEffect(renaming) {
        if (renaming) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    val landscapeGeometry = metrics.landscapeGeometry
    val landscapeBounds = if (metrics.landscape) {
        LandscapeLayout.contextMenuBounds(landscapeGeometry)
    } else {
        null
    }
    val outerModifier = if (landscapeBounds != null) {
        Modifier
            .fillMaxSize()
            .imePadding()
            .padding(
                start = metrics.dp(landscapeGeometry.safeBounds.left),
                end = metrics.dp(landscapeGeometry.insets.right),
                top = metrics.dp(landscapeGeometry.safeBounds.top),
                bottom = metrics.dp(landscapeGeometry.insets.bottom),
            )
    } else {
        Modifier
            .fillMaxSize()
            .imePadding()
    }
    Box(
        modifier = outerModifier,
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Tuning.ContextMenuScrim)
                .pointerInput(Unit) {
                    detectTapGestures { onDismiss() }
                },
        )
        Column(
            modifier = Modifier
                .width(
                    metrics.dp(
                        if (landscapeBounds != null) landscapeBounds.width else Tuning.ContextMenuWidthDp,
                    ),
                )
                .heightIn(
                    max = metrics.dp(
                        if (landscapeBounds != null) landscapeBounds.height else Tuning.ContextMenuMaxHeightDp,
                    ),
                )
                .clip(shape)
                .background(Tuning.SheetCard)
                .verticalScroll(rememberScrollState())
                .padding(vertical = metrics.dp(6f)),
        ) {
            val compactRename = metrics.landscape && renaming
            if (!compactRename) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = metrics.dp(Tuning.ContextMenuHeaderPaddingDp),
                        vertical = metrics.dp(12f),
                    ),
            ) {
                AppIcon(
                    bitmap = icon,
                    size = metrics.dp(Tuning.ContextMenuHeaderIconDp),
                    masked = iconsMasked,
                )
                Spacer(Modifier.width(metrics.dp(14f)))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        style = menuTextStyle(
                            metrics = metrics,
                            fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                            weight = FontWeight.SemiBold,
                            color = axylPrimaryText,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(metrics.dp(2f)))
                    Text(
                        text = app.packageName,
                        style = menuTextStyle(
                            metrics = metrics,
                            fontSizeSp = Tuning.SheetNoteFontSizeSp,
                            weight = FontWeight.Normal,
                            color = axylSecondaryText,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (app.isSecondaryProfile) {
                        Text(
                            text = axylString(R.string.profile_label, app.profileLabel ?: axylString(R.string.profile_default_label)),
                            style = menuTextStyle(
                                metrics = metrics,
                                fontSizeSp = Tuning.SheetNoteFontSizeSp,
                                weight = FontWeight.Medium,
                                color = accent,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = metrics.dp(Tuning.ContextMenuHeaderPaddingDp))
                    .height(metrics.dp(1f))
                    .background(Tuning.SheetDivider),
            )
            Spacer(Modifier.height(metrics.dp(4f)))
            }

            if (renaming) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = metrics.dp(Tuning.ContextMenuHeaderPaddingDp),
                        vertical = metrics.dp(if (metrics.landscape) 4f else 8f),
                    ),
                ) {
                    if (!metrics.landscape) {
                        Text(
                            text = axylString(R.string.rename_app),
                            style = menuTextStyle(
                                metrics = metrics,
                                fontSizeSp = Tuning.SheetSectionLabelFontSizeSp,
                                weight = FontWeight.Medium,
                                color = axylSecondaryText,
                            ),
                        )
                        Spacer(Modifier.height(metrics.dp(8f)))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(metrics.dp(metrics.touchSizeDp(Tuning.ContextMenuRenameFieldHeightDp)))
                            .clip(RoundedCornerShape(metrics.dp(Tuning.ContextMenuButtonCornerDp)))
                            .background(Tuning.SheetChipIdle)
                            .border(
                                width = metrics.dp(1f),
                                color = accent,
                                shape = RoundedCornerShape(metrics.dp(Tuning.ContextMenuButtonCornerDp)),
                            )
                            .padding(horizontal = metrics.dp(12f)),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        BasicTextField(
                            value = draft,
                            onValueChange = { value ->
                                draft = SettingsCodec.cleanLabel(value).take(Tuning.ContextMenuRenameMaxLength)
                            },
                            singleLine = true,
                            textStyle = menuTextStyle(
                                metrics = metrics,
                                fontSizeSp = Tuning.ContextMenuRowFontSizeSp,
                                weight = FontWeight.Medium,
                                color = axylPrimaryText,
                            ),
                            cursorBrush = SolidColor(accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                        )
                    }
                    Spacer(Modifier.height(metrics.dp(if (metrics.landscape) 4f else 10f)))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isRenamed) {
                            MenuTextButton(
                                label = axylString(R.string.reset),
                                metrics = metrics,
                                primary = false,
                                onClick = {
                                    keyboard?.hide()
                                    onRename(null)
                                    onDismiss()
                                },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        MenuTextButton(
                            label = axylString(R.string.cancel),
                            metrics = metrics,
                            primary = false,
                            onClick = {
                                renaming = false
                                keyboard?.hide()
                            },
                        )
                        Spacer(Modifier.width(metrics.dp(8f)))
                        MenuTextButton(
                            label = axylString(R.string.save),
                            metrics = metrics,
                            primary = true,
                            accent = accent,
                            onClick = {
                                val cleaned = SettingsCodec.cleanLabel(draft)
                                keyboard?.hide()
                                onRename(cleaned.ifEmpty { null })
                                onDismiss()
                            },
                        )
                    }
                }
            } else {
                if (shortcuts.isNotEmpty()) {
                    shortcuts.take(Tuning.ContextMenuShortcutMax).forEach { shortcut ->
                        MenuShortcutRow(
                            shortcut = shortcut,
                            metrics = metrics,
                            iconsMasked = iconsMasked,
                            onClick = {
                                onDismiss()
                                onLaunchShortcut(shortcut.id)
                            },
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = metrics.dp(Tuning.ContextMenuHeaderPaddingDp))
                            .height(metrics.dp(1f))
                            .background(Tuning.SheetDivider),
                    )
                    Spacer(Modifier.height(metrics.dp(4f)))
                }
                MenuActionRow(
                    label = if (isFavorite) axylString(R.string.remove_from_home) else axylString(R.string.add_to_home),
                    metrics = metrics,
                    onClick = {
                        onToggleFavorite(!isFavorite)
                        onDismiss()
                    },
                )
                MenuActionRow(
                    label = axylString(R.string.rename),
                    metrics = metrics,
                    onClick = {
                        draft = app.label
                        renaming = true
                    },
                )
                MenuActionRow(
                    label = axylString(R.string.hide),
                    metrics = metrics,
                    onClick = {
                        onHide()
                        onDismiss()
                    },
                )
                MenuActionRow(
                    label = axylString(R.string.app_info),
                    metrics = metrics,
                    onClick = {
                        onAppInfo()
                        onDismiss()
                    },
                )
                MenuActionRow(
                    label = axylString(R.string.uninstall),
                    metrics = metrics,
                    destructive = true,
                    onClick = {
                        onUninstall()
                        onDismiss()
                    },
                )
            }
        }
    }
}

@Composable
private fun MenuShortcutRow(
    shortcut: AppShortcut,
    metrics: HomeMetrics,
    iconsMasked: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(metrics.dp(metrics.touchSizeDp(Tuning.ContextMenuShortcutRowHeightDp)))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = shortcut.label,
            ) { onClick() }
            .padding(horizontal = metrics.dp(Tuning.ContextMenuRowPaddingDp)),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(
                bitmap = shortcut.icon,
                size = metrics.dp(Tuning.ContextMenuShortcutIconDp),
                masked = iconsMasked,
            )
            Spacer(Modifier.width(metrics.dp(Tuning.ContextMenuShortcutGapDp)))
            Text(
                text = shortcut.label,
                style = menuTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.ContextMenuShortcutFontSizeSp,
                    weight = FontWeight.Medium,
                    color = axylPrimaryText,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MenuActionRow(
    label: String,
    metrics: HomeMetrics,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(metrics.dp(metrics.touchSizeDp(Tuning.ContextMenuRowHeightDp)))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
            ) { onClick() }
            .padding(horizontal = metrics.dp(Tuning.ContextMenuRowPaddingDp)),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            style = menuTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.ContextMenuRowFontSizeSp,
                weight = FontWeight.Medium,
                color = if (destructive) Tuning.ContextMenuDestructive else axylPrimaryText,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun MenuTextButton(
    label: String,
    metrics: HomeMetrics,
    primary: Boolean,
    onClick: () -> Unit,
    accent: Color = Tuning.SheetSwitchTrackOn,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(metrics.dp(Tuning.ContextMenuButtonCornerDp))
    Box(
        modifier = Modifier
            .height(metrics.dp(metrics.touchSizeDp(Tuning.ContextMenuButtonHeightDp)))
            .clip(shape)
            .background(if (primary) accent else Tuning.SheetChipIdle)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
            ) { onClick() }
            .padding(horizontal = metrics.dp(16f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = menuTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.SheetInfoBodyFontSizeSp,
                weight = FontWeight.SemiBold,
                color = if (primary) contentColorOn(accent) else axylPrimaryText,
            ),
            maxLines = 1,
        )
    }
}

private fun menuTextStyle(
    metrics: HomeMetrics,
    fontSizeSp: Float,
    weight: FontWeight,
    color: Color,
): TextStyle = TextStyle(
    color = color,
    fontFamily = metrics.fontFamily,
    fontSize = metrics.sp(fontSizeSp),
    fontWeight = weight,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)
