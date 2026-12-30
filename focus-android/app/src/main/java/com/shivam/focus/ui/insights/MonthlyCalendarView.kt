package com.shivam.focus.ui.insights

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shivam.focus.data.db.FocusSessionEntity
import com.shivam.focus.data.db.PlannedTaskEntity
import com.shivam.focus.domain.StreakCalculator
import com.shivam.focus.ui.components.RegainInputField
import com.shivam.focus.ui.components.RegainPillChip
import com.shivam.focus.ui.components.TelemetryCard
import com.shivam.focus.ui.components.TelemetryPillButton
import com.shivam.focus.ui.components.TelemetryRingGauge
import com.shivam.focus.ui.home.formatFocusCompact
import com.shivam.focus.ui.home.formatMinutesCompact
import com.shivam.focus.ui.theme.FocusColors
import com.shivam.focus.ui.theme.FocusMotion
import com.shivam.focus.ui.theme.FocusRadii
import com.shivam.focus.ui.theme.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun MiniCompletionRing(
    dayNumber: Int,
    progress: Float,
    isToday: Boolean,
    isSelected: Boolean,
    isFuture: Boolean,
    hasPlannedTasks: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    ringSize: Dp = 36.dp
) {
    val clamped = progress.coerceIn(0f, 1f)
    val isClosed = progress >= 1f && !isFuture
    val animatedProgress by animateFloatAsState(
        targetValue = if (isFuture) 0f else clamped,
        animationSpec = FocusMotion.ringSpring(),
        label = "miniRing"
    )
    val cellShape = RoundedCornerShape(14.dp)
    val bgColor = when {
        isSelected -> FocusColors.AccentPrimary.copy(alpha = 0.14f)
        isToday -> Color(0xFF1A221D)
        else -> Color.Transparent
    }

    Column(
        modifier = modifier
            .clip(cellShape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(ringSize),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(ringSize)) {
                val strokeW = (if (isToday || isSelected) 3.0.dp else 2.5.dp).toPx()
                val stroke = Stroke(width = strokeW, cap = StrokeCap.Round)
                if (isClosed) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(FocusColors.AccentPrimary.copy(alpha = 0.30f), Color.Transparent),
                            radius = size.minDimension * 0.62f
                        )
                    )
                }
                drawArc(
                    color = when {
                        isToday -> FocusColors.AccentPrimary.copy(alpha = 0.32f)
                        isFuture -> Color(0xFF1C221E)
                        else -> Color(0xFF28322B)
                    },
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke
                )
                if (!isFuture && animatedProgress > 0.01f) {
                    drawArc(
                        color = if (isClosed) FocusColors.AccentPrimary else FocusColors.AccentPrimary.copy(alpha = 0.90f),
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        style = stroke
                    )
                }
            }
            Text(
                text = dayNumber.toString(),
                style = MaterialTheme.typography.labelSmall.tabular().copy(
                    fontWeight = if (isToday || isSelected || isClosed) FontWeight.Bold else FontWeight.Medium
                ),
                color = when {
                    isClosed || isToday || isSelected -> FocusColors.TextPrimary
                    isFuture -> FocusColors.TextMuted
                    else -> FocusColors.TextSecondary
                }
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(
                    when {
                        hasPlannedTasks && isFuture -> FocusColors.AccentWarning
                        hasPlannedTasks -> FocusColors.AccentPrimary
                        isClosed -> FocusColors.AccentPrimary
                        isToday -> FocusColors.AccentPrimary.copy(alpha = 0.7f)
                        else -> Color.Transparent
                    }
                )
        )
    }
}

