package dev.axyl.launcher.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Full-window modal host shared by every Home overlay. The [Dialog] creates a separate window
 * so assistive technology and keyboard focus stay inside the overlay until it closes, while the
 * existing scrim, animation, IME and custom Back handlers inside [content] stay authoritative.
 */
@Composable
internal fun AxylModalDialog(
    paneTitle: String,
    onDismissRequest: () -> Unit,
    dismissOnBackPress: Boolean,
    modifier: Modifier = Modifier,
    scrimAlpha: Float? = null,
    content: @Composable () -> Unit,
) {
    val baseProperties = DialogProperties(
        dismissOnBackPress = dismissOnBackPress,
        dismissOnClickOutside = false,
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
    )
    val properties = if (scrimAlpha != null) {
        DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            scrimAlpha = scrimAlpha,
        )
    } else {
        baseProperties
    }
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties,
    ) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
                // The dialog window may not be attached yet on its first frame.
            }
        }
        Box(
            modifier = modifier
                .fillMaxSize()
                .focusRequester(focusRequester)
                .focusable()
                .semantics {
                    this.paneTitle = paneTitle
                    isTraversalGroup = true
                },
        ) {
            content()
        }
    }
}

/** Same full-window modal host with a fully transparent window scrim for the live clock picker. */
@Composable
internal fun AxylTransparentModalDialog(
    paneTitle: String,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    AxylModalDialog(
        paneTitle = paneTitle,
        onDismissRequest = onDismissRequest,
        dismissOnBackPress = true,
        scrimAlpha = 0f,
        content = content,
    )
}
