package com.shivam.focus.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.shivam.focus.FocusApplication
import com.shivam.focus.data.db.BlockedNotificationEntity
import com.shivam.focus.engine.ActivePolicyCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Batches and silences distracting notifications locally when Focus Work, a Routine
 * with notification blocking, Zen Mode, or per-app notification blocking is active.
 */
class FocusNotificationService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        val pkg = posted.packageName ?: return
        if (pkg == packageName) return
        if (posted.isOngoing) return

        val category = posted.notification?.category
        if (category == Notification.CATEGORY_ALARM ||
            category == Notification.CATEGORY_TRANSPORT ||
            isCallNotification(posted)
        ) {
            return
        }

        val snapshot = ActivePolicyCache.snapshot
        val shouldSuppress = snapshot.effectiveZenMode ||
            snapshot.effectiveNotificationsBlocked ||
            snapshot.notificationBlockedPackages.contains(pkg) ||
            (snapshot.effectiveWorkBlockingActive && snapshot.socialMediaBlockedPackages.contains(pkg))

        if (!shouldSuppress) return

        // Suppress only user-visible distraction packages; spare core telecom/system
        if (pkg == "com.android.dialer" ||
            pkg == "com.google.android.dialer" ||
            pkg == "com.android.server.telecom" ||
            pkg == "com.android.systemui"
        ) {
            return
        }

        runCatching { cancelNotification(posted.key) }

        val extras = posted.notification?.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(pkg)

        if (title.isBlank() && text.isBlank()) return

        serviceScope.launch {
            runCatching {
                FocusApplication.instance.container.repository.logBlockedNotification(
                    BlockedNotificationEntity(
                        packageName = pkg,
                        appName = appLabel,
                        title = title.ifBlank { appLabel },
                        content = text,
                        postedAtMs = posted.postTime,
                        isRead = false
                    )
                )
            }
        }
    }

    private fun isCallNotification(sbn: StatusBarNotification): Boolean {
        val notif = sbn.notification ?: return false
        val category = notif.category
        if (category == Notification.CATEGORY_CALL ||
            (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                category == Notification.CATEGORY_MISSED_CALL)
        ) {
            return true
        }
        val extras = notif.extras ?: return false
        val template = extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        if (template.contains("CallStyle", ignoreCase = true)) {
            return true
        }
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val combined = "$title $text".lowercase()
        val isCallSignal = combined.contains("incoming voice call") ||
            combined.contains("incoming video call") ||
            combined.contains("ongoing voice call") ||
            combined.contains("ongoing video call") ||
            combined.contains("missed voice call") ||
            combined.contains("missed video call") ||
            combined.contains("incoming call") ||
            combined.contains("missed call") ||
            combined.contains("voice call") ||
            combined.contains("video call") ||
            combined.contains("calling…") ||
            combined.contains("calling...") ||
            combined.contains("ringing")
        if (isCallSignal) return true
        // Most VoIP apps attach a fullScreenIntent for incoming ring screens.
        if (notif.fullScreenIntent != null && !sbn.packageName.contains("clock", ignoreCase = true)) {
            return true
        }
        return false
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