@Composable
fun MonthlyCalendarSection(
    visibleMonth: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    dailyGoalMinutes: Int,
    sessions: List<FocusSessionEntity>,
    plannedTasks: List<PlannedTaskEntity>,
    onChangeMonth: (YearMonth) -> Unit,
    onSelectDate: (LocalDate) -> Unit
) {
    val goalMin = dailyGoalMinutes.coerceAtLeast(1)
    val firstDayOfMonth = visibleMonth.atDay(1)
    // Monday = 0 .. Sunday = 6
    val leadingBlanks = (firstDayOfMonth.dayOfWeek.value - 1).coerceIn(0, 6)
    val daysInMonth = visibleMonth.lengthOfMonth()
    val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7
    val monthLabel = remember(visibleMonth) {
        visibleMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
    }
    val tasksByEpoch = remember(plannedTasks) { plannedTasks.groupBy { it.epochDay } }

    TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onChangeMonth(visibleMonth.minusMonths(1)) }) {
                Icon(Icons.Rounded.ChevronLeft, "Previous month", tint = FocusColors.TextPrimary)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(monthLabel, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                if (visibleMonth != YearMonth.from(today)) {
                    Text(
                        text = "Jump to Today",
                        style = MaterialTheme.typography.labelSmall,
                        color = FocusColors.AccentPrimary,
                        modifier = Modifier.clickable {
                            onChangeMonth(YearMonth.from(today))
                            onSelectDate(today)
                        }
                    )
                }
            }
            IconButton(onClick = { onChangeMonth(visibleMonth.plusMonths(1)) }) {
                Icon(Icons.Rounded.ChevronRight, "Next month", tint = FocusColors.TextPrimary)
            }
        }

        Spacer(Modifier.height(6.dp))

        // Weekday labels
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(d, style = MaterialTheme.typography.labelSmall, color = FocusColors.TextMuted)
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // 7-column calendar grid with mini completion rings
        for (rowIdx in 0 until (totalCells / 7)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                for (colIdx in 0..6) {
                    val cellIdx = rowIdx * 7 + colIdx
                    val dayNum = cellIdx - leadingBlanks + 1
                    if (dayNum in 1..daysInMonth) {
                        val date = visibleMonth.atDay(dayNum)
                        val ep = date.toEpochDay()
                        val isFuture = date.isAfter(today)
                        val focusMin = if (isFuture) 0 else StreakCalculator.totalFocusedSecondsForDay(sessions, ep) / 60
                        val progress = focusMin.toFloat() / goalMin.toFloat()
                        val hasTasks = !tasksByEpoch[ep].isNullOrEmpty()
                        MiniCompletionRing(
                            dayNumber = dayNum,
                            progress = progress,
                            isToday = date == today,
                            isSelected = date == selectedDate,
                            isFuture = isFuture,
                            hasPlannedTasks = hasTasks,
                            onClick = { onSelectDate(date) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
            if (rowIdx < (totalCells / 7) - 1) Spacer(Modifier.height(4.dp))
        }

        Spacer(Modifier.height(10.dp))
        // Pre-attentive legend: solid closed ring, half-arc partial, amber planned dot
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(FocusColors.AccentPrimary))
                Text("Goal hit", style = MaterialTheme.typography.labelSmall, color = FocusColors.TextSecondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Canvas(modifier = Modifier.size(10.dp)) {
                    val s = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(Color(0xFF2B352E), -90f, 360f, false, style = s)
                    drawArc(FocusColors.AccentPrimary, -90f, 180f, false, style = s)
                }
                Text("Partial", style = MaterialTheme.typography.labelSmall, color = FocusColors.TextSecondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(FocusColors.AccentWarning))
                Text("Planned", style = MaterialTheme.typography.labelSmall, color = FocusColors.TextSecondary)
            }
        }
    }
}

