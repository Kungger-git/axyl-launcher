package dev.axyl.launcher.notifications

/** One active notification, reduced to the metadata Axyl is allowed to keep in memory. */
data class NotificationRecord(
    val key: String,
    val packageName: String,
    val flags: Int,
)

object NotificationRules {
    const val FLAG_ONGOING_EVENT = 0x00000002
    const val FLAG_GROUP_SUMMARY = 0x00000200

    fun isCounted(record: NotificationRecord): Boolean =
        record.key.isNotBlank() &&
            record.packageName.isNotBlank() &&
            (record.flags and FLAG_GROUP_SUMMARY) == 0 &&
            (record.flags and FLAG_ONGOING_EVENT) == 0

    /** Dedupes by notification key, filters group summaries/ongoing events and counts per package. */
    fun counts(records: Iterable<NotificationRecord>): Map<String, Int> {
        val unique = LinkedHashMap<String, NotificationRecord>()
        for (record in records) {
            if (record.key.isNotBlank()) unique[record.key] = record
        }
        val counts = LinkedHashMap<String, Int>()
        for (record in unique.values) {
            if (!isCounted(record)) continue
            counts[record.packageName] = (counts[record.packageName] ?: 0) + 1
        }
        return counts
    }

    fun formatCount(count: Int, maxDisplay: Int = 99): String? = when {
        count <= 0 -> null
        count > maxDisplay -> "$maxDisplay+"
        else -> count.toString()
    }
}

/** In-memory notification record holder (plain data, unit-testable on the JVM). */
class NotificationCounter {
    private val records = LinkedHashMap<String, NotificationRecord>()

    fun replaceAll(records: Iterable<NotificationRecord>) {
        this.records.clear()
        for (record in records) put(record)
    }

    fun put(record: NotificationRecord) {
        if (record.key.isBlank()) return
        records[record.key] = record
    }

    fun remove(key: String) {
        records.remove(key)
    }

    fun clear() {
        records.clear()
    }

    fun counts(): Map<String, Int> = NotificationRules.counts(records.values)
}
