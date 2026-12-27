package com.shivam.focus.ui.timer

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shivam.focus.FocusApplication
import com.shivam.focus.data.db.FocusModeType
import com.shivam.focus.data.prefs.FocusSettingsState
import com.shivam.focus.service.FocusTimerService
import com.shivam.focus.service.FocusTimerStateHolder
import com.shivam.focus.service.PomodoroPhase
import com.shivam.focus.ui.components.AuroraFocusBackdrop
import com.shivam.focus.ui.components.DistractionIconStack
import com.shivam.focus.ui.components.EmergencyHoldButton
import com.shivam.focus.ui.components.RegainPillChip
import com.shivam.focus.ui.components.TelemetryPillButton
import com.shivam.focus.ui.components.TelemetryRingGauge
import com.shivam.focus.ui.theme.FocusColors
import com.shivam.focus.ui.theme.FocusRadii
import com.shivam.focus.ui.theme.LocalCanvasColor
import com.shivam.focus.ui.theme.tabular
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusTimerScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val repo = remember { FocusApplication.instance.container.repository }
    val scope = rememberCoroutineScope()
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = FocusSettingsState())
    val live by FocusTimerStateHolder.state.collectAsStateWithLifecycle()

    var selectedMode by remember(live.isRunning) { mutableStateOf(live.mode) }
    var countdownMinutes by remember { mutableIntStateOf(45) }
    var workMinutes by remember(settings.pomodoroWorkMinutes) { mutableIntStateOf(settings.pomodoroWorkMinutes) }
    var strictMode by remember(settings.strictModeDefault) { mutableStateOf(settings.strictModeDefault) }
    var zenMode by remember { mutableStateOf(false) }
    var soundKey by remember(settings.ambientSoundKey) { mutableStateOf(settings.ambientSoundKey) }

    val canvas = LocalCanvasColor.current
    val isBreak = live.isRunning && live.mode == FocusModeType.POMODORO && live.phase != PomodoroPhase.WORK

    val ringProgress = when {
        !live.isRunning -> 1f
        live.mode == FocusModeType.STOPWATCH -> ((live.elapsedSec % 60) / 60f).coerceIn(0.05f, 1f)
        live.plannedSec <= 0 -> 1f
        else -> (live.remainingSec.toFloat() / live.plannedSec.toFloat()).coerceIn(0f, 1f)
    }

    val displaySec = when {
        live.isRunning && live.mode == FocusModeType.STOPWATCH -> live.elapsedSec
        live.isRunning -> live.remainingSec
        selectedMode == FocusModeType.POMODORO -> workMinutes * 60
        selectedMode == FocusModeType.COUNTDOWN -> countdownMinutes * 60
        else -> 0
    }

    val ringColor = when {
        isBreak -> FocusColors.StateSuccess
        live.isRunning && live.strictMode -> FocusColors.AccentWarning
        else -> FocusColors.AccentPrimary
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvas)
    ) {
        AuroraFocusBackdrop(accent = ringColor)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = FocusColors.TextPrimary)
                }
                Text(
                    text = when {
                        isBreak -> "BREAK • BLOCKS LIFTED"
                        live.isRunning && live.zenMode -> "ZEN MODE"
                        live.isRunning && live.strictMode -> "STRICT LOCK"
                        live.isRunning -> "FOCUSING"
                        else -> "FOCUS"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = ringColor
                )
                Spacer(Modifier.width(48.dp))
            }

            if (!live.isRunning) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FocusModeType.entries.forEach { mode ->
                        RegainPillChip(
                            text = when (mode) {
                                FocusModeType.POMODORO -> "Pomodoro"
                                FocusModeType.COUNTDOWN -> "Timer"
                                FocusModeType.STOPWATCH -> "Stopwatch"
                            },
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Immersive Breathing Ring
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                TelemetryRingGauge(
                    progress = ringProgress,
                    size = 266.dp,
                    strokeWidth = 14.dp,
                    accentColor = ringColor,
                    breathing = live.isRunning && !live.isPaused
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "%02d:%02d".format(displaySec / 60, displaySec % 60),
                            style = MaterialTheme.typography.displayLarge.tabular(),
                            color = FocusColors.TextPrimary
                        )
                        Spacer(Modifier.height(10.dp))
                        DistractionIconStack(iconSize = 20.dp)
                        if (live.isRunning && live.mode == FocusModeType.POMODORO) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Cycle ${live.completedCycles + 1}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = FocusColors.TextSecondary
                            )
                        }
                    }
                }
            }

            // Minimal Controls Dock
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!live.isRunning && selectedMode != FocusModeType.STOPWATCH) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val options = if (selectedMode == FocusModeType.POMODORO) listOf(15, 25, 45, 50) else listOf(15, 30, 45, 60, 90)
                        options.forEach { min ->
                            val active = if (selectedMode == FocusModeType.POMODORO) workMinutes == min else countdownMinutes == min
                            RegainPillChip(
                                text = "${min}m",
                                selected = active,
                                onClick = {
                                    if (selectedMode == FocusModeType.POMODORO) workMinutes = min else countdownMinutes = min
                                },
                                textStyle = MaterialTheme.typography.labelLarge.tabular()
                            )
                        }
                    }
                }

                // Sound & Mode Chips
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val sounds = listOf("none" to "Silent", "brown_noise" to "Brown Noise", "rain" to "Rain", "soft_pulse" to "Pulse")
                    sounds.forEach { (key, label) ->
                        val current = if (live.isRunning) live.ambientSoundKey else soundKey
                        RegainPillChip(
                            text = label,
                            selected = current == key,
                            onClick = {
                                soundKey = key
                                scope.launch { repo.updateSettings { it.copy(ambientSoundKey = key) } }
                                if (live.isRunning) {
                                    context.startService(
                                        Intent(context, FocusTimerService::class.java).apply {
                                            action = FocusTimerService.ACTION_SET_SOUND
                                            putExtra(FocusTimerService.EXTRA_SOUND_KEY, key)
                                        }
                                    )
                                }
                            }
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    RegainPillChip(
                        text = "Strict Lock",
                        selected = if (live.isRunning) live.strictMode else strictMode,
                        enabled = !live.isRunning,
                        onClick = { strictMode = !strictMode },
                        accentColor = FocusColors.AccentWarning
                    )
                    RegainPillChip(
                        text = "Zen Mode",
                        selected = if (live.isRunning) live.zenMode else zenMode,
                        onClick = {
                            if (live.isRunning && !live.strictMode) {
                                context.startService(
                                    Intent(context, FocusTimerService::class.java).apply {
                                        action = FocusTimerService.ACTION_TOGGLE_ZEN
                                    }
                                )
                            } else if (!live.isRunning) {
                                zenMode = !zenMode
                            }
                        }
                    )
                }

                Spacer(Modifier.height(6.dp))

                if (!live.isRunning) {
                    TelemetryPillButton(
                        text = "Start Focus",
                        onClick = {
                            val intent = Intent(context, FocusTimerService::class.java).apply {
                                action = FocusTimerService.ACTION_START
                                putExtra(FocusTimerService.EXTRA_MODE, selectedMode.name)
                                putExtra(FocusTimerService.EXTRA_WORK_MIN, workMinutes)
                                putExtra(FocusTimerService.EXTRA_SHORT_MIN, settings.pomodoroShortBreakMinutes)
                                putExtra(FocusTimerService.EXTRA_LONG_MIN, settings.pomodoroLongBreakMinutes)
                                putExtra(FocusTimerService.EXTRA_CYCLES, settings.pomodoroCyclesBeforeLong)
                                putExtra(FocusTimerService.EXTRA_PLANNED_SEC, countdownMinutes * 60)
                                putExtra(FocusTimerService.EXTRA_STRICT_MODE, strictMode)
                                putExtra(FocusTimerService.EXTRA_ZEN_MODE, zenMode)
                                putExtra(FocusTimerService.EXTRA_SOUND_KEY, soundKey)
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                context.startForegroundService(intent)
                            } else {
                                context.startService(intent)
                            }
                        }
                    )
                } else {
                    if (!live.strictMode || isBreak) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    context.startService(
                                        Intent(context, FocusTimerService::class.java).apply {
                                            action = FocusTimerService.ACTION_PAUSE_RESUME
                                        }
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                shape = RoundedCornerShape(FocusRadii.Pill)
                            ) {
                                Text(if (live.isPaused) "Resume" else "Pause", color = FocusColors.TextPrimary)
                            }
                            if (live.mode == FocusModeType.POMODORO) {
                                OutlinedButton(
                                    onClick = {
                                        context.startService(
                                            Intent(context, FocusTimerService::class.java).apply {
                                                action = FocusTimerService.ACTION_SKIP_PHASE
                                            }
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp),
                                    shape = RoundedCornerShape(FocusRadii.Pill)
                                ) {
                                    Text(if (isBreak) "Skip Break" else "Break", color = FocusColors.AccentPrimary)
                                }
                            }
                        }
                        TelemetryPillButton(
                            text = if (isBreak) "End Break" else "Finish Session",
                            onClick = {
                                context.startService(
                                    Intent(context, FocusTimerService::class.java).apply {
                                        action = FocusTimerService.ACTION_STOP_NORMAL
                                    }
                                )
                            }
                        )
                    } else {
                        EmergencyHoldButton(
                            label = "Hold 10s to Exit Strict Session",
                            onCompleted = {
                                context.startService(
                                    Intent(context, FocusTimerService::class.java).apply {
                                        action = FocusTimerService.ACTION_EMERGENCY_ABORT
                                    }
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
