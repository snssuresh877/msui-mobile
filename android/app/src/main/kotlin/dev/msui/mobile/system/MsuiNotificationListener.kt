package dev.msui.mobile.system

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PackageNotificationSummary(
    val packageName: String,
    val count: Int,
    val latestTitle: String = "",
    val latestText: String = "",
)

/**
 * Strictly local, in-memory notification listener for inline dots & 1-line previews.
 *
 * Privacy guarantees:
 * - Zero disk persistence (held only in RAM while process runs).
 * - MSUI declares NO `INTERNET` permission, so data cannot leave the device.
 * - Inactive until the user explicitly enables Notification Access in Android Settings.
 */
class MsuiNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        MediaSessionTracker.start(this, ComponentName(this, MsuiNotificationListener::class.java))
        rebuild()
    }

    override fun onListenerDisconnected() {
        MediaSessionTracker.stop()
        _notifications.value = emptyMap()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        rebuild()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        rebuild()
    }

    private fun rebuild() {
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        val selfPkg = packageName
        val grouped = LinkedHashMap<String, MutableList<StatusBarNotification>>()

        for (sbn in active) {
            if (sbn.packageName == selfPkg) continue
            if (sbn.isOngoing) continue
            val flags = sbn.notification.flags
            if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) continue
            grouped.getOrPut(sbn.packageName) { ArrayList() }.add(sbn)
        }

        val summaries = LinkedHashMap<String, PackageNotificationSummary>(grouped.size)
        for ((pkg, list) in grouped) {
            val latest = list.maxByOrNull { it.postTime } ?: continue
            val extras = latest.notification.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            summaries[pkg] = PackageNotificationSummary(
                packageName = pkg,
                count = list.size,
                latestTitle = title.take(60),
                latestText = text.take(80),
            )
        }
        _notifications.value = summaries
    }

    companion object {
        private val _notifications = MutableStateFlow<Map<String, PackageNotificationSummary>>(emptyMap())
        val notifications: StateFlow<Map<String, PackageNotificationSummary>> = _notifications.asStateFlow()
    }
}
