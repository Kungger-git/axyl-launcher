package dev.axyl.launcher.ui

import androidx.compose.runtime.Immutable
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.apps.AppEntry
import dev.axyl.launcher.apps.AppIndex
import kotlin.math.exp
import kotlin.math.min

/** One item on the right-edge rail, top to bottom: star, present letters, optional #, launcher. */
@Immutable
sealed interface RailEntry {
    @Immutable
    data object Star : RailEntry

    @Immutable
    data class Letter(val letter: String) : RailEntry

    /** Non-letter labels (digits, symbols, non-Latin scripts), labelled "#". */
    @Immutable
    data object Other : RailEntry

    /** The small hollow circle at the bottom: Recently Installed + Home Screen Settings. */
    @Immutable
    data object Launcher : RailEntry

    companion object {
        fun build(index: AppIndex): List<RailEntry> = buildList {
            add(Star)
            index.letters.forEach { add(Letter(it)) }
            if (index.other.isNotEmpty()) add(Other)
            add(Launcher)
        }
    }
}

fun railEntryLabel(entry: RailEntry): String = when (entry) {
    RailEntry.Star -> "Favorites"
    is RailEntry.Letter -> entry.letter
    RailEntry.Other -> "#"
    RailEntry.Launcher -> Tuning.LauncherSectionTitle
}

/** One held section of the rail: one rail entry after the star, always placed at the group top. */
@Immutable
data class RailSection(
    val railIndex: Int,
    val entry: RailEntry,
    val title: String,
    val apps: List<AppEntry>,
    val headerTopDp: Float,
)

object RailSections {
    fun build(
        entries: List<RailEntry>,
        index: AppIndex,
        rowSpacingDp: Float = Tuning.GroupRowPitchDp,
    ): List<RailSection> {
        val sectionEntries = entries.drop(1)
        if (sectionEntries.isEmpty()) return emptyList()
        return sectionEntries.mapIndexed { zeroBased, entry ->
            val apps = when (entry) {
                is RailEntry.Letter -> index.byLetter[entry.letter].orEmpty()
                RailEntry.Other -> index.other
                else -> emptyList()
            }
            val title = when (entry) {
                is RailEntry.Letter -> entry.letter
                RailEntry.Other -> "#"
                RailEntry.Launcher -> Tuning.LauncherSectionTitle
                RailEntry.Star -> ""
            }
            RailSection(
                railIndex = zeroBased + 1,
                entry = entry,
                title = title,
                apps = apps,
                headerTopDp = Tuning.GroupHeaderTopDp,
            )
        }
    }

    fun sectionHeightDp(
        entry: RailEntry,
        index: AppIndex,
        rowSpacingDp: Float = Tuning.GroupRowPitchDp,
    ): Float {
        val rows = when (entry) {
            is RailEntry.Letter -> index.byLetter[entry.letter].orEmpty().size
            RailEntry.Other -> index.other.size
            RailEntry.Launcher -> Tuning.LauncherBaseRowCount
            RailEntry.Star -> 0
        }
        return Tuning.GroupHeaderBlockDp + rows * rowSpacingDp + Tuning.SectionBottomMarginDp
    }
}

/** Pure geometry for the rail and wave scrubber; kept free of Compose so it is unit-testable. */
object RailMath {
    /** Glyph centre Y positions in design dp; the rail spans its band and stays centred. */
    fun railYs(
        count: Int,
        topDp: Float = Tuning.RailTopDp,
        bottomDp: Float = Tuning.RailBottomDp,
        maxPitchDp: Float = Tuning.RailPitchDp,
    ): FloatArray {
        if (count <= 0) return FloatArray(0)
        if (count == 1) return floatArrayOf((topDp + bottomDp) / 2f)
        val pitch = min(maxPitchDp, (bottomDp - topDp) / (count - 1))
        val total = pitch * (count - 1)
        val first = (topDp + bottomDp) / 2f - total / 2f
        return FloatArray(count) { first + it * pitch }
    }

    /** Clamp a scrub Y to the centres of the first and last rail entries. */
    fun clampToRail(y: Float, ys: FloatArray): Float {
        if (ys.isEmpty()) return y
        return y.coerceIn(ys.first(), ys.last())
    }

    /**
     * Vertical touchable range around the rail glyphs: the first-to-last glyph span plus at most
     * half an entry pitch of padding at each end. Derived from the measured layout; a single
     * entry falls back to [fallbackPitch].
     */
    fun touchBounds(
        ys: FloatArray,
        fallbackPitch: Float = Tuning.RailPitchDp,
    ): ClosedFloatingPointRange<Float>? {
        if (ys.isEmpty()) return null
        val pitch = if (ys.size >= 2) (ys.last() - ys.first()) / (ys.size - 1) else fallbackPitch
        val padding = pitch * 0.5f
        return (ys.first() - padding)..(ys.last() + padding)
    }

    /** True when an initial touch-down Y lies within the rail's vertical touch bounds. */
    fun isWithinTouchBounds(
        y: Float,
        ys: FloatArray,
        fallbackPitch: Float = Tuning.RailPitchDp,
    ): Boolean = touchBounds(ys, fallbackPitch)?.contains(y) == true

    fun nearestIndex(ys: FloatArray, y: Float): Int {
        if (ys.isEmpty()) return -1
        var best = 0
        var bestDistance = Float.MAX_VALUE
        for (i in ys.indices) {
            val distance = kotlin.math.abs(ys[i] - y)
            if (distance < bestDistance) {
                bestDistance = distance
                best = i
            }
        }
        return best
    }

    /**
     * Travel direction between two rail positions: +1 moves down toward the Launcher (starts
     * below and rises), -1 moves up toward the Star (starts above and drops), 0 is unchanged.
     * Comparing rail indices keeps skipped letters in the same direction.
     */
    fun settleDirection(fromIndex: Int, toIndex: Int): Int = when {
        toIndex > fromIndex -> 1
        toIndex < fromIndex -> -1
        else -> 0
    }

    /** Positive wave amplitude A in dp from the finger's horizontal offset from the rail centre. */
    fun amplitudeForFinger(
        fingerDxFromRailDp: Float,
        minDp: Float = Tuning.WaveAmplitudeMinDp,
        maxDp: Float = Tuning.WaveAmplitudeMaxDp,
        spanDp: Float = Tuning.WaveAmplitudeFingerSpanDp,
    ): Float {
        if (spanDp <= 0f) return minDp
        val progress = (-fingerDxFromRailDp / spanDp).coerceIn(0f, 1f)
        return minDp + (maxDp - minDp) * progress
    }

    /** Gaussian horizontal displacement in dp (negative = left) at distance from the finger. */
    fun waveOffsetDp(
        distanceFromFingerDp: Float,
        amplitudeDp: Float,
        sigmaDp: Float = Tuning.WaveSigmaDp,
    ): Float {
        if (amplitudeDp == 0f || sigmaDp <= 0f) return 0f
        val exponent = -(distanceFromFingerDp * distanceFromFingerDp) / (2f * sigmaDp * sigmaDp)
        return -amplitudeDp * exp(exponent)
    }
}
