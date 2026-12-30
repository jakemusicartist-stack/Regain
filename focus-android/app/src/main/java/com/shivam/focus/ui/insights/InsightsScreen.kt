package com.shivam.focus.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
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
import androidx.compose.ui.draw.clip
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
import com.shivam.focus.data.db.StreakStatus
import com.shivam.focus.data.prefs.FocusSettingsState
import com.shivam.focus.domain.StreakCalculator
import com.shivam.focus.domain.StreakSummary
import com.shivam.focus.engine.DailyTelemetry
import com.shivam.focus.engine.UsageStatsHelper
import com.shivam.focus.service.FocusTimerStateHolder
import com.shivam.focus.ui.components.AmbientTopAura
import com.shivam.focus.ui.components.RegainPillChip
import com.shivam.focus.ui.components.TelemetryCard
import com.shivam.focus.ui.home.formatFocusCompact
import com.shivam.focus.ui.home.formatMinutesCompact
import com.shivam.focus.ui.theme.FocusColors
import com.shivam.focus.ui.theme.FocusMotion
import com.shivam.focus.ui.theme.FocusRadii
import com.shivam.focus.ui.theme.LocalCanvasColor
import com.shivam.focus.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun InsightsScreen(onOpenTimer: () -> Unit = {}) {
    val context = LocalContext.current
    val repo = remember { FocusApplication.instance.container.repository }
    val scope = rememberCoroutineScope()
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = FocusSettingsState())
    val sessions by repo.sessions.collectAsStateWithLifecycle(initialValue = emptyList())
    val streakDays by repo.streakDays.collectAsStateWithLifecycle(initialValue = emptyList())
    val plannedTasks by repo.plannedTasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val streakSummary by repo.streakSummary.collectAsStateWithLifecycle(
        initialValue = StreakSummary(0, 0, 2, 2, emptyList(), null, 0)
    )
    val timerState by FocusTimerStateHolder.state.collectAsStateWithLifecycle()
    val liveWorkSec = if (timerState.isRunning) timerState.totalWorkElapsedSec else 0
    var viewTab by remember { mutableIntStateOf(0) } // 0 = Overview, 1 = Calendar
    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedCalendarDate by remember { mutableStateOf(LocalDate.now()) }
    var showAddTaskDialog by remember { mutableStateOf(false) }

    var telemetry by remember { mutableStateOf(DailyTelemetry(0, 0, emptyList())) }
    var weeklyScreenMin by remember { mutableStateOf<List<Int>>(List(7) { 0 }) }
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

    val zone = remember { ZoneId.systemDefault() }
    val today = LocalDate.now()
    val todayEpoch = today.toEpochDay()
    // null = show All history, otherwise filter to the selected epochDay
    var selectedEpochDay by remember { mutableStateOf<Long?>(todayEpoch) }

    val streakDayMap = remember(streakDays) { streakDays.associateBy { it.epochDay } }
    val recentDays = remember(todayEpoch) { (13 downTo 0).map { today.minusDays(it.toLong()) } }

    val todayFocusedSec = remember(sessions, todayEpoch, liveWorkSec) {
        val counted = StreakCalculator.totalFocusedSecondsForDay(sessions, todayEpoch)
        val base = if (counted >= 60) {
            counted
        } else {
            sessions.filter {
                Instant.ofEpochMilli(it.startTimeMs).atZone(zone).toLocalDate().toEpochDay() == todayEpoch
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

    val filteredSessions = remember(sessions, selectedEpochDay) {
        val target = selectedEpochDay
        if (target == null) sessions else sessions.filter {
            Instant.ofEpochMilli(it.startTimeMs).atZone(zone).toLocalDate().toEpochDay() == target
        }
    }

    val selectedDayFocusSec = remember(sessions, selectedEpochDay, liveWorkSec, todayEpoch) {
        val target = selectedEpochDay ?: return@remember sessions.sumOf { it.actualDurationSec } + liveWorkSec
        val sum = sessions.filter {
            Instant.ofEpochMilli(it.startTimeMs).atZone(zone).toLocalDate().toEpochDay() == target
        }.sumOf { it.actualDurationSec }
        if (target == todayEpoch) sum + liveWorkSec else sum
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Insights", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RegainPillChip("Overview", viewTab == 0, { viewTab = 0 }, textStyle = MaterialTheme.typography.labelSmall)
                        RegainPillChip("Calendar", viewTab == 1, { viewTab = 1 }, textStyle = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (viewTab == 1) {
                item {
                    MonthlyCalendarSection(
                        visibleMonth = visibleMonth,
                        selectedDate = selectedCalendarDate,
                        today = today,
                        dailyGoalMinutes = settings.dailyGoalMinutes,
                        sessions = sessions,
                        plannedTasks = plannedTasks,
                        onChangeMonth = { visibleMonth = it },
                        onSelectDate = { selectedCalendarDate = it }
                    )
                }
                item {
                    val selectedEp = selectedCalendarDate.toEpochDay()
                    val tasksForSelectedDay = remember(plannedTasks, selectedEp) {
                        plannedTasks.filter { it.epochDay == selectedEp }
                    }
                    SelectedDayDetailPanel(
                        selectedDate = selectedCalendarDate,
                        today = today,
                        dailyGoalMinutes = settings.dailyGoalMinutes,
                        sessions = sessions,
                        liveWorkSec = liveWorkSec,
                        tasksForDay = tasksForSelectedDay,
                        onAddTaskClick = { showAddTaskDialog = true },
                        onToggleTask = { t -> scope.launch { repo.togglePlannedTask(t) } },
                        onDeleteTask = { id -> scope.launch { repo.deletePlannedTask(id) } },
                        onDeleteSession = { id -> scope.launch { repo.deleteSession(id) } },
                        onStartFocus = onOpenTimer
                    )
                }
            } else {

            // Primary metrics
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TelemetryCard(modifier = Modifier.weight(1f)) {
                        Text("Focused Today", style = MaterialTheme.typography.labelSmall)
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

            // Streak summary strip
            item {
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocalFireDepartment, null, tint = FocusColors.AccentWarning, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text("${streakSummary.currentStreak}d", style = MaterialTheme.typography.titleLarge.tabular())
                                Text("Current", style = MaterialTheme.typography.labelSmall, color = FocusColors.TextMuted)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.EmojiEvents, null, tint = FocusColors.AccentPrimary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text("${streakSummary.longestStreak}d", style = MaterialTheme.typography.titleLarge.tabular())
                                Text("Best", style = MaterialTheme.typography.labelSmall, color = FocusColors.TextMuted)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AcUnit, null, tint = FocusColors.AccentPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text("${streakSummary.freezesRemainingThisWeek}/${streakSummary.freezesPerWeek}", style = MaterialTheme.typography.titleLarge.tabular())
                                Text("Freezes", style = MaterialTheme.typography.labelSmall, color = FocusColors.TextMuted)
                            }
                        }
                    }
                }
            }

            // 7-day bar chart with readable labels, legend, and instant full height
            item {
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("7-Day Activity", style = MaterialTheme.typography.titleMedium)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(FocusColors.AccentPrimary))
                                Text("Focus", style = MaterialTheme.typography.labelSmall, color = FocusColors.TextSecondary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color(0xFF334037)))
                                Text("Screen", style = MaterialTheme.typography.labelSmall, color = FocusColors.TextSecondary)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val maxVal = maxOf(
                        weeklyFocusMin.maxOrNull() ?: 60,
                        weeklyScreenMin.maxOrNull() ?: 60,
                        60
                    ).toFloat()
                    // Numeric value labels above each day's focus bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        weeklyFocusMin.forEach { mins ->
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (mins > 0) formatMinutesCompact(mins) else "",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = FocusColors.AccentPrimary
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                    ) {
                        val slotW = size.width / 7f
                        val barW = slotW * 0.30f
                        val gap = 4f
                        val baselineY = size.height
                        // Subtle baseline
                        drawLine(
                            color = FocusColors.BorderHairline,
                            start = Offset(0f, baselineY),
                            end = Offset(size.width, baselineY),
                            strokeWidth = 1.5f
                        )
                        for (i in 0..6) {
                            val focusH = if (weeklyFocusMin[i] > 0) {
                                ((weeklyFocusMin[i] / maxVal) * (size.height - 6f)).coerceAtLeast(10f)
                            } else 0f
                            val screenH = if (weeklyScreenMin[i] > 0) {
                                ((weeklyScreenMin[i] / maxVal) * (size.height - 6f)).coerceAtLeast(6f)
                            } else 0f
                            val groupW = barW * 2f + gap
                            val baseX = i * slotW + (slotW - groupW) / 2f
                            if (screenH > 0f) {
                                drawRoundRect(
                                    color = androidx.compose.ui.graphics.Color(0xFF334037),
                                    topLeft = Offset(baseX + barW + gap, baselineY - screenH),
                                    size = Size(barW, screenH),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                            }
                            if (focusH > 0f) {
                                drawRoundRect(
                                    color = FocusColors.AccentPrimary,
                                    topLeft = Offset(baseX, baselineY - focusH),
                                    size = Size(barW, focusH),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        dayLabels.forEach { lbl ->
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = FocusColors.TextSecondary)
                            }
                        }
                    }
                }
            }

            // Day-by-day history selector (past 14 days + All)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("History Log", style = MaterialTheme.typography.titleLarge)
                        RegainPillChip(
                            text = "All Days",
                            selected = selectedEpochDay == null,
                            onClick = { selectedEpochDay = null },
                            textStyle = MaterialTheme.typography.labelSmall
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        recentDays.reversed().forEach { date ->
                            val ep = date.toEpochDay()
                            val selected = selectedEpochDay == ep
                            val dayMin = StreakCalculator.totalFocusedSecondsForDay(sessions, ep) / 60
                            val stored = streakDayMap[ep]
                            val goal = stored?.goalMinutes ?: settings.dailyGoalMinutes
                            val dotColor = when {
                                stored?.status == StreakStatus.COMPLETED.name || (goal > 0 && dayMin >= goal) -> FocusColors.AccentPrimary
                                stored?.status == StreakStatus.FROZEN.name -> FocusColors.AccentWarning
                                dayMin > 0 -> FocusColors.AccentPrimary.copy(alpha = 0.5f)
                                else -> FocusColors.SurfaceElevated
                            }
                            val dayNum = date.dayOfMonth.toString()
                            val weekday = date.format(DateTimeFormatter.ofPattern("E")).take(2)
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) FocusColors.AccentPrimaryDim else FocusColors.SurfaceCard)
                                    .border(
                                        width = if (selected) 1.dp else 0.75.dp,
                                        color = if (selected) FocusColors.AccentPrimary else FocusColors.BorderHairline,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedEpochDay = ep }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(weekday, style = MaterialTheme.typography.labelSmall, color = FocusColors.TextSecondary)
                                Text(
                                    dayNum,
                                    style = MaterialTheme.typography.titleMedium.tabular(),
                                    color = if (selected) FocusColors.AccentPrimary else FocusColors.TextPrimary
                                )
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                            }
                        }
                    }
                }
            }

            // Selected day summary card
            item {
                val targetEp = selectedEpochDay
                val headerText = if (targetEp == null) {
                    "All Recorded Sessions"
                } else {
                    val d = LocalDate.ofEpochDay(targetEp)
                    if (d == today) "Today • ${d.format(DateTimeFormatter.ofPattern("MMM d"))}"
                    else d.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
                }
                val statusText = if (targetEp != null) {
                    val stored = streakDayMap[targetEp]
                    val goal = stored?.goalMinutes ?: settings.dailyGoalMinutes
                    val countedMin = StreakCalculator.totalFocusedSecondsForDay(sessions, targetEp) / 60
                    when {
                        stored?.status == StreakStatus.COMPLETED.name || (goal > 0 && countedMin >= goal) -> "Goal Completed (${formatMinutesCompact(countedMin)} / ${formatMinutesCompact(goal)})"
                        stored?.status == StreakStatus.FROZEN.name -> "Streak Freeze Used"
                        targetEp == todayEpoch -> "${formatMinutesCompact((goal - countedMin).coerceAtLeast(0))} left of ${formatMinutesCompact(goal)} goal"
                        countedMin > 0 -> "${formatMinutesCompact(countedMin)} / ${formatMinutesCompact(goal)} goal"
                        else -> "Goal Missed"
                    }
                } else {
                    "${sessions.size} total sessions"
                }

                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(headerText, style = MaterialTheme.typography.titleMedium)
                            Text(statusText, style = MaterialTheme.typography.labelSmall, color = FocusColors.TextSecondary)
                        }
                        Text(
                            text = formatFocusCompact(selectedDayFocusSec),
                            style = MaterialTheme.typography.titleLarge.tabular(),
                            color = FocusColors.AccentPrimary
                        )
                    }
                }
            }

            if (filteredSessions.isEmpty()) {
                item {
                    TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No focus sessions logged for this day yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = FocusColors.TextSecondary
                        )
                    }
                }
            } else {
                items(filteredSessions.take(80), key = { it.id }) { s ->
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
                            .withZone(zone)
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

    if (showAddTaskDialog) {
        QuickAddTaskDialog(
            targetDate = selectedCalendarDate,
            onDismiss = { showAddTaskDialog = false },
            onSave = { title, subject, estMin ->
                scope.launch {
                    repo.addPlannedTask(
                        epochDay = selectedCalendarDate.toEpochDay(),
                        title = title,
                        subject = subject,
                        estimatedMinutes = estMin
                    )
                    showAddTaskDialog = false
                }
            }
        )
    }
}
