package dev.axyl.launcher.apps

import androidx.compose.runtime.Immutable

/**
 * One launchable activity. Pure immutable data so it is stable for Compose and easy to test.
 * Owner-profile entries keep `package/className` keys; secondary profiles carry a user serial
 * and an optional profile label (for example "Work").
 */
@Immutable
data class AppEntry(
    val packageName: String,
    val className: String,
    val label: String,
    val initial: String,
    val sortKey: String,
    val firstInstallTime: Long,
    val userSerial: Long = 0L,
    val profileLabel: String? = null,
) {
    val key: String = AppKeys.encode(packageName, className, userSerial)
    val isSecondaryProfile: Boolean get() = userSerial != 0L
}

@Immutable
data class AppIndex(
    val all: List<AppEntry>,
    val byKey: Map<String, AppEntry>,
    val byLetter: Map<String, List<AppEntry>>,
    val letters: List<String>,
    val other: List<AppEntry>,
) {
    companion object {
        val Empty = AppIndex(
            all = emptyList(),
            byKey = emptyMap(),
            byLetter = emptyMap(),
            letters = emptyList(),
            other = emptyList(),
        )

        /** Indexes an already alphabetically sorted list in one pass. */
        fun build(sortedEntries: List<AppEntry>): AppIndex {
            val grouped = sortedEntries.groupBy { it.initial }
            val letters = grouped.keys
                .filter { it.length == 1 && it[0] in 'A'..'Z' }
                .sorted()
            val byLetter = LinkedHashMap<String, List<AppEntry>>(letters.size)
            for (letter in letters) {
                byLetter[letter] = grouped.getValue(letter)
            }
            return AppIndex(
                all = sortedEntries,
                byKey = sortedEntries.associateBy { it.key },
                byLetter = byLetter,
                letters = letters,
                other = grouped["#"].orEmpty(),
            )
        }
    }
}
