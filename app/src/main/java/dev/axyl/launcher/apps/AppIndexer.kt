package dev.axyl.launcher.apps

import dev.axyl.launcher.Tuning
import java.text.Normalizer
import java.util.Locale

/** Pure helpers used on the background loader thread before anything reaches the UI. */
object AppIndexer {
    private val MARKS = Regex("\\p{M}+")

    /** A-Z bucket, or "#" for digits, symbols and non-Latin scripts. Diacritics fold to base letters. */
    fun initialOf(label: String): String {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return "#"
        val first = Normalizer.normalize(trimmed, Normalizer.Form.NFD).firstOrNull()?.uppercaseChar()
        return if (first != null && first in 'A'..'Z') first.toString() else "#"
    }

    fun sortKey(label: String): String =
        Normalizer.normalize(label.trim(), Normalizer.Form.NFD)
            .replace(MARKS, "")
            .lowercase(Locale.ROOT)
}

/**
 * Chooses the first-run favorites. On the test phone this reproduces the reference column
 * (Camera, Claude, Spotify, JW Library, Maps, Brave, Termux, Settings); elsewhere the missing
 * slots are filled from the remaining apps in alphabetical order.
 */
object DefaultFavorites {
    val PriorityLabels: List<String> = listOf(
        "Camera",
        "Claude",
        "Spotify",
        "JW Library",
        "Maps",
        "Brave",
        "Termux",
        "Settings",
    )

    fun seedIndices(
        labels: List<String>,
        priorityLabels: List<String> = PriorityLabels,
        count: Int = Tuning.DefaultFavoriteCount,
    ): List<Int> {
        if (count <= 0 || labels.isEmpty()) return emptyList()
        val used = BooleanArray(labels.size)
        val chosen = ArrayList<Int>(minOf(count, labels.size))
        for (wanted in priorityLabels) {
            if (chosen.size >= count) break
            val index = labels.indices.firstOrNull { !used[it] && labels[it].trim().equals(wanted, ignoreCase = true) }
                ?: continue
            used[index] = true
            chosen += index
        }
        for (index in labels.indices) {
            if (chosen.size >= count) break
            if (!used[index]) {
                used[index] = true
                chosen += index
            }
        }
        return chosen
    }
}
