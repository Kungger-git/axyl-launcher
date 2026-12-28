package dev.axyl.launcher.ui.clock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.axyl.launcher.clock.ClockTimeSource
import dev.axyl.launcher.clock.ClockTimeState
import dev.axyl.launcher.data.ClockAlignment
import dev.axyl.launcher.data.ClockPreferences
import dev.axyl.launcher.data.TemperatureUnit
import kotlinx.coroutines.flow.StateFlow

/**
 * Shared clock runtime supplied once by MainActivity. The minute state and clock preferences
 * are StateFlows, so only composables that collect them react to ticks or clock-option changes.
 */
@Immutable
class ClockRuntime(
    val timeSource: ClockTimeSource,
    val preferences: StateFlow<ClockPreferences>,
)

val LocalClockRuntime = staticCompositionLocalOf<ClockRuntime> {
    error("ClockRuntime was not provided")
}

/** Keeps the single time source in sync with the persisted 12/24-hour option. */
@Composable
fun ClockRuntimeSync(runtime: ClockRuntime) {
    val preferences by runtime.preferences.collectAsStateWithLifecycle()
    LaunchedEffect(runtime, preferences.hourFormat) {
        runtime.timeSource.setHourFormat(preferences.hourFormat)
    }
}

/**
 * Fixed clock slot in design dp (the same unit as Tuning). Styles render inside widthDp x
 * heightDp; windowWidthDp/slotLeftDp/slotTopDp let Terminal keep its measured window position.
 */
@Immutable
data class ClockViewport(
    val widthDp: Float,
    val heightDp: Float,
    val slotLeftDp: Float,
    val slotTopDp: Float,
    val windowWidthDp: Float,
    val windowHeightDp: Float,
    val landscape: Boolean,
    val mirrored: Boolean,
    val isPreview: Boolean = false,
) {
    /** Synthetic portrait viewport used by the picker so previews match the real Home slot. */
    companion object {
        const val PREVIEW_WIDTH_DP = 286f
        const val PREVIEW_HEIGHT_DP = 237f
        const val PREVIEW_SLOT_TOP_DP = 44f

        fun preview(mirrored: Boolean = false): ClockViewport = ClockViewport(
            widthDp = PREVIEW_WIDTH_DP,
            heightDp = PREVIEW_HEIGHT_DP,
            slotLeftDp = 0f,
            slotTopDp = PREVIEW_SLOT_TOP_DP,
            windowWidthDp = PREVIEW_WIDTH_DP,
            windowHeightDp = 832f,
            landscape = false,
            mirrored = mirrored,
            isPreview = true,
        )
    }
}

@Immutable
data class ClockTelemetry(
    val batteryPercent: Int? = null,
    val temperatureC: Double? = null,
    val dewPointC: Double? = null,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.Celsius,
    val sunriseMillis: Long? = null,
    val sunsetMillis: Long? = null,
    val nextAlarmMillis: Long? = null,
    val loadAverage: Float? = null,
    val memoryUsedPercent: Int? = null,
    val networkOnline: Boolean? = null,
)

@Immutable
data class ClockTokenInput(
    val preferences: ClockPreferences,
    val viewport: ClockViewport,
    val launcherFont: FontFamily,
    val accent: Color,
    val is24Hour: Boolean,
    val telemetry: ClockTelemetry = ClockTelemetry(),
)

@Immutable
data class ClockTextShadow(
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 1.5f,
    val blurDp: Float = 6f,
    val color: Color,
)

/** Optional soft radial scrim under a style's content for light wallpaper areas. */
@Immutable
data class ClockScrim(
    val color: Color = Color.Black,
    val alpha: Float = 0.24f,
    val paddingDp: Float = 18f,
)

@Immutable
data class ClockDateTokens(
    val fontFamily: FontFamily,
    val fontWeight: FontWeight,
    val fontSizeSp: Float,
    val letterSpacingSp: Float = 0f,
    val lineHeightSp: Float,
    val alpha: Float = 1f,
    val fontStyle: FontStyle = FontStyle.Normal,
    val uppercase: Boolean = false,
    val iso: Boolean = false,
    /** Optical inset from the time's leading edge, in design dp. */
    val insetDp: Float = 0f,
    val gapDp: Float = 7f,
    val textShadow: ClockTextShadow? = null,
)

/**
 * Design tokens per clock theme/style. Every text style consumes these; visual-only styles
 * (Analog) use the same color, accent, scrim, spacing and alignment fields.
 */
@Immutable
data class ClockTokens(
    val fontFamily: FontFamily,
    val fontWeight: FontWeight,
    val fontSizeSp: Float,
    val letterSpacingSp: Float,
    val lineHeightSp: Float,
    val color: Color,
    val alpha: Float,
    val textShadow: ClockTextShadow,
    val spacingDp: Float,
    val alignment: ClockAlignment,
    val accent: Color,
    val mirrored: Boolean,
    val date: ClockDateTokens?,
    val scrim: ClockScrim? = null,
    val fontFeatureSettings: String = "tnum",
    val cursorAnimates: Boolean = true,
    /** Style-specific numeric scale (for example the analog dial diameter). */
    val sizeScale: Float = 1f,
    /** Optional live readings consumed by telemetry-aware styles. */
    val telemetry: ClockTelemetry = ClockTelemetry(),
)

/** Style contract: one file implements this and is added to [ClockStyleRegistry]. */
interface ClockStyle {
    val id: String
    val displayName: String
    val subtitle: String
    val showInPicker: Boolean get() = true

    /** True only for styles that read system load/memory telemetry from [ClockTokenInput]. */
    val usesSystemTelemetry: Boolean get() = false

    fun tokens(input: ClockTokenInput): ClockTokens

    @Composable
    fun Render(time: ClockTimeState, tokens: ClockTokens)
}

/** Clock actions are supplied through composition so styles keep the Render(time, tokens) shape. */
@Immutable
data class ClockInteractions(
    val onTimeClick: () -> Unit,
    val onDateClick: () -> Unit,
    val onLongPress: () -> Unit,
)

val LocalClockInteractions = staticCompositionLocalOf<ClockInteractions?> { null }

/** The current fixed slot geometry, available to layout styles such as Terminal. */
val LocalClockViewport = staticCompositionLocalOf<ClockViewport> {
    ClockViewport.preview()
}

/** Optional portrait cap on the optical column so Home can reserve room for the glance cluster. */
val LocalClockColumnMaxWidthDp = staticCompositionLocalOf<Float?> { null }
