package dev.omega24.scree

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.UserHandle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Counts notifications for each app. It keeps the numbers only, never the text. */
class Notifications : NotificationListenerService() {
    override fun onListenerConnected() = count()
    override fun onNotificationPosted(sbn: StatusBarNotification) = count()
    override fun onNotificationRemoved(sbn: StatusBarNotification) = count()
    override fun onListenerDisconnected() {
        counts = emptyMap()
    }

    private fun count() {
        counts = activeNotifications.orEmpty()
            .filter { !it.isOngoing && it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
            .groupingBy { it.packageName to it.user }.eachCount()
    }

    companion object {
        var counts by mutableStateOf<Map<Pair<String, UserHandle>, Int>>(emptyMap())
            private set

        fun allowed(context: Context) =
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
                .split(':').any { ComponentName.unflattenFromString(it)?.packageName == context.packageName }

        val settings get() = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    }
}

/** Android lets an ordinary app lock the screen only through an accessibility service. It listens to no events. */
class LockService : AccessibilityService() {
    override fun onServiceConnected() {
        running = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        running = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    companion object {
        var running by mutableStateOf<LockService?>(null)
            private set

        fun lock() {
            running?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        }

        val settings get() = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }
}

/** Opens the notification shade. Android has no public call for it, but keeps this one open for home apps. */
@SuppressLint("WrongConstant", "PrivateApi")
fun openShade(context: Context) {
    runCatching {
        Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel")
            .invoke(context.getSystemService("statusbar"))
    }.onFailure { Log.w(TAG, "cannot open the shade", it) }
}
