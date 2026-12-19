package com.example.service

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.example.model.CapturedNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.lang.ref.WeakReference

object NotificationInboxStore {
    private val _notifications = MutableStateFlow<List<CapturedNotification>>(emptyList())
    val notifications: StateFlow<List<CapturedNotification>> = _notifications.asStateFlow()

    @Volatile
    private var serviceRef: WeakReference<ShanviNotificationListenerService>? = null

    fun attachService(service: ShanviNotificationListenerService) {
        serviceRef = WeakReference(service)
        service.refreshFromSystem()
    }

    fun detachService() {
        serviceRef = null
    }

    fun isAccessGranted(context: Context): Boolean {
        return NotificationManagerCompat
            .getEnabledListenerPackages(context.applicationContext)
            .contains(context.packageName)
    }

    fun refreshIfConnected() {
        serviceRef?.get()?.refreshFromSystem()
    }

    fun replaceAll(items: List<CapturedNotification>) {
        _notifications.value = items.sortedByDescending { it.postTimeMillis }.take(30)
    }

    fun upsert(item: CapturedNotification) {
        _notifications.update { current ->
            (current.filterNot { it.key == item.key } + item)
                .sortedByDescending { it.postTimeMillis }
                .take(30)
        }
    }

    fun removeByKey(key: String) {
        _notifications.update { current -> current.filterNot { it.key == key } }
    }

    fun clearAll() {
        _notifications.value = emptyList()
    }
}

class ShanviNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationInboxStore.attachService(this)
    }

    override fun onListenerDisconnected() {
        NotificationInboxStore.detachService()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBarNotification = sbn ?: return
        val mapped = mapNotification(statusBarNotification) ?: return
        NotificationInboxStore.upsert(mapped)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val key = sbn?.key ?: return
        NotificationInboxStore.removeByKey(key)
    }

    fun refreshFromSystem() {
        val active = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        val mapped = active.mapNotNull { mapNotification(it) }
        NotificationInboxStore.replaceAll(mapped)
    }

    private fun mapNotification(sbn: StatusBarNotification): CapturedNotification? {
        if (sbn.packageName == packageName) return null
        val notification = sbn.notification ?: return null
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return null
        if (sbn.isOngoing) return null

        val extras = notification.extras ?: return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val body = bigText.ifBlank {
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        }
        if (title.isBlank() && body.isBlank()) return null

        val appLabel = resolveAppLabel(sbn.packageName)
        return CapturedNotification(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = appLabel,
            title = title.ifBlank { appLabel },
            text = body.ifBlank { title },
            postTimeMillis = sbn.postTime
        )
    }

    private fun resolveAppLabel(pkg: String): String {
        return runCatching {
            val info = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(pkg, 0)
            }
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg.substringAfterLast('.'))
    }
}
