package com.shivam.focus.service

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.shivam.focus.FocusApplication
import com.shivam.focus.data.db.FocusModeType
import com.shivam.focus.data.db.FocusRoutineEntity
import com.shivam.focus.domain.RoutineScheduleValidator
import com.shivam.focus.ui.overlay.FocusAlarmActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object ActiveRoutineHolder {
    private val _manualOverrideRoutineId = MutableStateFlow<Long?>(null)
    val manualOverrideRoutineId: StateFlow<Long?> = _manualOverrideRoutineId.asStateFlow()

    fun setActive(id: Long?) {
        _manualOverrideRoutineId.value = id
    }
}

object RoutineAlarmScheduler {
    private const val ACTION_ROUTINE_START = "com.shivam.focus.action.ROUTINE_START"
    private const val ACTION_ROUTINE_END = "com.shivam.focus.action.ROUTINE_END"
    const val ACTION_ROUTINE_SNOOZE = "com.shivam.focus.action.ROUTINE_SNOOZE"
    const val EXTRA_ROUTINE_ID = "extra_routine_id"

    fun rescheduleAll(context: Context, routines: List<FocusRoutineEntity>) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val now = LocalDateTime.now()
        routines.forEach { r ->
            val startPi = buildPendingIntent(context, r.id, ACTION_ROUTINE_START, (r.id * 10 + 1).toInt())
            val endPi = buildPendingIntent(context, r.id, ACTION_ROUTINE_END, (r.id * 10 + 2).toInt())
            am.cancel(startPi)
            am.cancel(endPi)

            if (!r.enabled || r.daysOfWeekMask == 0) return@forEach

            val nextStartMs = computeNextTriggerMs(now, r.startMinuteOfDay, r.daysOfWeekMask)
            if (nextStartMs != null) {
                scheduleExactOrFallback(am, nextStartMs, startPi)
            }
            val nextEndMs = computeNextTriggerMs(now, r.endMinuteOfDay, r.daysOfWeekMask)
            if (nextEndMs != null) {
                scheduleExactOrFallback(am, nextEndMs, endPi)
            }
        }
    }

    fun scheduleSnooze(context: Context, routineId: Long, minutes: Int = 5) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context, routineId, ACTION_ROUTINE_SNOOZE, (routineId * 10 + 3).toInt())
        scheduleExactOrFallback(am, System.currentTimeMillis() + minutes * 60_000L, pi)
    }

    private fun scheduleExactOrFallback(am: AlarmManager, triggerMs: Long, pi: PendingIntent) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
        if (canExact) {
            runCatching { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi) }
                .onFailure { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi) }
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
        }
    }

    private fun computeNextTriggerMs(now: LocalDateTime, minuteOfDay: Int, mask: Int): Long? {
        val targetHour = (minuteOfDay / 60).coerceIn(0, 23)
        val targetMin = (minuteOfDay % 60).coerceIn(0, 59)
        for (offset in 0..7) {
            val candidateDate: LocalDate = now.toLocalDate().plusDays(offset.toLong())
            val bit = RoutineScheduleValidator.dayOfWeekToBit(candidateDate.dayOfWeek.value)
            if ((mask and (1 shl bit)) != 0) {
                val candidateDt = candidateDate.atTime(targetHour, targetMin)
                if (candidateDt.isAfter(now)) {
                    return candidateDt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                }
            }
        }
        return null
    }

    private fun buildPendingIntent(context: Context, routineId: Long, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, FocusAlarmReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_ROUTINE_ID, routineId)
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class FocusAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val routineId = intent.getLongExtra(RoutineAlarmScheduler.EXTRA_ROUTINE_ID, -1L)
        if (routineId <= 0L) return
        val action = intent.action ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = FocusApplication.instance.container.repository
                val routines = FocusApplication.instance.container.db.routineDao().getAllOnce()
                val routine = routines.firstOrNull { it.id == routineId }

                when (action) {
                    "com.shivam.focus.action.ROUTINE_END" -> {
                        if (ActiveRoutineHolder.manualOverrideRoutineId.value == routineId) {
                            ActiveRoutineHolder.setActive(null)
                        }
                    }
                    "com.shivam.focus.action.ROUTINE_START", RoutineAlarmScheduler.ACTION_ROUTINE_SNOOZE -> {
                        if (routine != null && routine.enabled) {
                            // Activate blocks immediately on start!
                            ActiveRoutineHolder.setActive(routine.id)
                            val durationMin = if (routine.endMinuteOfDay > routine.startMinuteOfDay) {
                                routine.endMinuteOfDay - routine.startMinuteOfDay
                            } else {
                                (24 * 60 - routine.startMinuteOfDay) + routine.endMinuteOfDay
                            }.coerceIn(5, 360)

                            if (routine.alarmEnabled) {
                                val alarmIntent = Intent(context, FocusAlarmActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    putExtra(RoutineAlarmScheduler.EXTRA_ROUTINE_ID, routine.id)
                                    putExtra("extra_routine_name", routine.name)
                                    putExtra("extra_duration_min", durationMin)
                                    putExtra("extra_strict", routine.strictMode)
                                    putExtra("extra_zen", routine.zenMode)
                                }
                                val fullScreenPi = PendingIntent.getActivity(
                                    context,
                                    (routine.id * 100 + 7).toInt(),
                                    alarmIntent,
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                )
                                val notif = NotificationCompat.Builder(context, FocusApplication.CHANNEL_ALARMS)
                                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                                    .setContentTitle("${routine.name} • Focus Routine")
                                    .setContentText("Tap to start your $durationMin-minute scheduled session.")
                                    .setPriority(NotificationCompat.PRIORITY_MAX)
                                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                                    .setAutoCancel(true)
                                    .setFullScreenIntent(fullScreenPi, true)
                                    .setContentIntent(fullScreenPi)
                                    .build()
                                runCatching {
                                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                                    nm.notify((4200 + routine.id).toInt(), notif)
                                }
                                runCatching { context.startActivity(alarmIntent) }
                            } else if (!FocusTimerStateHolder.state.value.isRunning) {
                                // Auto-start timer quietly alongside blocks when alarmEnabled == false
                                val sound = runCatching { repo.settings }.let { "none" }
                                val timerIntent = Intent(context, FocusTimerService::class.java).apply {
                                    this.action = FocusTimerService.ACTION_START
                                    putExtra(FocusTimerService.EXTRA_MODE, FocusModeType.COUNTDOWN.name)
                                    putExtra(FocusTimerService.EXTRA_PLANNED_SEC, durationMin * 60)
                                    putExtra(FocusTimerService.EXTRA_STRICT_MODE, routine.strictMode)
                                    putExtra(FocusTimerService.EXTRA_ZEN_MODE, routine.zenMode)
                                    putExtra(FocusTimerService.EXTRA_ROUTINE_ID, routine.id)
                                    putExtra(FocusTimerService.EXTRA_SOUND_KEY, sound)
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    context.startForegroundService(timerIntent)
                                } else {
                                    context.startService(timerIntent)
                                }
                            }
                        }
                    }
                }
                RoutineAlarmScheduler.rescheduleAll(context, routines)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val routines = FocusApplication.instance.container.db.routineDao().getAllOnce()
                RoutineAlarmScheduler.rescheduleAll(context, routines)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
