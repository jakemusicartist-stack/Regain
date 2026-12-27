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
        if (category == Notification.CATEGORY_CALL ||
            category == Notification.CATEGORY_ALARM ||
            category == Notification.CATEGORY_TRANSPORT
        ) {
            return
        }

        val snapshot = ActivePolicyCache.snapshot
        val shouldSuppress = snapshot.effectiveZenMode ||
            snapshot.effectiveNotificationsBlocked ||
            snapshot.notificationBlockedPackages.contains(pkg)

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

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
