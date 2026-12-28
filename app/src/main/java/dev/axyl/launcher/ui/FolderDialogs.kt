package dev.axyl.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.axyl.launcher.R
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.ui.press.LocalReducedMotion

/**
 * Lightweight folder chooser opened from app long-press. Existing folders keep their previews
 * and counts; New Folder always comes first so the first folder is one tap away.
 */
@Composable
fun FolderPickerOverlay(
    target: AppEntry,
    folders: List<HomeItemUi.Folder>,
    excludedFolderId: String?,
    iconVersion: Int,
    iconFor: (String) -> ImageBitmap?,
    metrics: HomeMetrics,
    accent: Color,
    iconsMasked: Boolean,
    onDismiss: () -> Unit,
    onNewFolder: () -> Unit,
    onPickFolder: (HomeItemUi.Folder) -> Unit,
) {
    val candidates = remember(folders, excludedFolderId) {
        folders.filter { it.id != excludedFolderId }
    }
    BackHandler(onBack = onDismiss)
    val reducedMotion = LocalReducedMotion.current
    val openMs = if (reducedMotion) Tuning.FolderReducedMotionMs else Tuning.FolderScrimOpenMs
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val progress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(openMs, easing = Tuning.SheetOpenEasing),
        label = "folder-picker",
    )
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Tuning.SheetScrim.copy(alpha = Tuning.SheetScrim.alpha * progress))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        contentAlignment = Alignment.Center,
    ) {
        val cardShape = RoundedCornerShape(metrics.dp(Tuning.FolderPickerCornerDp))
        val maxCardHeight = maxHeight * Tuning.FolderPickerMaxHeightFraction
        Column(
            modifier = Modifier
                .padding(horizontal = metrics.dp(Tuning.FolderPanelSideMarginDp))
                .widthIn(max = metrics.dp(Tuning.FolderPickerMaxWidthDp))
                .fillMaxWidth()
                .heightIn(max = maxCardHeight)
                .graphicsLayer {
                    alpha = progress
                    val panelScale = if (reducedMotion) {
                        1f
                    } else {
                        Tuning.FolderOpenStartScale + (1f - Tuning.FolderOpenStartScale) * progress
                    }
                    scaleX = panelScale
                    scaleY = panelScale
                }
                .clip(cardShape)
                .background(Tuning.SheetBackground)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(Tuning.FolderPickerPaddingDp.dp),
        ) {
            Text(
                text = axylString(R.string.add_to_folder_title),
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.FolderPickerTitleFontSizeSp,
                    weight = FontWeight.Bold,
                    color = axylPrimaryText,
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(metrics.dp(Tuning.FolderPickerRowGapDp)))
            Text(
                text = target.label,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.FolderPickerSubtitleFontSizeSp,
                    weight = FontWeight.Medium,
                    color = axylSecondaryText,
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(metrics.dp(Tuning.FolderPickerRowGapDp + 6f)))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                PickerRow(
                    metrics = metrics,
                    accent = accent,
                    label = axylString(R.string.new_folder_action),
                    countLabel = null,
                    onClickLabel = axylString(R.string.new_folder_for_app, target.label),
                    onClick = onNewFolder,
                    preview = {
                        Box(
                            modifier = Modifier
                                .size(metrics.dp(Tuning.FolderPickerIconSizeDp))
                                .clip(RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp)))
                                .background(accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            PlusGlyph(
                                modifier = Modifier.size(metrics.dp(Tuning.FavoriteEditorAddGlyphSizeDp)),
                                color = contentColorOn(accent),
                            )
                        }
                    },
                )
                candidates.forEach { folder ->
                    Spacer(Modifier.height(metrics.dp(Tuning.FolderPickerRowGapDp)))
                    PickerRow(
                        metrics = metrics,
                        accent = accent,
                        label = folder.name,
                        countLabel = axylPlural(R.plurals.app_count, folder.apps.size, folder.apps.size),
                        onClickLabel = axylString(R.string.add_app_to_folder, target.label, folder.name),
                        onClick = { onPickFolder(folder) },
                        preview = {
                            FolderTile(
                                apps = folder.apps,
                                iconVersion = iconVersion,
                                iconFor = iconFor,
                                size = metrics.dp(Tuning.FolderPickerIconSizeDp),
                                metrics = metrics,
                                accent = accent,
                                iconsMasked = iconsMasked,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PickerRow(
    metrics: HomeMetrics,
    accent: Color,
    label: String,
    countLabel: String?,
    onClickLabel: String,
    onClick: () -> Unit,
    preview: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = metrics.dp(metrics.touchSizeDp(Tuning.FolderPickerRowHeightDp)))
            .clip(RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp)))
            .background(Tuning.SheetCard)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = onClickLabel,
                onClick = onClick,
            )
            .padding(horizontal = metrics.dp(Tuning.FolderPickerRowPaddingDp)),
    ) {
        preview()
        Spacer(Modifier.width(metrics.dp(Tuning.SheetIconTextGapDp)))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.SheetRowTitleFontSizeSp,
                    weight = FontWeight.Medium,
                    color = axylPrimaryText,
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (countLabel != null) {
                Text(
                    text = countLabel,
                    style = customTextStyle(
                        metrics = metrics,
                        fontSizeSp = Tuning.FolderPickerSubtitleFontSizeSp,
                        weight = FontWeight.Normal,
                        color = axylSecondaryText,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** Small modal name editor shared by create and rename. */
@Composable
fun FolderNameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    body: String? = null,
    metrics: HomeMetrics,
    accent: Color,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(initial) { mutableStateOf(initial) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    DisposableEffect(Unit) {
        onDispose { keyboard?.hide() }
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(60)
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
            // The field may not be attached on the first frame.
        }
        keyboard?.show()
    }
    val cleaned = draft.trim()
    val canConfirm = cleaned.isNotEmpty()
    fun confirm() {
        if (!canConfirm) return
        keyboard?.hide()
        onConfirm(cleaned)
    }
    fun cancel() {
        keyboard?.hide()
        onDismiss()
    }
    DialogShell(title = title, metrics = metrics, onDismiss = ::cancel) { maxHeight ->
        Text(
            text = title,
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.FolderDialogTitleFontSizeSp,
                weight = FontWeight.Bold,
                color = axylPrimaryText,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        if (body != null) {
            Spacer(Modifier.height(metrics.dp(Tuning.FolderDialogGapDp)))
            Text(
                text = body,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.FolderDialogBodyFontSizeSp,
                    weight = FontWeight.Normal,
                    color = axylSecondaryText,
                ),
            )
        }
        Spacer(Modifier.height(metrics.dp(Tuning.FolderDialogGapDp)))
        val fieldShape = RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(metrics.dp(metrics.touchSizeDp(Tuning.FolderDialogFieldHeightDp)))
                .clip(fieldShape)
                .background(Tuning.SheetCard),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (draft.isEmpty()) {
                Text(
                    text = axylString(R.string.folder_name),
                    style = customTextStyle(
                        metrics = metrics,
                        fontSizeSp = Tuning.FolderDialogFieldFontSizeSp,
                        weight = FontWeight.Normal,
                        color = axylSecondaryText,
                    ),
                    modifier = Modifier.padding(horizontal = metrics.dp(Tuning.FolderDialogFieldPaddingDp)),
                )
            }
            BasicTextField(
                value = draft,
                onValueChange = { draft = it.take(Tuning.ContextMenuRenameMaxLength) },
                singleLine = true,
                textStyle = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.FolderDialogFieldFontSizeSp,
                    weight = FontWeight.Medium,
                    color = axylPrimaryText,
                ),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { confirm() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = metrics.dp(Tuning.FolderDialogFieldPaddingDp))
                    .focusRequester(focusRequester),
            )
        }
        Spacer(Modifier.height(metrics.dp(Tuning.FolderDialogGapDp + 4f)))
        DialogButtons(
            metrics = metrics,
            accent = accent,
            cancelLabel = axylString(R.string.cancel),
            confirmLabel = confirmLabel,
            confirmEnabled = canConfirm,
            danger = false,
            onCancel = ::cancel,
            onConfirm = ::confirm,
        )
    }
}

/** Non-destructive folder removal confirmation (apps always return to Home). */
@Composable
fun FolderConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    metrics: HomeMetrics,
    accent: Color,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    DialogShell(title = title, metrics = metrics, onDismiss = onDismiss) {
        Text(
            text = title,
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.FolderDialogTitleFontSizeSp,
                weight = FontWeight.Bold,
                color = axylPrimaryText,
            ),
        )
        Spacer(Modifier.height(metrics.dp(Tuning.FolderDialogGapDp)))
        Text(
            text = body,
            style = customTextStyle(
                metrics = metrics,
                fontSizeSp = Tuning.FolderDialogBodyFontSizeSp,
                weight = FontWeight.Normal,
                color = axylSecondaryText,
            ),
        )
        Spacer(Modifier.height(metrics.dp(Tuning.FolderDialogGapDp + 4f)))
        DialogButtons(
            metrics = metrics,
            accent = accent,
            cancelLabel = axylString(R.string.cancel),
            confirmLabel = confirmLabel,
            confirmEnabled = true,
            danger = true,
            onCancel = onDismiss,
            onConfirm = onConfirm,
        )
    }
}

