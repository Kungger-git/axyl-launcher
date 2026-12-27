package dev.axyl.launcher.ui.clock

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.clock.ClockTimeState
import dev.axyl.launcher.data.ClockAlignment
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Measures its natural-size content once and scales the whole group down only when the fixed
 * clock slot (including enlarged system fonts) cannot contain it. At the default phone font
 * scale and Terminal defaults the scale is exactly 1, so nothing moves.
 */
@Composable
fun ClockFitBox(
    alignment: Alignment,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    SubcomposeLayout(modifier) { constraints ->
        val maxWidth = constraints.maxWidth.coerceAtLeast(0)
        val maxHeight = constraints.maxHeight.coerceAtLeast(0)
        val measurable = subcompose(0, content)
        val placeables = measurable.map { it.measure(Constraints()) }
        val naturalWidth = placeables.maxOfOrNull { it.width } ?: 0
        val naturalHeight = placeables.maxOfOrNull { it.height } ?: 0
        val scale = when {
            naturalWidth <= 0 && naturalHeight <= 0 -> 1f
            naturalWidth <= 0 -> min(1f, maxHeight.toFloat() / naturalHeight)
            naturalHeight <= 0 -> min(1f, maxWidth.toFloat() / naturalWidth)
            else -> min(1f, min(maxWidth.toFloat() / naturalWidth, maxHeight.toFloat() / naturalHeight))
        }.coerceAtLeast(0.2f)
        val scaledWidth = (naturalWidth * scale).roundToInt()
        val scaledHeight = (naturalHeight * scale).roundToInt()
        val offset = alignment.align(
            size = androidx.compose.ui.unit.IntSize(scaledWidth, scaledHeight),
            space = androidx.compose.ui.unit.IntSize(maxWidth, maxHeight),
            layoutDirection = layoutDirection,
        )
        layout(maxWidth, maxHeight) {
            placeables.forEach { placeable ->
                placeable.placeWithLayer(offset) {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0f)
                }
            }
        }
    }
}

@Immutable
data class ClockShadowSpec(
    val offsetXDp: Float,
    val offsetYDp: Float,
    val blurDp: Float,
    val color: Color,
)

@Composable
fun rememberClockShadow(spec: ClockTextShadow): Shadow {
    val density = LocalDensity.current
    return remember(spec, density) {
        Shadow(
            color = spec.color,
            offset = androidx.compose.ui.geometry.Offset(
                with(density) { spec.offsetXDp.dp.toPx() },
                with(density) { spec.offsetYDp.dp.toPx() },
            ),
            blurRadius = with(density) { spec.blurDp.dp.toPx() },
        )
    }
}

/**
 * Builds a single-line text style from design tokens. Line height is trimmed to the glyph box
 * so oversized stacked typography stays tight without font padding.
 */
@Composable
fun rememberClockTextStyle(
    tokens: ClockTokens,
    fontFamily: FontFamily = tokens.fontFamily,
    fontWeight: FontWeight = tokens.fontWeight,
    fontSizeSp: Float = tokens.fontSizeSp,
    letterSpacingSp: Float = tokens.letterSpacingSp,
    lineHeightSp: Float = tokens.lineHeightSp,
    alpha: Float = tokens.alpha,
    color: Color = tokens.color,
    fontStyle: FontStyle = FontStyle.Normal,
    shadowSpec: ClockTextShadow? = tokens.textShadow,
    fontFeatureSettings: String? = tokens.fontFeatureSettings,
): TextStyle {
    val shadow = shadowSpec?.let { rememberClockShadow(it) }
    return remember(
        fontFamily, fontWeight, fontSizeSp, letterSpacingSp, lineHeightSp,
        alpha, color, fontStyle, shadow, fontFeatureSettings,
    ) {
        TextStyle(
            color = color.copy(alpha = (color.alpha * alpha).coerceIn(0f, 1f)),
            fontFamily = fontFamily,
            fontSize = fontSizeSp.sp,
            fontWeight = fontWeight,
            fontStyle = fontStyle,
            letterSpacing = letterSpacingSp.sp,
            lineHeight = lineHeightSp.sp,
            shadow = shadow,
            fontFeatureSettings = fontFeatureSettings,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both,
            ),
        )
    }
}

