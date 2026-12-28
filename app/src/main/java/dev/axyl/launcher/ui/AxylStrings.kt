package dev.axyl.launcher.ui

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource

/** Resource lookup helper for composables in the launcher UI. */
@Composable
@ReadOnlyComposable
fun axylString(@StringRes id: Int, vararg args: Any): String =
    if (args.isEmpty()) stringResource(id) else stringResource(id, *args)

/** Plural resource lookup for count labels in the launcher UI. */
@Composable
@ReadOnlyComposable
fun axylPlural(@PluralsRes id: Int, quantity: Int, vararg args: Any): String =
    if (args.isEmpty()) {
        pluralStringResource(id, quantity, quantity)
    } else {
        pluralStringResource(id, quantity, *args)
    }
