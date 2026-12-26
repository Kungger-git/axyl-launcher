package dev.axyl.launcher.media

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dev.axyl.launcher.notifications.NotificationCenter
import dev.axyl.launcher.notifications.NotificationRecord

/**
 * Notification-listener bridge shared by the media card and notification dots. Once the user
 * enables access, the service keeps MediaHub's session listener attached and mirrors active
 * notification counts (in memory only) per package.
 */
class AxylNotificationListener : NotificationListenerService() {
    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        seedFromActive()
        MediaHub.onListenerConnected(applicationContext)
    }

    private fun seedFromActive() {
        val records = try {
            activeNotifications.orEmpty().mapNotNull { it.toRecord() }
        } catch (_: Exception) {
            emptyList()
        }
        NotificationCenter.seed(records)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn?.toRecord()?.let { NotificationCenter.onPosted(it) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.let { NotificationCenter.onRemoved(it.key) }
    }

    override fun onListenerDisconnected() {
        NotificationCenter.clear()
        MediaHub.onListenerDisconnected()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        NotificationCenter.clear()
        MediaHub.onListenerDisconnected()
        super.onDestroy()
    }

    private fun StatusBarNotification.toRecord(): NotificationRecord? {
        val flags = notification?.flags ?: return null
        if (key.isNullOrBlank() || packageName.isNullOrBlank()) return null
        return NotificationRecord(key = key, packageName = packageName, flags = flags)
    }

    companion object {
        @Volatile
        private var instance: AxylNotificationListener? = null

        /** Re-reads active notifications when the Activity re-attaches after dots were off/recreated. */
        fun reseedActive() {
            instance?.seedFromActive()
        }
    }
}