/** Soft radial scrim behind a text block; alpha is deliberately low so the wallpaper remains present. */
fun Modifier.clockScrim(scrim: ClockScrim?): Modifier {
    if (scrim == null) return this
    return this
        .drawBehind {
            // Inscribed circle so the scrim fades to fully transparent on every edge midpoint
            // and corner; no rectangular box edge shows against flat wallpaper.
            val radius = (min(size.width, size.height) * 0.5f).coerceAtLeast(1f)
            drawRect(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to scrim.color.copy(alpha = scrim.alpha),
                        0.55f to scrim.color.copy(alpha = scrim.alpha * 0.42f),
                        1f to Color.Transparent,
                    ),
                    center = center,
                    radius = radius,
                ),
            )
        }
        .padding(scrim.paddingDp.dp)
}

fun ClockDateTokens.displayText(time: ClockTimeState): String {
    val raw = if (iso) time.isoDate else time.dateText
    return if (uppercase) raw.uppercase(time.locale) else raw
}

fun ClockTokens.fitAlignment(): Alignment = when {
    alignment == ClockAlignment.Center -> Alignment.BottomCenter
    mirrored -> Alignment.BottomEnd
    else -> Alignment.BottomStart
}

fun ClockTokens.dateAlignment(): TextAlign = when {
    alignment == ClockAlignment.Center -> TextAlign.Center
    mirrored -> TextAlign.End
    else -> TextAlign.Start
}

/**
 * Optical column width for non-Terminal styles. On Home portrait the column stops short of the
 * search + system capsule so left/right anchored styles never sit underneath it; landscape uses
 * its own pane and the picker previews keep the full cap.
 */
fun clockContentColumnWidthDp(
    viewport: ClockViewport,
    maxWidthDp: Float? = null,
): Float {
    val homePortrait = !viewport.landscape && !viewport.isPreview
    val designCap = if (homePortrait) {
        val clearOfCapsule = viewport.windowWidthDp -
            Tuning.ClockLeftDp -
            Tuning.ClockSearchClearanceWidthDp -
            Tuning.SearchButtonMarginDp -
            8f
        val base = min(Tuning.ClockContentMaxWidthDp, clearOfCapsule.coerceAtLeast(120f))
        if (maxWidthDp != null) min(base, maxWidthDp) else base
    } else {
        Tuning.ClockContentMaxWidthDp
    }
    return min(designCap, viewport.widthDp).coerceAtLeast(1f)
}

/**
 * Column origin within the clock slot. Home portrait anchors every alignment (including Center)
 * to the safe optical column so nothing can extend under the search + system capsule; landscape
 * and picker previews keep the original center/leading/trailing placement.
 */
fun clockContentColumnLeftDp(
    viewport: ClockViewport,
    alignment: ClockAlignment,
    mirrored: Boolean,
    columnWidthDp: Float,
): Float {
    val homePortrait = !viewport.landscape && !viewport.isPreview
    val leftInWindow = when {
        homePortrait && mirrored -> viewport.windowWidthDp - Tuning.ClockLeftDp - columnWidthDp
        homePortrait -> Tuning.ClockLeftDp
        alignment == ClockAlignment.Center ->
            viewport.slotLeftDp + viewport.widthDp / 2f - columnWidthDp / 2f
        mirrored ->
            viewport.windowWidthDp - Tuning.ClockLeftDp - columnWidthDp
        else -> Tuning.ClockLeftDp
    }
    return (leftInWindow - viewport.slotLeftDp)
        .coerceIn(0f, (viewport.widthDp - columnWidthDp).coerceAtLeast(0f))
}

/**
 * Natural content + scrim wrapper used by every non-Terminal style. Content is fitted inside a
 * fixed optical column anchored to the shared left edge (or centered / mirrored to the trailing
 * edge), keeping clear of the search capsule at every font scale.
 */
