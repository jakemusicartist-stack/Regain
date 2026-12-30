package com.shivam.focus.service

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import com.shivam.focus.FocusApplication
import com.shivam.focus.R
import com.shivam.focus.data.db.FocusModeType
import com.shivam.focus.data.db.FocusSessionEntity
import com.shivam.focus.domain.StreakCalculator
import com.shivam.focus.engine.FeedbackEngine
import com.shivam.focus.ui.MainActivity
import com.shivam.focus.widget.FocusGoalWidget
import com.shivam.focus.widget.StreakRibbonWidget
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class PomodoroPhase { WORK, SHORT_BREAK, LONG_BREAK }

data class TimerLiveState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val mode: FocusModeType = FocusModeType.POMODORO,
    val phase: PomodoroPhase = PomodoroPhase.WORK,
    val remainingSec: Int = 25 * 60,
    val elapsedSec: Int = 0,
    val plannedSec: Int = 25 * 60,
    val workMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val cyclesBeforeLong: Int = 4,
    val completedCycles: Int = 0,
    val totalWorkElapsedSec: Int = 0,
    val startTimeMs: Long = 0L,
    val strictMode: Boolean = false,
    val zenMode: Boolean = false,
    val routineId: Long? = null,
    val ambientSoundKey: String = "none",
    val lastCompletedEventId: Long = 0L,
    val lastSessionId: Long? = null,
    val lastSessionStartMs: Long = 0L,
    val lastSessionAborted: Boolean = false,
    val lastSessionDurationSec: Int = 0
)

object FocusTimerStateHolder {
    private val _state = MutableStateFlow(TimerLiveState())
    val state: StateFlow<TimerLiveState> = _state.asStateFlow()

    fun update(transform: (TimerLiveState) -> TimerLiveState) {
        _state.value = transform(_state.value)
    }
}

