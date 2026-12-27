package com.shivam.focus.ui.overlay

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shivam.focus.data.db.FocusModeType
import com.shivam.focus.service.ActiveRoutineHolder
import com.shivam.focus.service.FocusTimerService
import com.shivam.focus.service.RoutineAlarmScheduler
import com.shivam.focus.ui.MainActivity
import com.shivam.focus.ui.components.TelemetryPillButton
import com.shivam.focus.ui.theme.FocusColors
import com.shivam.focus.ui.theme.FocusRadii
import com.shivam.focus.ui.theme.FocusTheme
import com.shivam.focus.ui.theme.tabular

class FocusAlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        val routineId = intent.getLongExtra(RoutineAlarmScheduler.EXTRA_ROUTINE_ID, -1L)
        val routineName = intent.getStringExtra("extra_routine_name") ?: "Scheduled Study Routine"
        val durationMin = intent.getIntExtra("extra_duration_min", 60)
        val strict = intent.getBooleanExtra("extra_strict", false)
        val zen = intent.getBooleanExtra("extra_zen", false)

        setContent {
            FocusTheme(oledBlack = false) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(FocusColors.BgCanvas)
                        .safeDrawingPadding()
                        .padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "SCHEDULED ROUTINE ACTIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = FocusColors.AccentPrimary
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape)
                                    .background(FocusColors.AccentPrimary.copy(alpha = 0.14f))
                                    .border(1.dp, FocusColors.AccentPrimary.copy(alpha = 0.5f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = null,
                                    tint = FocusColors.AccentPrimary,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                            Spacer(Modifier.height(24.dp))
                            Text(
                                text = routineName,
                                style = MaterialTheme.typography.headlineLarge,
                                color = FocusColors.TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "${durationMin}m block • Distraction shields already engaged",
                                style = MaterialTheme.typography.bodyLarge.tabular(),
                                color = FocusColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TelemetryPillButton(
                                text = "Start Focus",
                                onClick = {
                                    val timerIntent = Intent(this@FocusAlarmActivity, FocusTimerService::class.java).apply {
                                        action = FocusTimerService.ACTION_START
                                        putExtra(FocusTimerService.EXTRA_MODE, FocusModeType.COUNTDOWN.name)
                                        putExtra(FocusTimerService.EXTRA_PLANNED_SEC, durationMin * 60)
                                        putExtra(FocusTimerService.EXTRA_STRICT_MODE, strict)
                                        putExtra(FocusTimerService.EXTRA_ZEN_MODE, zen)
                                        putExtra(FocusTimerService.EXTRA_ROUTINE_ID, routineId)
                                    }
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        startForegroundService(timerIntent)
                                    } else {
                                        startService(timerIntent)
                                    }
                                    startActivity(Intent(this@FocusAlarmActivity, MainActivity::class.java))
                                    finish()
                                }
                            )

                            OutlinedButton(
                                onClick = {
                                    if (routineId > 0L) {
                                        RoutineAlarmScheduler.scheduleSnooze(this@FocusAlarmActivity, routineId, 5)
                                    }
                                    finish()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                shape = RoundedCornerShape(FocusRadii.Pill)
                            ) {
                                Text("Snooze 5m", color = FocusColors.TextPrimary)
                            }

                            TextButton(
                                onClick = {
                                    if (!strict) ActiveRoutineHolder.setActive(null)
                                    finish()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Dismiss", color = FocusColors.TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