@Composable
fun ClockStyledContent(
    tokens: ClockTokens,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val viewport = LocalClockViewport.current
    val columnWidth = clockContentColumnWidthDp(
        viewport = viewport,
        maxWidthDp = LocalClockColumnMaxWidthDp.current,
    )
    val columnLeftInSlot = clockContentColumnLeftDp(
        viewport = viewport,
        alignment = tokens.alignment,
        mirrored = tokens.mirrored,
        columnWidthDp = columnWidth,
    )
    Box(modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .offset(x = columnLeftInSlot.dp)
                .size(width = columnWidth.dp, height = viewport.heightDp.dp),
        ) {
            ClockFitBox(
                alignment = tokens.fitAlignment(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier.clockScrim(tokens.scrim),
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
fun Modifier.clockTimeInteraction(onClickLabel: String = "Open alarms"): Modifier {
    val interactions = LocalClockInteractions.current ?: return this
    val source = remember { MutableInteractionSource() }
    return combinedClickable(
        interactionSource = source,
        indication = null,
        role = Role.Button,
        onClickLabel = onClickLabel,
        onLongClickLabel = "Change clock style",
        onClick = interactions.onTimeClick,
        onLongClick = interactions.onLongPress,
    )
}

@Composable
fun Modifier.clockDateInteraction(): Modifier {
    val interactions = LocalClockInteractions.current ?: return this
    val source = remember { MutableInteractionSource() }
    return combinedClickable(
        interactionSource = source,
        indication = null,
        role = Role.Button,
        onClickLabel = "Open Today",
        onLongClickLabel = "Change clock style",
        onClick = interactions.onDateClick,
        onLongClick = interactions.onLongPress,
    )
}

/** Date line shared by styles; absent when the user turns Show date off. */
@Composable
fun ClockDateLine(
    time: ClockTimeState,
    tokens: ClockTokens,
    modifier: Modifier = Modifier,
) {
    val date = tokens.date ?: return
    val style = rememberClockTextStyle(
        tokens = tokens,
        fontFamily = date.fontFamily,
        fontWeight = date.fontWeight,
        fontSizeSp = date.fontSizeSp,
        letterSpacingSp = date.letterSpacingSp,
        lineHeightSp = date.lineHeightSp,
        alpha = date.alpha,
        fontStyle = date.fontStyle,
        shadowSpec = date.textShadow ?: tokens.textShadow,
    )
    Text(
        text = date.displayText(time),
        style = style,
        color = tokens.color,
        maxLines = 1,
        softWrap = false,
        textAlign = tokens.dateAlignment(),
        modifier = modifier.clockDateInteraction(),
    )
}

/** Simple one-line time block shared by several styles. */
@Composable
fun ClockTimeLine(
    text: String,
    tokens: ClockTokens,
    modifier: Modifier = Modifier,
    fontFamily: FontFamily = tokens.fontFamily,
    fontWeight: FontWeight = tokens.fontWeight,
    fontSizeSp: Float = tokens.fontSizeSp,
    letterSpacingSp: Float = tokens.letterSpacingSp,
    lineHeightSp: Float = tokens.lineHeightSp,
    alpha: Float = tokens.alpha,
    color: Color = tokens.color,
    textAlign: TextAlign = TextAlign.Start,
) {
    val style = rememberClockTextStyle(
        tokens = tokens,
        fontFamily = fontFamily,
        fontWeight = fontWeight,
        fontSizeSp = fontSizeSp,
        letterSpacingSp = letterSpacingSp,
        lineHeightSp = lineHeightSp,
        alpha = alpha,
        color = color,
    )
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        textAlign = textAlign,
        modifier = modifier.clockTimeInteraction(),
    )
}

fun ClockTokens.dateBlockPresent(): Boolean = date != null

@Suppress("unused")
private val UnusedLineHeight: TextUnit = TextUnit.Unspecified
