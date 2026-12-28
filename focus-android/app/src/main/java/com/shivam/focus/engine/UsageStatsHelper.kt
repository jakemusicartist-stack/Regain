package com.shivam.focus.engine

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Process
import java.util.Calendar

data class AppUsageEntry(
    val packageName: String,
    val appName: String,
    val foregroundMinutes: Int,
    val category: String
)

data class InstalledAppItem(
    val packageName: String,
    val appName: String,
    val category: String
)

data class DailyTelemetry(
    val totalScreenMinutes: Int,
    val unlockCount: Int,
    val topApps: List<AppUsageEntry>
)

object UsageStatsHelper {
    private val KNOWN_DISTRACTING = setOf(
        "com.instagram.android",
        "com.google.android.youtube",
        "com.zhiliaoapp.musically",
        "com.snapchat.android",
        "com.facebook.katana",
        "com.twitter.android",
        "com.reddit.frontpage",
        "com.netflix.mediaclient",
        "com.discord",
        "com.whatsapp"
    )

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getLaunchableApps(context: Context): List<InstalledAppItem> {
        val pm = context.packageManager
        val packages = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        return packages.asSequence()
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .filter { it.packageName != context.packageName }
            .map { info ->
                val label = pm.getApplicationLabel(info).toString()
                val cat = classifyApp(info)
                InstalledAppItem(info.packageName, label, cat)
            }
            .sortedBy { it.appName.lowercase() }
            .toList()
    }

    private fun classifyApp(info: ApplicationInfo): String {
        if (KNOWN_DISTRACTING.contains(info.packageName)) return "distracting"
        return when (info.category) {
            ApplicationInfo.CATEGORY_GAME -> "games"
            ApplicationInfo.CATEGORY_SOCIAL -> "social_media"
            ApplicationInfo.CATEGORY_VIDEO -> "video"
            else -> "other"
        }
    }

    fun queryTodayTelemetry(context: Context): DailyTelemetry {
        if (!hasUsageAccess(context)) return DailyTelemetry(0, 0, emptyList())
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMs = cal.timeInMillis
        val endMs = System.currentTimeMillis()
        return queryTelemetryBetween(context, usm, startMs, endMs)
    }

    fun queryDayTotalMinutes(context: Context, dayStartMs: Long, dayEndMs: Long): Int {
        if (!hasUsageAccess(context)) return 0
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        return queryTelemetryBetween(context, usm, dayStartMs, dayEndMs).totalScreenMinutes
    }

    private fun queryTelemetryBetween(
        context: Context,
        usm: UsageStatsManager,
        startMs: Long,
        endMs: Long
    ): DailyTelemetry {
        val pm = context.packageManager
        val perPkgMs = HashMap<String, Long>()
        val openSince = HashMap<String, Long>()
        val activeActivities = HashMap<String, MutableSet<String>>()
        var unlocks = 0

        fun closePackage(pkg: String, ts: Long) {
            val startedAt = openSince.remove(pkg)
            activeActivities.remove(pkg)
            if (startedAt != null) {
                val delta = (ts - startedAt).coerceAtLeast(0L)
                if (delta > 0L) {
                    perPkgMs[pkg] = (perPkgMs[pkg] ?: 0L) + delta
                }
            }
        }

        val events = usm.queryEvents(startMs, endMs)
        val ev = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(ev)
            val pkg = ev.packageName ?: continue
            val cls = ev.className ?: ""
            val ts = ev.timeStamp.coerceIn(startMs, endMs)

            when (ev.eventType) {
                UsageEvents.Event.KEYGUARD_HIDDEN -> {
                    unlocks++
                }
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    // Switching to a different app closes the previous app's active session.
                    if (openSince.isNotEmpty() && !openSince.containsKey(pkg)) {
                        for (prevPkg in openSince.keys.toList()) {
                            closePackage(prevPkg, ts)
                        }
                    }
                    activeActivities.getOrPut(pkg) { mutableSetOf() }.add(cls)
                    if (!openSince.containsKey(pkg)) {
                        openSince[pkg] = ts
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val acts = activeActivities[pkg]
                    if (acts != null) {
                        acts.remove(cls)
                        // Only close the app's session when ALL of its activities have stopped/paused.
                        if (acts.isEmpty()) {
                            closePackage(pkg, ts)
                        }
                    }
                }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                UsageEvents.Event.KEYGUARD_SHOWN,
                UsageEvents.Event.DEVICE_SHUTDOWN -> {
                    for (prevPkg in openSince.keys.toList()) {
                        closePackage(prevPkg, ts)
                    }
                }
            }
        }

        // Credit any app still actively open right now (only up to current wall time)
        val nowMs = System.currentTimeMillis().coerceAtMost(endMs)
        for (pkg in openSince.keys.toList()) {
            closePackage(pkg, nowMs)
        }

        val entries = perPkgMs.entries
            .mapNotNull { (pkg, ms) ->
                if (pkg == context.packageName) return@mapNotNull null
                val mins = (ms / 60_000L).toInt()
                if (mins <= 0) return@mapNotNull null
                val info = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
                if (info != null && pm.getLaunchIntentForPackage(pkg) == null) return@mapNotNull null
                val label = info?.let { pm.getApplicationLabel(it).toString() } ?: pkg.substringAfterLast(".")
                val cat = info?.let { classifyApp(it) } ?: "other"
                AppUsageEntry(pkg, label, mins, cat)
            }
            .sortedByDescending { it.foregroundMinutes }

        val totalMin = entries.sumOf { it.foregroundMinutes }
        return DailyTelemetry(totalMin, unlocks, entries)
    }
}