class FocusTimerService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioEngine = AmbientAudioEngine()
    private var tickJob: Job? = null
    private var accumulatedWorkMs: Long = 0L
    private var segmentStartRealtimeMs: Long = 0L
    private var phaseStartRealtimeMs: Long = 0L
    private var phaseAccumulatedMs: Long = 0L
    private var sessionSaved: Boolean = false

    private fun currentWorkElapsedSec(state: TimerLiveState): Int {
        val activeMs = if (state.isRunning && !state.isPaused && state.phase == PomodoroPhase.WORK && segmentStartRealtimeMs > 0L) {
            (SystemClock.elapsedRealtime() - segmentStartRealtimeMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return ((accumulatedWorkMs + activeMs) / 1000L).toInt().coerceAtLeast(state.totalWorkElapsedSec)
    }

    private fun currentPhaseElapsedSec(state: TimerLiveState): Int {
        val activeMs = if (state.isRunning && !state.isPaused && phaseStartRealtimeMs > 0L) {
            (SystemClock.elapsedRealtime() - phaseStartRealtimeMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return ((phaseAccumulatedMs + activeMs) / 1000L).toInt()
    }

    private fun commitActiveTimers(state: TimerLiveState, nowRealtime: Long = SystemClock.elapsedRealtime()) {
        if (!state.isPaused) {
            if (phaseStartRealtimeMs > 0L) {
                phaseAccumulatedMs += (nowRealtime - phaseStartRealtimeMs).coerceAtLeast(0L)
            }
            if (state.phase == PomodoroPhase.WORK && segmentStartRealtimeMs > 0L) {
                accumulatedWorkMs += (nowRealtime - segmentStartRealtimeMs).coerceAtLeast(0L)
            }
        }
        phaseStartRealtimeMs = 0L
        segmentStartRealtimeMs = 0L
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val modeName = intent.getStringExtra(EXTRA_MODE) ?: FocusModeType.POMODORO.name
                val mode = runCatching { FocusModeType.valueOf(modeName) }.getOrDefault(FocusModeType.POMODORO)
                val workMin = intent.getIntExtra(EXTRA_WORK_MIN, 25).coerceIn(5, 180)
                val shortMin = intent.getIntExtra(EXTRA_SHORT_MIN, 5).coerceIn(1, 45)
                val longMin = intent.getIntExtra(EXTRA_LONG_MIN, 15).coerceIn(5, 60)
                val cycles = intent.getIntExtra(EXTRA_CYCLES, 4).coerceIn(2, 8)
                val plannedSec = when (mode) {
                    FocusModeType.POMODORO -> workMin * 60
                    FocusModeType.COUNTDOWN -> intent.getIntExtra(EXTRA_PLANNED_SEC, 45 * 60).coerceAtLeast(60)
                    FocusModeType.STOPWATCH -> 0
                }
                val strict = intent.getBooleanExtra(EXTRA_STRICT_MODE, false)
                val zen = intent.getBooleanExtra(EXTRA_ZEN_MODE, false)
                val routineId = intent.getLongExtra(EXTRA_ROUTINE_ID, -1L).takeIf { it > 0L }
                val soundKey = intent.getStringExtra(EXTRA_SOUND_KEY) ?: "none"

                startSession(
                    mode = mode,
                    plannedSec = plannedSec,
                    workMin = workMin,
                    shortMin = shortMin,
                    longMin = longMin,
                    cycles = cycles,
                    strict = strict,
                    zen = zen,
                    routineId = routineId,
                    soundKey = soundKey
                )
            }
            ACTION_PAUSE_RESUME -> togglePause()
            ACTION_SKIP_PHASE -> skipCurrentPhase()
            ACTION_STOP_NORMAL -> finishSession(aborted = false)
            ACTION_EMERGENCY_ABORT -> finishSession(aborted = true)
            ACTION_SET_SOUND -> {
                val key = intent.getStringExtra(EXTRA_SOUND_KEY) ?: "none"
                FocusTimerStateHolder.update { it.copy(ambientSoundKey = key) }
                val st = FocusTimerStateHolder.state.value
                if (st.isRunning && !st.isPaused && st.phase == PomodoroPhase.WORK) {
                    audioEngine.start(key)
                } else {
                    audioEngine.stop()
                }
            }
            ACTION_TOGGLE_ZEN -> {
                FocusTimerStateHolder.update { it.copy(zenMode = !it.zenMode) }
            }
        }
        return START_STICKY
    }

    private fun startSession(
        mode: FocusModeType,
        plannedSec: Int,
        workMin: Int,
        shortMin: Int,
        longMin: Int,
        cycles: Int,
        strict: Boolean,
        zen: Boolean,
        routineId: Long?,
        soundKey: String
    ) {
        val now = System.currentTimeMillis()
        val nowRealtime = SystemClock.elapsedRealtime()
        accumulatedWorkMs = 0L
        phaseAccumulatedMs = 0L
        segmentStartRealtimeMs = nowRealtime
        phaseStartRealtimeMs = nowRealtime
        sessionSaved = false
        FocusTimerStateHolder.update {
            TimerLiveState(
                isRunning = true,
                isPaused = false,
                mode = mode,
                phase = PomodoroPhase.WORK,
                remainingSec = plannedSec,
                elapsedSec = 0,
                plannedSec = plannedSec,
                workMinutes = workMin,
                shortBreakMinutes = shortMin,
                longBreakMinutes = longMin,
                cyclesBeforeLong = cycles,
                completedCycles = 0,
                totalWorkElapsedSec = 0,
                startTimeMs = now,
                strictMode = strict,
                zenMode = zen,
                routineId = routineId,
                ambientSoundKey = soundKey
            )
        }
        startForeground(NOTIFICATION_ID, buildNotification(FocusTimerStateHolder.state.value))
        FeedbackEngine.playSessionStart(this)
        audioEngine.start(soundKey)
        syncFloatingBubble(active = true)
        startTicker()
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            while (true) {
                delay(1000L)
                val cur = FocusTimerStateHolder.state.value
                if (!cur.isRunning) break
                if (cur.isPaused) continue

                when (cur.mode) {
                    FocusModeType.STOPWATCH -> {
                        val realElapsed = currentPhaseElapsedSec(cur)
                        val realWork = currentWorkElapsedSec(cur)
                        val next = cur.copy(
                            elapsedSec = realElapsed,
                            totalWorkElapsedSec = realWork
                        )
                        FocusTimerStateHolder.update { next }
                        updateForegroundNotification(next)
                    }
                    FocusModeType.COUNTDOWN -> {
                        val realElapsed = currentPhaseElapsedSec(cur)
                        val nextRem = (cur.plannedSec - realElapsed).coerceAtLeast(0)
                        val realWork = currentWorkElapsedSec(cur)
                        val next = cur.copy(
                            remainingSec = nextRem,
                            elapsedSec = realElapsed,
                            totalWorkElapsedSec = realWork
                        )
                        FocusTimerStateHolder.update { next }
                        updateForegroundNotification(next)
                        if (nextRem == 0) {
                            finishSession(aborted = false)
                            break
                        }
                    }
                    FocusModeType.POMODORO -> {
                        val realPhaseElapsed = currentPhaseElapsedSec(cur)
                        val nextRem = (cur.plannedSec - realPhaseElapsed).coerceAtLeast(0)
                        val realWork = currentWorkElapsedSec(cur)
                        val next = cur.copy(
                            remainingSec = nextRem,
                            elapsedSec = realPhaseElapsed,
                            totalWorkElapsedSec = realWork
                        )
                        FocusTimerStateHolder.update { next }
                        updateForegroundNotification(next)
                        if (nextRem == 0) {
                            advancePomodoroPhase(next)
                        }
                    }
                }
            }
        }
    }

    private fun advancePomodoroPhase(cur: TimerLiveState) {
        val nowRealtime = SystemClock.elapsedRealtime()
        commitActiveTimers(cur, nowRealtime)
        val totalWorkSec = (accumulatedWorkMs / 1000L).toInt().coerceAtLeast(cur.totalWorkElapsedSec)
        phaseAccumulatedMs = 0L
        phaseStartRealtimeMs = if (cur.isPaused) 0L else nowRealtime

        if (cur.phase == PomodoroPhase.WORK) {
            val doneCycles = cur.completedCycles + 1
            val isLong = doneCycles % cur.cyclesBeforeLong == 0
            val nextPhase = if (isLong) PomodoroPhase.LONG_BREAK else PomodoroPhase.SHORT_BREAK
            val breakSec = (if (isLong) cur.longBreakMinutes else cur.shortBreakMinutes) * 60
            // Breaks lift app/notification blocks and pause ambient audio cleanly
            audioEngine.stop()
            val updated = cur.copy(
                phase = nextPhase,
                completedCycles = doneCycles,
                remainingSec = breakSec,
                plannedSec = breakSec,
                elapsedSec = 0,
                totalWorkElapsedSec = totalWorkSec
            )
            FocusTimerStateHolder.update { updated }
            updateForegroundNotification(updated)
        } else {
            val workSec = cur.workMinutes * 60
            segmentStartRealtimeMs = if (cur.isPaused) 0L else nowRealtime
            val updated = cur.copy(
                phase = PomodoroPhase.WORK,
                remainingSec = workSec,
                plannedSec = workSec,
                elapsedSec = 0,
                totalWorkElapsedSec = totalWorkSec
            )
            FocusTimerStateHolder.update { updated }
            if (!cur.isPaused) audioEngine.start(updated.ambientSoundKey)
            updateForegroundNotification(updated)
        }
    }

    private fun skipCurrentPhase() {
        val cur = FocusTimerStateHolder.state.value
        if (!cur.isRunning || cur.mode != FocusModeType.POMODORO) return
        advancePomodoroPhase(cur)
    }

    private fun togglePause() {
        val cur = FocusTimerStateHolder.state.value
        if (!cur.isRunning) return
        // Strict Mode disallows pausing during active work (breaks can be stopped cleanly)
        if (cur.strictMode && cur.phase == PomodoroPhase.WORK && !cur.isPaused) return
        val nowRealtime = SystemClock.elapsedRealtime()
        val nextPaused = !cur.isPaused
        if (nextPaused) {
            commitActiveTimers(cur, nowRealtime)
            audioEngine.stop()
            FeedbackEngine.playSessionPause(this)
        } else {
            phaseStartRealtimeMs = nowRealtime
            if (cur.phase == PomodoroPhase.WORK) {
                segmentStartRealtimeMs = nowRealtime
                audioEngine.start(cur.ambientSoundKey)
            }
            FeedbackEngine.playSessionStart(this)
        }
        FocusTimerStateHolder.update {
            it.copy(
                isPaused = nextPaused,
                totalWorkElapsedSec = (accumulatedWorkMs / 1000L).toInt().coerceAtLeast(it.totalWorkElapsedSec)
            )
        }
        updateForegroundNotification(FocusTimerStateHolder.state.value)
    }

    private fun finishSession(aborted: Boolean) {
        tickJob?.cancel()
        audioEngine.stop()
        syncFloatingBubble(active = false)

        val cur = FocusTimerStateHolder.state.value
        if (!cur.isRunning) {
            stopSelf()
            return
        }

        val nowRealtime = SystemClock.elapsedRealtime()
        val workDurationSec = currentWorkElapsedSec(cur).coerceAtLeast(
            if (cur.mode == FocusModeType.STOPWATCH) currentPhaseElapsedSec(cur) else 0
        )
        commitActiveTimers(cur, nowRealtime)
        sessionSaved = true
        val countedComplete = !aborted && workDurationSec >= 60
        if (countedComplete) {
            FeedbackEngine.playSessionComplete(this)
        } else {
            FeedbackEngine.playSessionPause(this)
        }

        val now = System.currentTimeMillis()
        val plannedTotalSec = when (cur.mode) {
            FocusModeType.POMODORO -> cur.workMinutes * 60 * cur.completedCycles.coerceAtLeast(1)
            FocusModeType.COUNTDOWN -> cur.plannedSec
            FocusModeType.STOPWATCH -> workDurationSec
        }

        serviceScope.launch {
            val today = LocalDate.now().toEpochDay()
            val repo = FocusApplication.instance.container.repository
            val goalMin = runCatching { FocusApplication.instance.container.prefs.getSnapshot().dailyGoalMinutes }.getOrDefault(0)
            val prevTodayMin = runCatching {
                val before = FocusApplication.instance.container.db.focusSessionDao().getAllOnce()
                StreakCalculator.creditedFocusSecondsForDay(before, today) / 60
            }.getOrDefault(0)

            val savedId = runCatching {
                repo.recordSession(
                    FocusSessionEntity(
                        mode = cur.mode.name,
                        startTimeMs = cur.startTimeMs.takeIf { it > 0L } ?: (now - workDurationSec * 1000L),
                        endTimeMs = now,
                        plannedDurationSec = plannedTotalSec,
                        actualDurationSec = workDurationSec,
                        completed = countedComplete,
                        aborted = aborted,
                        strictModeUsed = cur.strictMode,
                        routineId = cur.routineId,
                        note = ""
                    )
                )
            }.getOrNull()

            if (countedComplete && goalMin > 0 && prevTodayMin < goalMin) {
                val newTodayMin = prevTodayMin + (workDurationSec / 60)
                if (newTodayMin >= goalMin) {
                    postGoalReachedNotification(newTodayMin, goalMin)
                }
            }

            runCatching { FocusGoalWidget().updateAll(applicationContext) }
            runCatching { StreakRibbonWidget().updateAll(applicationContext) }

            val sessionStartMs = cur.startTimeMs.takeIf { it > 0L } ?: (now - workDurationSec * 1000L)
            FocusTimerStateHolder.update {
                TimerLiveState(
                    isRunning = false,
                    lastCompletedEventId = now,
                    lastSessionId = savedId,
                    lastSessionStartMs = sessionStartMs,
                    lastSessionAborted = aborted,
                    lastSessionDurationSec = workDurationSec,
                    mode = cur.mode,
                    workMinutes = cur.workMinutes,
                    shortBreakMinutes = cur.shortBreakMinutes,
                    longBreakMinutes = cur.longBreakMinutes,
                    cyclesBeforeLong = cur.cyclesBeforeLong,
                    ambientSoundKey = cur.ambientSoundKey
                )
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun syncFloatingBubble(active: Boolean) {
        serviceScope.launch(Dispatchers.IO) {
            val enabled = runCatching {
                FocusApplication.instance.container.prefs.getSnapshot().floatingBubbleEnabled
            }.getOrDefault(false)
            if (active && enabled && android.provider.Settings.canDrawOverlays(this@FocusTimerService)) {
                runCatching { startService(Intent(this@FocusTimerService, FocusFloatingBubbleService::class.java)) }
            } else {
                runCatching { stopService(Intent(this@FocusTimerService, FocusFloatingBubbleService::class.java)) }
            }
        }
    }

    private fun postGoalReachedNotification(focusedMin: Int, goalMin: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val pi = PendingIntent.getActivity(
            this,
            GOAL_NOTIFICATION_ID,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, FocusApplication.CHANNEL_ALERTS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Daily Focus Goal Hit!")
            .setContentText("You focused ${focusedMin}m today (goal: ${goalMin}m). Streak secured.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { NotificationManagerCompat.from(this).notify(GOAL_NOTIFICATION_ID, notif) }
    }

    private fun updateForegroundNotification(state: TimerLiveState) {
        val nm = getSystemService(android.app.NotificationManager::class.java) ?: return
        nm.notify(NOTIFICATION_ID, buildNotification(state))
    }

    private fun buildNotification(state: TimerLiveState): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sec = if (state.mode == FocusModeType.STOPWATCH) state.elapsedSec else state.remainingSec
        val mm = sec / 60
        val ss = sec % 60
        val timeText = "%02d:%02d".format(mm, ss)
        val phaseLabel = when {
            state.phase == PomodoroPhase.SHORT_BREAK -> "Short Break • Blocks Lifted"
            state.phase == PomodoroPhase.LONG_BREAK -> "Long Break • Blocks Lifted"
            state.zenMode -> "Zen Mode Active"
            state.strictMode -> "Strict Mode Active"
            else -> "Deep Focus Active"
        }

        return NotificationCompat.Builder(this, FocusApplication.CHANNEL_TIMER)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("$phaseLabel • $timeText")
            .setContentText(if (state.isPaused) "Paused" else "Tap to open telemetry timer")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    override fun onDestroy() {
        tickJob?.cancel()
        audioEngine.stop()
        val cur = FocusTimerStateHolder.state.value
        if (cur.isRunning && !sessionSaved) {
            val workDurationSec = currentWorkElapsedSec(cur)
            if (workDurationSec >= 60) {
                val now = System.currentTimeMillis()
                val plannedTotalSec = when (cur.mode) {
                    FocusModeType.POMODORO -> cur.workMinutes * 60 * cur.completedCycles.coerceAtLeast(1)
                    FocusModeType.COUNTDOWN -> cur.plannedSec
                    FocusModeType.STOPWATCH -> workDurationSec
                }
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    runCatching {
                        FocusApplication.instance.container.repository.recordSession(
                            FocusSessionEntity(
                                mode = cur.mode.name,
                                startTimeMs = cur.startTimeMs.takeIf { it > 0L } ?: (now - workDurationSec * 1000L),
                                endTimeMs = now,
                                plannedDurationSec = plannedTotalSec,
                                actualDurationSec = workDurationSec,
                                completed = true,
                                aborted = false,
                                strictModeUsed = cur.strictMode,
                                routineId = cur.routineId,
                                note = ""
                            )
                        )
                        FocusGoalWidget().updateAll(applicationContext)
                        StreakRibbonWidget().updateAll(applicationContext)
                    }
                }
            }
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 4101
        const val GOAL_NOTIFICATION_ID = 4302
        const val ACTION_START = "com.shivam.focus.action.TIMER_START"
        const val ACTION_PAUSE_RESUME = "com.shivam.focus.action.TIMER_PAUSE_RESUME"
        const val ACTION_SKIP_PHASE = "com.shivam.focus.action.TIMER_SKIP"
        const val ACTION_STOP_NORMAL = "com.shivam.focus.action.TIMER_STOP_NORMAL"
        const val ACTION_EMERGENCY_ABORT = "com.shivam.focus.action.TIMER_EMERGENCY_ABORT"
        const val ACTION_SET_SOUND = "com.shivam.focus.action.TIMER_SET_SOUND"
        const val ACTION_TOGGLE_ZEN = "com.shivam.focus.action.TIMER_TOGGLE_ZEN"

        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_PLANNED_SEC = "extra_planned_sec"
        const val EXTRA_WORK_MIN = "extra_work_min"
        const val EXTRA_SHORT_MIN = "extra_short_min"
        const val EXTRA_LONG_MIN = "extra_long_min"
        const val EXTRA_CYCLES = "extra_cycles"
        const val EXTRA_STRICT_MODE = "extra_strict_mode"
        const val EXTRA_ZEN_MODE = "extra_zen_mode"
        const val EXTRA_ROUTINE_ID = "extra_routine_id"
        const val EXTRA_SOUND_KEY = "extra_sound_key"
    }
}