@Composable
private fun DialogShell(
    title: String,
    metrics: HomeMetrics,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.(Dp) -> Unit,
) {
    AxylModalDialog(
        paneTitle = title,
        onDismissRequest = onDismiss,
        dismissOnBackPress = true,
        scrimAlpha = 0f,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Tuning.SheetScrim)
                .imePadding()
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
            contentAlignment = Alignment.Center,
        ) {
            val maxHeight = maxHeight * 0.92f
            Column(
                modifier = Modifier
                    .padding(horizontal = metrics.dp(Tuning.FolderPanelSideMarginDp))
                    .widthIn(max = metrics.dp(Tuning.FolderDialogMaxWidthDp))
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .clip(RoundedCornerShape(metrics.dp(Tuning.FolderDialogCornerDp)))
                    .background(Tuning.SheetBackground)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .verticalScroll(rememberScrollState())
                    .padding(metrics.dp(Tuning.FolderDialogPaddingDp)),
            ) {
                content(maxHeight)
            }
        }
    }
}

@Composable
private fun DialogButtons(
    metrics: HomeMetrics,
    accent: Color,
    cancelLabel: String,
    confirmLabel: String,
    confirmEnabled: Boolean,
    danger: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val confirmColor = if (danger) Tuning.ContextMenuDestructive else accent
    val buttonShape = RoundedCornerShape(metrics.dp(Tuning.SheetCardCornerDp))
    Row(modifier = Modifier.fillMaxWidth()) {
        val cancelInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(metrics.dp(metrics.touchSizeDp(Tuning.FolderDialogButtonHeightDp)))
                .clip(buttonShape)
                .background(Tuning.SheetCard)
                .clickable(
                    interactionSource = cancelInteraction,
                    indication = null,
                    role = Role.Button,
                ) { onCancel() },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = cancelLabel,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.FolderDialogButtonFontSizeSp,
                    weight = FontWeight.Bold,
                    color = axylPrimaryText,
                ),
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(metrics.dp(Tuning.FolderDialogButtonGapDp)))
        val confirmInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(metrics.dp(metrics.touchSizeDp(Tuning.FolderDialogButtonHeightDp)))
                .clip(buttonShape)
                .background(if (confirmEnabled) confirmColor else Tuning.SheetCard)
                .clickable(
                    interactionSource = confirmInteraction,
                    indication = null,
                    enabled = confirmEnabled,
                    role = Role.Button,
                    onClick = onConfirm,
                )
                .semantics { contentDescription = confirmLabel },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = confirmLabel,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.FolderDialogButtonFontSizeSp,
                    weight = FontWeight.Bold,
                    color = if (confirmEnabled) contentColorOn(confirmColor) else axylSecondaryText,
                ),
                maxLines = 1,
            )
        }
    }
}
