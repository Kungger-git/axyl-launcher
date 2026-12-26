package dev.axyl.launcher.apps

/** Pure shortcut label fallback: shortLabel, else longLabel, else a neutral label. */
object ShortcutLabels {
    fun label(shortLabel: String?, longLabel: String?): String {
        val short = shortLabel?.trim().orEmpty()
        if (short.isNotEmpty()) return short
        val long = longLabel?.trim().orEmpty()
        return long.ifEmpty { "Shortcut" }
    }
}
