package dev.axyl.launcher.notifications

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory notification counts shared by AxylNotificationListener and the Home badges.
 * Only notification keys, package names and flags are processed; titles, text and other
 * notification content are never stored, persisted or logged.
 */
object NotificationCenter {
    private val counter = NotificationCounter()
    private val _counts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val counts: StateFlow<Map<String, Int>> = _counts.asStateFlow()

    @Synchronized
    fun seed(records: List<NotificationRecord>) {
        counter.replaceAll(records)
        _counts.value = counter.counts()
    }

    @Synchronized
    fun onPosted(record: NotificationRecord) {
        counter.put(record)
        _counts.value = counter.counts()
    }

    @Synchronized
    fun onRemoved(key: String) {
        counter.remove(key)
        _counts.value = counter.counts()
    }

    @Synchronized
    fun clear() {
        counter.clear()
        _counts.value = emptyMap()
    }
}
