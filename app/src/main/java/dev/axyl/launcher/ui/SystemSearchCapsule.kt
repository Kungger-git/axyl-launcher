package dev.axyl.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.axyl.launcher.Tuning

/**
 * One compact search target: only the magnifier glyph inside the circle. The visited tint stays
 * at or below 15% so the wallpaper remains visible. The whole 48dp circular target is a single
 * accessible Search button.
 */
@Composable
fun SystemSearchCapsule(
    metrics: HomeMetrics,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = CircleShape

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
                contentDescription = "Search"
            }
            .padding(horizontal = metrics.dp(Tuning.SearchCapsuleHorizontalPaddingDp)),
        contentAlignment = Alignment.Center,
    ) {
        SearchGlyph(
            modifier = Modifier.size(metrics.dp(Tuning.SearchCapsuleGlyphDp)),
            color = Tuning.TextPrimary.copy(alpha = 0.82f),
        )
    }
}
