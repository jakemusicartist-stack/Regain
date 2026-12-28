package com.shivam.focus.ui.insights

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shivam.focus.FocusApplication
import com.shivam.focus.domain.StreakCalculator
import com.shivam.focus.domain.StreakSummary
import com.shivam.focus.engine.DailyTelemetry
import com.shivam.focus.engine.UsageStatsHelper
import com.shivam.focus.service.FocusTimerStateHolder
import com.shivam.focus.ui.components.AmbientTopAura
import com.shivam.focus.ui.components.TelemetryCard
import com.shivam.focus.ui.home.formatFocusCompact
import com.shivam.focus.ui.home.formatMinutesCompact
import com.shivam.focus.ui.theme.FocusColors
import com.shivam.focus.ui.theme.FocusMotion
import com.shivam.focus.ui.theme.LocalCanvasColor
import com.shivam.focus.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun InsightsScreen() {
    val context = LocalContext.current
    val repo = remember { FocusApplication.instance.container.repository }
    val scope = rememberCoroutineScope()
    val sessions by repo.sessions.collectAsStateWithLifecycle(initialValue = emptyList())
    val streakSummary by repo.streakSummary.collectAsStateWithLifecycle(
        initialValue = StreakSummary(0, 0, 2, 2, emptyList(), null)
    )
    val timerState by FocusTimerStateHolder.state.collectAsStateWithLifecycle()
    val liveWorkSec = if (timerState.isRunning) timerState.totalWorkElapsedSec else 0

    var telemetry by remember { mutableStateOf(DailyTelemetry(0, 0, emptyList())) }
    var weeklyScreenMin by remember { mutableStateOf<List<Int>>(List(7) { 0 }) }
    var chartVisible by remember { mutableStateOf(false) }
    var resumeTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(resumeTick) {
        chartVisible = true
        val (todayT, weekT) = withContext(Dispatchers.IO) {
            val t = UsageStatsHelper.queryTodayTelemetry(context)
            val today = LocalDate.now()
            val zone = ZoneId.systemDefault()
            val week = (6 downTo 0).map { offset ->
                val d = today.minusDays(offset.toLong())
                val start = d.atStartOfDay(zone).toInstant().toEpochMilli()
                val end = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                UsageStatsHelper.queryDayTotalMinutes(context, start, end)
            }
            t to week
        }
        telemetry = todayT
        weeklyScreenMin = weekT
    }

    val today = LocalDate.now()
    val todayFocusedSec = remember(sessions, today, liveWorkSec) {
        val epoch = today.toEpochDay()
        val counted = StreakCalculator.totalFocusedSecondsForDay(sessions, epoch)
        val base = if (counted >= 60) {
            counted
        } else {
            val zone = ZoneId.systemDefault()
            sessions.filter {
                Instant.ofEpochMilli(it.startTimeMs).atZone(zone).toLocalDate().toEpochDay() == epoch
            }.sumOf { it.actualDurationSec }
        }
        base + liveWorkSec
    }
    val weeklyFocusMin = remember(sessions, liveWorkSec) {
        (6 downTo 0).map { offset ->
            val epoch = today.minusDays(offset.toLong()).toEpochDay()
            val baseSec = StreakCalculator.totalFocusedSecondsForDay(sessions, epoch)
            (baseSec + if (offset == 0) liveWorkSec else 0) / 60
        }
    }
    val dayLabels = remember {
        val fmt = DateTimeFormatter.ofPattern("E")
        (6 downTo 0).map { today.minusDays(it.toLong()).format(fmt).take(2) }
    }

    // Staggered rising animations for each bar (ui-ux-motion-craft staggering)
    val focusFactors = (0..6).map { i ->
        animateFloatAsState(
            targetValue = if (chartVisible) 1f else 0f,
            animationSpec = tween(durationMillis = 280, delayMillis = i * 35, easing = FocusMotion.Easing),
            label = "focusBar$i"
        ).value
    }

    val canvas = LocalCanvasColor.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvas)
    ) {
        AmbientTopAura()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Insights", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold))
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TelemetryCard(modifier = Modifier.weight(1f)) {
                        Text("Focused", style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            formatFocusCompact(todayFocusedSec),
                            style = MaterialTheme.typography.headlineMedium.tabular(),
                            color = FocusColors.AccentPrimary
                        )
                    }
                    TelemetryCard(modifier = Modifier.weight(1f)) {
                        Text("Screen • Unlocks", style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${formatMinutesCompact(telemetry.totalScreenMinutes)} • ${telemetry.unlockCount}",
                            style = MaterialTheme.typography.titleLarge.tabular()
                        )
                    }
                }
            }

            item {
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Text("7-Day Activity", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(14.dp))
                    val maxVal = maxOf(
                        weeklyFocusMin.maxOrNull() ?: 60,
                        weeklyScreenMin.maxOrNull() ?: 60,
                        60
                    ).toFloat()
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(144.dp)
                    ) {
                        val slotW = size.width / 7f
                        val barW = slotW * 0.28f
                        for (i in 0..6) {
                            val factor = focusFactors[i]
                            val focusH = (weeklyFocusMin[i] / maxVal) * size.height * factor
                            val screenH = (weeklyScreenMin[i] / maxVal) * size.height * factor
                            val baseX = i * slotW + slotW * 0.18f
                            drawRoundRect(
                                color = FocusColors.SurfaceElevated,
                                topLeft = Offset(baseX + barW + 4f, size.height - screenH),
                                size = Size(barW, screenH),
                                cornerRadius = CornerRadius(8f, 8f)
                            )
                            drawRoundRect(
                                color = FocusColors.AccentPrimary,
                                topLeft = Offset(baseX, size.height - focusH),
                                size = Size(barW, focusH),
                                cornerRadius = CornerRadius(8f, 8f)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        dayLabels.forEach { lbl ->
                            Text(lbl, style = MaterialTheme.typography.labelSmall, color = FocusColors.TextSecondary)
                        }
                    }
                }
            }

            if (sessions.isNotEmpty()) {
                item {
                    Text("History", style = MaterialTheme.typography.titleLarge)
                }
                items(sessions.take(40), key = { it.id }) { s ->
                    val statusLabel = when {
                        s.aborted && s.actualDurationSec >= 60 -> "Early exit • Counted"
                        s.aborted -> "Aborted"
                        s.actualDurationSec >= 60 -> "Credited"
                        else -> "<60s"
                    }
                    val statusColor = when {
                        s.aborted -> FocusColors.AccentWarning
                        s.actualDurationSec >= 60 -> FocusColors.AccentPrimary
                        else -> FocusColors.TextMuted
                    }
                    val timeStr = remember(s.startTimeMs) {
                        DateTimeFormatter.ofPattern("MMM d, HH:mm")
                            .withZone(ZoneId.systemDefault())
                            .format(Instant.ofEpochMilli(s.startTimeMs))
                    }

                    TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${s.mode} • %02d:%02d".format(s.actualDurationSec / 60, s.actualDurationSec % 60),
                                    style = MaterialTheme.typography.titleMedium.tabular()
                                )
                                Text(
                                    text = "$timeStr • $statusLabel",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = statusColor
                                )
                                if (s.note.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(s.note, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            IconButton(onClick = { scope.launch { repo.deleteSession(s.id) } }) {
                                Icon(Icons.Rounded.Delete, "Delete session", tint = FocusColors.TextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}
