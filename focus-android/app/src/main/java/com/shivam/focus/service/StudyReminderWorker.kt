package com.shivam.focus.service

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.shivam.focus.FocusApplication
import com.shivam.focus.domain.StreakCalculator
import com.shivam.focus.engine.UsageStatsHelper
import com.shivam.focus.ui.MainActivity
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object StudyReminderScheduler {
    private const val WORK_NAME = "regain_study_reminder_periodic"
    const val KEY_FORCE_TEST = "force_test"

    fun sync(context: Context, enabled: Boolean, intervalMinutes: Int) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val clampedMin = intervalMinutes.coerceIn(15, 240).toLong()
        val request = PeriodicWorkRequestBuilder<StudyReminderWorker>(clampedMin, TimeUnit.MINUTES)
            .build()
        wm.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun sendTestNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<StudyReminderWorker>()
            .setInputData(workDataOf(KEY_FORCE_TEST to true))
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }
}

class StudyReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val isTest = inputData.getBoolean(StudyReminderScheduler.KEY_FORCE_TEST, false)
        val app = applicationContext as? FocusApplication ?: return Result.success()
        val repo = app.container.repository
        val settings = app.container.prefs.getSnapshot()

        if (!isTest) {
            if (!settings.studyRemindersEnabled) return Result.success()
            // Don't interrupt while the user is actively focusing
            if (FocusTimerStateHolder.state.value.isRunning) return Result.success()
            // Quiet hours: midnight to 06:59
            val hour = LocalTime.now().hour
            if (hour in 0..6) return Result.success()
        }

        val telemetry = UsageStatsHelper.queryTodayTelemetry(applicationContext)
        val sessions = app.container.db.focusSessionDao().getAllOnce()
        val todayEpoch = LocalDate.now().toEpochDay()
        val focusedMin = StreakCalculator.creditedFocusSecondsForDay(sessions, todayEpoch) / 60
        val screenMin = telemetry.totalScreenMinutes
        val topApp = telemetry.topApps.firstOrNull()

        val message = buildReminderMessage(
            screenMin = screenMin,
            focusedMin = focusedMin,
            goalMin = settings.dailyGoalMinutes,
            topAppName = topApp?.appName,
            topAppMin = topApp?.foregroundMinutes ?: 0
        )

        val title = when {
            screenMin >= 180 -> "Time to study • ${formatShort(screenMin)} on screen today"
            screenMin >= 60 -> "Study check-in • ${formatShort(screenMin)} spent on screen"
            else -> "Ready for a focused study block?"
        }

        postNotification(applicationContext, title, message)
        return Result.success()
    }

    private fun buildReminderMessage(
        screenMin: Int,
        focusedMin: Int,
        goalMin: Int,
        topAppName: String?,
        topAppMin: Int
    ): String {
        val remainingGoal = (goalMin - focusedMin).coerceAtLeast(0)
        val topDetail = if (!topAppName.isNullOrBlank() && topAppMin >= 10) {
            " (${formatShort(topAppMin)} on $topAppName)"
        } else {
            ""
        }
        return when {
            screenMin > 0 && remainingGoal > 0 ->
                "You've used ${formatShort(screenMin)}$topDetail today vs ${formatShort(focusedMin)} focused. ${formatShort(remainingGoal)} left to hit your goal — tap to start."
            screenMin > 0 ->
                "You've used ${formatShort(screenMin)}$topDetail today and focused ${formatShort(focusedMin)}. Keep your momentum going with one more block."
            else ->
                "You have focused ${formatShort(focusedMin)} today. Sit down for a quick Pomodoro session and build your streak."
        }
    }

    private fun formatShort(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    private fun postNotification(context: Context, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_TIMER, true)
        }
        val pi = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, FocusApplication.CHANNEL_ALERTS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .addAction(0, "Start Focus", pi)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notif)
        }
    }

    companion object {
        const val NOTIFICATION_ID = 4301
    }
}
