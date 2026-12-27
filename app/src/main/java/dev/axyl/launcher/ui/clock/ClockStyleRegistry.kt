package dev.axyl.launcher.ui.clock

import dev.axyl.launcher.data.ClockStyleIds

/**
 * Single registry for the clock system. Adding a style means adding one ClockStyle file and
 * one entry below; persistence, the picker, previews and Home all resolve through this list.
 */
object ClockStyleRegistry {
    val visible: List<ClockStyle> = listOf(
        TerminalClockStyle,
        StackedClockStyle,
        ThinClockStyle,
        EditorialClockStyle,
        WordClockStyle,
        PromptClockStyle,
        AnalogClockStyle,
        KaijuClockStyle,
        OrbitalClockStyle,
        SplitClockStyle,
        ReadoutClockStyle,
    )

    /** Removed presets stay renderable for existing installs but never appear in the picker. */
    val legacy: List<ClockStyle> = listOf(
        LegacyClockStyle.Bold,
        LegacyClockStyle.Light,
        LegacyClockStyle.Wide,
    )

    private val byId: Map<String, ClockStyle> =
        (visible + legacy).associateBy { it.id } + mapOf(ClockStyleIds.CLASSIC to TerminalClockStyle)

    fun resolve(id: String): ClockStyle = byId[id] ?: TerminalClockStyle

    fun indexOfVisible(id: String): Int =
        visible.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: 0
}