@Composable
fun SelectedDayDetailPanel(
    selectedDate: LocalDate,
    today: LocalDate,
    dailyGoalMinutes: Int,
    sessions: List<FocusSessionEntity>,
    liveWorkSec: Int,
    tasksForDay: List<PlannedTaskEntity>,
    onAddTaskClick: () -> Unit,
    onToggleTask: (PlannedTaskEntity) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onStartFocus: () -> Unit
) {
    val zone = remember { ZoneId.systemDefault() }
    val ep = selectedDate.toEpochDay()
    val isFuture = selectedDate.isAfter(today)
    val isToday = selectedDate == today
    val dateTitle = when {
        isToday -> "Today • ${selectedDate.format(DateTimeFormatter.ofPattern("MMM d"))}"
        selectedDate == today.plusDays(1) -> "Tomorrow • ${selectedDate.format(DateTimeFormatter.ofPattern("MMM d"))}"
        selectedDate == today.minusDays(1) -> "Yesterday • ${selectedDate.format(DateTimeFormatter.ofPattern("MMM d"))}"
        else -> selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy"))
    }

    val daySessions = remember(sessions, ep) {
        sessions.filter {
            Instant.ofEpochMilli(it.startTimeMs).atZone(zone).toLocalDate().toEpochDay() == ep
        }
    }
    val dayFocusSec = remember(daySessions, isToday, liveWorkSec) {
        daySessions.sumOf { it.actualDurationSec } + if (isToday) liveWorkSec else 0
    }
    val goalMin = dailyGoalMinutes.coerceAtLeast(1)
    val estimatedTaskMin = remember(tasksForDay) { tasksForDay.sumOf { it.estimatedMinutes } }
    val pct = if (isFuture) {
        ((estimatedTaskMin * 100) / goalMin).coerceAtLeast(0)
    } else {
        ((dayFocusSec * 100) / (goalMin * 60)).coerceAtLeast(0)
    }
    val ringProgress = (pct / 100f).coerceIn(0f, 1f)
    val isClosed = !isFuture && pct >= 100

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Daily Completion Ring summary card
        TelemetryCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (isClosed) FocusColors.AccentPrimary.copy(alpha = 0.6f) else FocusColors.BorderHairline
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TelemetryRingGauge(
                    progress = ringProgress,
                    size = 92.dp,
                    strokeWidth = 9.dp,
                    accentColor = if (isFuture) FocusColors.AccentWarning else FocusColors.AccentPrimary,
                    breathing = isClosed
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (isClosed) {
                            Icon(Icons.Rounded.Check, null, tint = FocusColors.AccentPrimary, modifier = Modifier.size(20.dp))
                        }
                        Text(
                            text = "${pct}%",
                            style = MaterialTheme.typography.titleMedium.tabular().copy(fontWeight = FontWeight.Bold),
                            color = if (isFuture) FocusColors.AccentWarning else FocusColors.AccentPrimary
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(dateTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Spacer(Modifier.height(4.dp))
                    if (isFuture) {
                        Text(
                            text = if (estimatedTaskMin > 0) {
                                "${formatMinutesCompact(estimatedTaskMin)} planned of ${formatMinutesCompact(goalMin)} goal"
                            } else {
                                "No study time estimated yet"
                            },
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            color = FocusColors.TextSecondary
                        )
                    } else {
                        val overflow = pct > 100
                        Text(
                            text = "${formatFocusCompact(dayFocusSec)} / ${formatMinutesCompact(goalMin)}",
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            color = if (isClosed) FocusColors.AccentPrimary else FocusColors.TextPrimary
                        )
                        Text(
                            text = when {
                                overflow -> "Goal crushed! +${pct - 100}% overflow"
                                isClosed -> "Ring closed • Daily goal hit"
                                dayFocusSec > 0 -> "Partial progress • Keep going"
                                else -> "No focus logged yet"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isClosed) FocusColors.AccentPrimary else FocusColors.TextMuted
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onAddTaskClick,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(FocusRadii.Pill)
                ) {
                    Icon(Icons.Rounded.Add, null, tint = FocusColors.AccentPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Task", color = FocusColors.AccentPrimary)
                }
                if (isToday) {
                    OutlinedButton(
                        onClick = onStartFocus,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(FocusRadii.Pill)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = FocusColors.TextPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Start Focus", color = FocusColors.TextPrimary)
                    }
                }
            }
        }

        // Planned tasks for selected day
        if (tasksForDay.isNotEmpty() || isFuture) {
            Text(
                text = if (isFuture) "Planned Tasks (${tasksForDay.size})" else "Tasks (${tasksForDay.count { it.completed }}/${tasksForDay.size})",
                style = MaterialTheme.typography.titleMedium
            )
            if (tasksForDay.isEmpty()) {
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No tasks scheduled yet. Tap + Add Task to plan this day.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FocusColors.TextSecondary
                    )
                }
            } else {
                tasksForDay.forEach { task ->
                    PlannedTaskRow(
                        task = task,
                        onToggle = { onToggleTask(task) },
                        onDelete = { onDeleteTask(task.id) }
                    )
                }
            }
        }

        // Logged focus sessions for past / today
        if (!isFuture) {
            Text("Focus Sessions (${daySessions.size})", style = MaterialTheme.typography.titleMedium)
            if (daySessions.isEmpty()) {
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No sessions logged on this date.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FocusColors.TextSecondary
                    )
                }
            } else {
                daySessions.forEach { s ->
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
                        DateTimeFormatter.ofPattern("HH:mm")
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
                            IconButton(onClick = { onDeleteSession(s.id) }) {
                                Icon(Icons.Rounded.Delete, "Delete session", tint = FocusColors.TextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlannedTaskRow(
    task: PlannedTaskEntity,
    onToggle: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    TelemetryCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (task.completed) FocusColors.AccentPrimary.copy(alpha = 0.45f) else FocusColors.BorderHairline,
        onClick = onToggle
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (task.completed) FocusColors.AccentPrimary else Color.Transparent)
                    .border(
                        width = if (task.completed) 0.dp else 1.5.dp,
                        color = if (task.completed) FocusColors.AccentPrimary else FocusColors.TextMuted,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (task.completed) {
                    Icon(Icons.Rounded.Check, null, tint = FocusColors.CtaWhiteContent, modifier = Modifier.size(14.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (task.completed) FocusColors.TextMuted else FocusColors.TextPrimary
                )
                val meta = buildList {
                    if (task.subject.isNotBlank()) add(task.subject)
                    if (task.estimatedMinutes > 0) add(formatMinutesCompact(task.estimatedMinutes))
                }.joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(meta, style = MaterialTheme.typography.labelSmall.tabular(), color = FocusColors.AccentWarning)
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, "Delete task", tint = FocusColors.TextMuted, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickAddTaskDialog(
    targetDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (title: String, subject: String, estimatedMinutes: Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var estimatedMin by remember { mutableIntStateOf(50) }
    val subjects = listOf("Physics", "Chemistry", "Math", "Biology", "Coding", "Exam")
    val estimates = listOf(0 to "None", 25 to "25m", 50 to "50m", 60 to "1h", 120 to "2h")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(shape)
                .background(Color(0xFF111512))
                .border(1.dp, FocusColors.BorderHairline, shape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Plan Task • ${targetDate.format(DateTimeFormatter.ofPattern("EEE, MMM d"))}",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            RegainInputField(
                value = title,
                onValueChange = { title = it },
                placeholder = "e.g. Finish Physics Ch. 4 problems",
                modifier = Modifier.fillMaxWidth()
            )
            Text("Subject / Tag (optional)", style = MaterialTheme.typography.labelSmall, color = FocusColors.TextSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                subjects.forEach { s ->
                    RegainPillChip(
                        text = s,
                        selected = subject.equals(s, ignoreCase = true),
                        onClick = { subject = if (subject.equals(s, ignoreCase = true)) "" else s },
                        accentColor = FocusColors.AccentWarning,
                        textStyle = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Text("Estimated Focus Time", style = MaterialTheme.typography.labelSmall, color = FocusColors.TextSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                estimates.forEach { (mins, label) ->
                    RegainPillChip(
                        text = label,
                        selected = estimatedMin == mins,
                        onClick = { estimatedMin = mins },
                        textStyle = MaterialTheme.typography.labelSmall.tabular()
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            TelemetryPillButton(
                text = "Add to Calendar",
                enabled = title.trim().isNotEmpty(),
                onClick = { onSave(title.trim(), subject.trim(), estimatedMin) }
            )
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel", color = FocusColors.TextSecondary)
            }
        }
    }
}
