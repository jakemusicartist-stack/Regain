package com.shivam.focus

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.shivam.focus.data.db.BlockedAppRuleEntity
import com.shivam.focus.data.db.FocusDatabase
import com.shivam.focus.data.db.FocusRoutineEntity
import com.shivam.focus.data.db.FocusSessionEntity
import com.shivam.focus.data.db.RoutineBlockedAppCrossRef
import com.shivam.focus.data.db.WebsiteRuleMode
import com.shivam.focus.data.prefs.FocusPreferences
import com.shivam.focus.data.prefs.FocusSettingsState
import com.shivam.focus.data.repository.FocusRepository
import com.shivam.focus.domain.RoutineScheduleValidator
import com.shivam.focus.engine.ActivePolicyCache
import com.shivam.focus.engine.PolicySnapshot
import com.shivam.focus.engine.UsageStatsHelper
import com.shivam.focus.service.ActiveRoutineHolder
import com.shivam.focus.service.FocusTimerStateHolder
import com.shivam.focus.service.PomodoroPhase
import com.shivam.focus.service.RoutineAlarmScheduler
import com.shivam.focus.service.StudyReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

class AppContainer(application: FocusApplication) {
    val db: FocusDatabase = FocusDatabase.getInstance(application)
    val prefs: FocusPreferences = FocusPreferences(application)
    val repository: FocusRepository = FocusRepository(application, db, prefs)
}

class FocusApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        instance = this
        container = AppContainer(this)
        createNotificationChannels()

        appScope.launch {
            container.repository.ensureSeeded()
            launch { observeAndSyncPolicy() }
            launch {
                container.repository.settings.collectLatest { s ->
                    StudyReminderScheduler.sync(
                        context = this@FocusApplication,
                        enabled = s.studyRemindersEnabled,
                        intervalMinutes = s.studyReminderIntervalMinutes
                    )
                }
            }
            launch {
                combine(
                    container.repository.settings,
                    container.repository.streakSummary
                ) { settings, summary ->
                    com.shivam.focus.engine.LauncherIconManager.resolveDesiredVariant(
                        settings.dynamicLauncherIcon,
                        summary
                    )
                }.collectLatest { variant ->
                    com.shivam.focus.engine.LauncherIconManager.applyVariant(this@FocusApplication, variant)
                }
            }
        }

        // Periodic usage telemetry refresh every 45s (delay initial scan so cold UI starts fast)
        appScope.launch {
            delay(4_000L)
            while (true) {
                refreshDailyUsageLimits()
                delay(45_000L)
            }
        }
    }

    private suspend fun observeAndSyncPolicy() {
        val repo = container.repository
        combine(
            repo.settings,
            repo.blockedApps,
            repo.routines,
            repo.routineAppCrossRefs,
            repo.websites,
            repo.allowedChannels,
            FocusTimerStateHolder.state,
            ActiveRoutineHolder.manualOverrideRoutineId
        ) { arr ->
            @Suppress("UNCHECKED_CAST")
            val settings = arr[0] as FocusSettingsState
            @Suppress("UNCHECKED_CAST")
            val apps = arr[1] as List<BlockedAppRuleEntity>
            @Suppress("UNCHECKED_CAST")
            val routines = arr[2] as List<FocusRoutineEntity>
            @Suppress("UNCHECKED_CAST")
            val crossRefs = arr[3] as List<RoutineBlockedAppCrossRef>
            @Suppress("UNCHECKED_CAST")
            val websites = arr[4] as List<com.shivam.focus.data.db.BlockedWebsiteEntity>
            @Suppress("UNCHECKED_CAST")
            val channels = arr[5] as List<com.shivam.focus.data.db.AllowedYouTubeChannelEntity>
            val timer = arr[6] as com.shivam.focus.service.TimerLiveState
            val manualRoutineId = arr[7] as Long?

            PolicyInputs(
                settings = settings,
                apps = apps,
                routines = routines,
                crossRefs = crossRefs,
                websites = websites,
                channels = channels,
                timer = timer,
                manualRoutineId = manualRoutineId
            )
        }.collectLatest { inputs ->
            val nowDt = LocalDateTime.now()
            val minuteOfDay = nowDt.hour * 60 + nowDt.minute
            val dayBit = RoutineScheduleValidator.dayOfWeekToBit(nowDt.dayOfWeek.value)
            val scheduledRoutine = inputs.routines.firstOrNull { r ->
                RoutineScheduleValidator.isActiveAt(r, dayBit, minuteOfDay)
            }
            val activeRoutine = if (inputs.manualRoutineId != null) {
                inputs.routines.firstOrNull { it.id == inputs.manualRoutineId && it.enabled } ?: scheduledRoutine
            } else {
                scheduledRoutine
            }

            val routineApps = if (activeRoutine != null) {
                inputs.crossRefs.filter { it.routineId == activeRoutine.id }.map { it.packageName }.toSet()
            } else {
                emptySet()
            }

            val todayEpoch = LocalDate.now().toEpochDay()
            com.shivam.focus.engine.FeedbackEngine.syncPrefs(
                soundEffectsEnabled = inputs.settings.soundEffectsEnabled,
                hapticsEnabled = inputs.settings.hapticsEnabled
            )
            val focusBlocked = inputs.apps.filter { it.blockDuringFocus }.map { it.packageName }.toSet()
            val socialBlocked = inputs.apps.filter { it.category.equals("social_media", ignoreCase = true) }.map { it.packageName }.toSet()
            val notifBlocked = inputs.apps.filter { it.blockNotifications }.map { it.packageName }.toSet()
            val limitExceeded = inputs.apps.filter { rule ->
                rule.dailyLimitMinutes > 0 &&
                    rule.lastResetEpochDay == todayEpoch &&
                    rule.usedTodayMinutes >= rule.dailyLimitMinutes
            }.map { it.packageName }.toSet()

            val emergencyMap = inputs.apps
                .filter { it.emergencyUnlockUntilMs > System.currentTimeMillis() }
                .associate { it.packageName to it.emergencyUnlockUntilMs }

            val blockedDomains = inputs.websites
                .filter { it.mode == WebsiteRuleMode.BLOCK.name }
                .map { it.domain.lowercase() }
                .toSet()
            val studyDomains = inputs.websites
                .filter { it.mode == WebsiteRuleMode.ALLOW_STUDY.name }
                .map { it.domain.lowercase() }
                .toSet()

            val isBreak = inputs.timer.isRunning &&
                inputs.timer.mode == com.shivam.focus.data.db.FocusModeType.POMODORO &&
                inputs.timer.phase != PomodoroPhase.WORK
            val isWork = inputs.timer.isRunning && !isBreak

            val snapshot = PolicySnapshot(
                focusBlockedPackages = focusBlocked,
                socialMediaBlockedPackages = socialBlocked,
                routineBlockedPackages = routineApps,
                limitExceededPackages = limitExceeded,
                emergencyUnlockUntilMs = emergencyMap,
                notificationBlockedPackages = notifBlocked,
                blockedDomains = blockedDomains,
                studyAllowDomains = studyDomains,
                allowedYoutubeChannels = inputs.channels.map { it.channelKey.lowercase() }.toSet(),
                isFocusWorkActive = isWork,
                isBreakActive = isBreak,
                activeRoutineId = activeRoutine?.id,
                activeRoutineBlocksApps = activeRoutine != null,
                activeRoutineBlocksShorts = activeRoutine?.blockShorts == true,
                activeRoutineYtStudy = activeRoutine?.youtubeStudyMode == true,
                activeRoutineBlocksWeb = activeRoutine?.blockWebsites == true,
                activeRoutineBlocksNotifs = activeRoutine?.blockNotifications == true,
                activeRoutineStrict = activeRoutine?.strictMode == true,
                activeRoutineZen = activeRoutine?.zenMode == true,
                isStrictModeDefault = inputs.timer.isRunning && inputs.timer.strictMode,
                isManualZenMode = inputs.timer.isRunning && inputs.timer.zenMode,
                blockYoutubeShorts = inputs.settings.blockYoutubeShorts,
                blockInstagramReels = inputs.settings.blockInstagramReels,
                youtubeStudyMode = inputs.settings.youtubeStudyMode,
                blockYoutubeHome = inputs.settings.blockYoutubeHome,
                blockAdultContent = inputs.settings.blockAdultContent,
                browserStudyMode = inputs.settings.browserStudyMode,
                blockUnsupportedBrowsers = inputs.settings.blockUnsupportedBrowsers,
                blockNotificationsGlobal = inputs.settings.blockNotificationsGlobal,
                blockSplitScreenFloating = inputs.settings.blockSplitScreenFloating,
                uninstallProtection = inputs.settings.uninstallProtection
            )
            ActivePolicyCache.update(snapshot)
            RoutineAlarmScheduler.rescheduleAll(this@FocusApplication, inputs.routines)
        }
    }

    suspend fun refreshDailyUsageLimits() {
        runCatching {
            if (!UsageStatsHelper.hasUsageAccess(this)) return
            val telemetry = UsageStatsHelper.queryTodayTelemetry(this)
            val usageByPkg = telemetry.topApps.associateBy { it.packageName }
            val todayEpoch = LocalDate.now().toEpochDay()
            val rules = container.db.blockedAppDao().getAllOnce()
            rules.forEach { rule ->
                val usedMin = usageByPkg[rule.packageName]?.foregroundMinutes ?: 0
                val resetEmergency = if (rule.lastResetEpochDay != todayEpoch) 0 else rule.emergencyUsesToday
                if (rule.usedTodayMinutes != usedMin || rule.lastResetEpochDay != todayEpoch) {
                    container.db.blockedAppDao().upsert(
                        rule.copy(
                            usedTodayMinutes = usedMin,
                            emergencyUsesToday = resetEmergency,
                            lastResetEpochDay = todayEpoch
                        )
                    )
                }
            }
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_TIMER,
                    "Focus Session Timer",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Ongoing deep work timer and ambient audio telemetry"
                    setShowBadge(false)
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ALARMS,
                    "Scheduled Routine Alarms",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Full-screen routine start prompts"
                    enableVibration(true)
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ALERTS,
                    "Focus Guard Alerts",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Daily goal milestones and streak freeze alerts"
                }
            )
        }
    }

    private data class PolicyInputs(
        val settings: FocusSettingsState,
        val apps: List<BlockedAppRuleEntity>,
        val routines: List<FocusRoutineEntity>,
        val crossRefs: List<RoutineBlockedAppCrossRef>,
        val websites: List<com.shivam.focus.data.db.BlockedWebsiteEntity>,
        val channels: List<com.shivam.focus.data.db.AllowedYouTubeChannelEntity>,
        val timer: com.shivam.focus.service.TimerLiveState,
        val manualRoutineId: Long?
    )

    companion object {
        const val CHANNEL_TIMER = "focus_timer_channel"
        const val CHANNEL_ALARMS = "focus_alarm_channel"
        const val CHANNEL_ALERTS = "focus_alerts_channel"

        @Volatile
        lateinit var instance: FocusApplication
            private set
    }
}
