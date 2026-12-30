package com.shivam.focus.ui.home

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shivam.focus.FocusApplication
import com.shivam.focus.data.db.FocusModeType
import com.shivam.focus.data.db.StreakStatus
import com.shivam.focus.data.prefs.FocusSettingsState
import com.shivam.focus.domain.StreakSummary
import com.shivam.focus.engine.DailyTelemetry
import com.shivam.focus.engine.UsageStatsHelper
import com.shivam.focus.service.FocusTimerStateHolder
import com.shivam.focus.ui.components.AmbientTopAura
import com.shivam.focus.ui.components.AppIconAvatar
import com.shivam.focus.ui.components.ChromeWebGlyph
import com.shivam.focus.ui.components.CompanionMood
import com.shivam.focus.ui.components.DistractionIconStack
import com.shivam.focus.ui.components.FocusCompanionAvatar
import com.shivam.focus.ui.components.InstagramGlyph
import com.shivam.focus.ui.components.RegainSwitch
import com.shivam.focus.ui.components.TelemetryCard
import com.shivam.focus.ui.components.TelemetryPillButton
import com.shivam.focus.ui.components.TelemetryRingGauge
import com.shivam.focus.ui.components.YouTubeGlyph
import com.shivam.focus.ui.components.YouTubeShortsGlyph
import com.shivam.focus.ui.theme.FocusColors
import com.shivam.focus.ui.theme.FocusMotion
import com.shivam.focus.ui.theme.FocusRadii
import com.shivam.focus.ui.theme.LocalCanvasColor
import com.shivam.focus.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    onOpenTimer: () -> Unit,
    onOpenBlocks: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val repo = remember { FocusApplication.instance.container.repository }
    val scope = rememberCoroutineScope()
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = FocusSettingsState())
    val sessions by repo.sessions.collectAsStateWithLifecycle(initialValue = emptyList())
    val plannedTasks by repo.plannedTasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val streakSummary by repo.streakSummary.collectAsStateWithLifecycle(
        initialValue = StreakSummary(0, 0, 2, 2, emptyList(), null)
    )
    val unreadNotifs by repo.unreadNotificationCount.collectAsStateWithLifecycle(initialValue = 0)
    val blockedApps by repo.blockedApps.collectAsStateWithLifecycle(initialValue = emptyList())
    val timerState by FocusTimerStateHolder.state.collectAsStateWithLifecycle()

    var todayTelemetry by remember { mutableStateOf(DailyTelemetry(0, 0, emptyList())) }
    var cardsEntered by remember { mutableStateOf(false) }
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
        cardsEntered = true
        todayTelemetry = withContext(Dispatchers.IO) { UsageStatsHelper.queryTodayTelemetry(context) }
    }
    val heroReveal by animateFloatAsState(
        targetValue = if (cardsEntered) 1f else 0f,
        animationSpec = tween(260, easing = FocusMotion.CrispBezier),
        label = "heroReveal"
    )
    val streakReveal by animateFloatAsState(
        targetValue = if (cardsEntered) 1f else 0f,
        animationSpec = tween(280, delayMillis = 55, easing = FocusMotion.CrispBezier),
        label = "streakReveal"
    )
    val shieldPulse by rememberInfiniteTransition(label = "shieldPulse").animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FocusMotion.Easing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shieldDotAlpha"
    )

    val canvas = LocalCanvasColor.current
    val liveWorkSec = if (timerState.isRunning) timerState.totalWorkElapsedSec else 0
    val todayEpochDay = remember { java.time.LocalDate.now().toEpochDay() }
    val recordedTodaySec = remember(sessions, todayEpochDay) {
        val counted = com.shivam.focus.domain.StreakCalculator.totalFocusedSecondsForDay(sessions, todayEpochDay)
        if (counted >= 60) {
            counted
        } else {
            val zone = java.time.ZoneId.systemDefault()
            sessions.filter {
                java.time.Instant.ofEpochMilli(it.startTimeMs).atZone(zone).toLocalDate().toEpochDay() == todayEpochDay
            }.sumOf { it.actualDurationSec }
        }
    }
    val todayFocusSec = maxOf(streakSummary.todayFocusedSeconds, recordedTodaySec) + liveWorkSec
    val todayFocusMin = todayFocusSec / 60
    val goalMin = settings.dailyGoalMinutes.coerceAtLeast(1)
    val progress = (todayFocusSec.toFloat() / (goalMin * 60f)).coerceIn(0f, 1f)
    val dayLabelsFallback = remember { listOf("M", "T", "W", "T", "F", "S", "S") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvas)
    ) {
        AmbientTopAura()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FocusCompanionAvatar(
                        mood = when {
                            timerState.isRunning -> CompanionMood.STUDYING
                            progress >= 1f -> CompanionMood.CHEERING
                            else -> CompanionMood.HAPPY
                        },
                        size = 40.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Regain", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold))
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(FocusRadii.Pill))
                            .background(FocusColors.SurfaceElevated)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = settings.studyTargetLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = FocusColors.AccentPrimary
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (unreadNotifs > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(FocusRadii.Pill))
                                .background(FocusColors.AccentWarningDim)
                                .clickable { onOpenBlocks() }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.NotificationsOff, null, tint = FocusColors.AccentWarning, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("$unreadNotifs", style = MaterialTheme.typography.labelSmall.tabular(), color = FocusColors.AccentWarning)
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, "Settings", tint = FocusColors.TextSecondary)
                    }
                }
            }

            // Hero Progress Ring + Brand Icon Stack + White CTA
            TelemetryCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(FocusMotion.smoothSpring())
                    .graphicsLayer {
                        alpha = heroReveal
                        translationY = (1f - heroReveal) * 24f
                    }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TelemetryRingGauge(
                        progress = progress,
                        size = 180.dp,
                        strokeWidth = 14.dp,
                        breathing = timerState.isRunning || progress >= 1f
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (progress >= 1f) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = "Goal hit",
                                    tint = FocusColors.AccentPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = formatFocusCompact(todayFocusSec),
                                style = MaterialTheme.typography.displayMedium.tabular(),
                                color = if (progress >= 1f) FocusColors.AccentPrimary else FocusColors.TextPrimary
                            )
                            Text(
                                text = if (progress >= 1f) "Goal hit • ${formatMinutesCompact(goalMin)}" else "of ${formatMinutesCompact(goalMin)}",
                                style = MaterialTheme.typography.bodyMedium.tabular(),
                                color = if (progress >= 1f) FocusColors.AccentPrimary else FocusColors.TextSecondary
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        val totalActive = todayFocusMin + todayTelemetry.totalScreenMinutes
                        val focusPct = if (totalActive > 0) (todayFocusMin * 100 / totalActive) else 0
                        QuickMetricPill("Screen Time", formatMinutesCompact(todayTelemetry.totalScreenMinutes))
                        QuickMetricPill("Focus Ratio", "$focusPct%")
                        QuickMetricPill("Unlocks", "${todayTelemetry.unlockCount}")
                        QuickMetricPill("Blocked", "${blockedApps.count { it.blockDuringFocus }} apps")
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(FocusRadii.Pill))
                            .background(FocusColors.SurfaceElevated)
                            .clickable { onOpenBlocks() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        DistractionIconStack(iconSize = 20.dp)
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(FocusColors.AccentPrimary.copy(alpha = shieldPulse))
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Shields armed",
                            style = MaterialTheme.typography.labelSmall,
                            color = FocusColors.TextSecondary
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    val liveCtaLabel = if (timerState.isRunning) {
                        val sec = if (timerState.mode == FocusModeType.STOPWATCH) timerState.elapsedSec else timerState.remainingSec
                        "Focusing • %02d:%02d".format(sec / 60, sec % 60)
                    } else {
                        "Start Focus"
                    }
                    TelemetryPillButton(
                        text = liveCtaLabel,
                        onClick = onOpenTimer,
                        leadingContent = {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(20.dp))
                        }
                    )
                }
            }

            // 7-Day Streak Row (always visible)
            TelemetryCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = streakReveal
                        translationY = (1f - streakReveal) * 28f
                    }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocalFireDepartment, null, tint = FocusColors.AccentWarning, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${streakSummary.currentStreak}d Streak", style = MaterialTheme.typography.titleMedium.tabular())
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(FocusRadii.Pill))
                            .background(FocusColors.SurfaceElevated)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.AcUnit, null, tint = FocusColors.AccentPrimary, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${streakSummary.freezesRemainingThisWeek}", style = MaterialTheme.typography.labelSmall.tabular(), color = FocusColors.TextPrimary)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (streakSummary.weekDays.isNotEmpty()) {
                        streakSummary.weekDays.forEach { day ->
                            val bg = when (day.status) {
                                StreakStatus.COMPLETED -> FocusColors.AccentPrimary
                                StreakStatus.FROZEN -> FocusColors.AccentWarning
                                else -> FocusColors.SurfaceElevated
                            }
                            StreakDayDot(label = day.label, bg = bg, isToday = day.isToday, status = day.status)
                        }
                    } else {
                        dayLabelsFallback.forEachIndexed { idx, lbl ->
                            StreakDayDot(label = lbl, bg = FocusColors.SurfaceElevated, isToday = idx == 6, status = StreakStatus.PENDING)
                        }
                    }
                }
            }

            val todayTasks = remember(plannedTasks, todayEpochDay) {
                plannedTasks.filter { it.epochDay == todayEpochDay }
            }
            if (todayTasks.isNotEmpty()) {
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Today's Tasks", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${todayTasks.count { it.completed }}/${todayTasks.size} done",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = FocusColors.AccentPrimary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    todayTasks.forEachIndexed { idx, task ->
                        com.shivam.focus.ui.insights.PlannedTaskRow(
                            task = task,
                            onToggle = { scope.launch { repo.togglePlannedTask(task) } }
                        )
                        if (idx < todayTasks.lastIndex) Spacer(Modifier.height(8.dp))
                    }
                }
            }

            // Instant Distraction Shields with recognizable Instagram / YouTube / Chrome icons
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Quick Shields", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "All Rules",
                        style = MaterialTheme.typography.labelSmall,
                        color = FocusColors.AccentPrimary,
                        modifier = Modifier.clickable { onOpenBlocks() }
                    )
                }
                Spacer(Modifier.height(10.dp))
                QuickShieldRow(
                    icon = { YouTubeShortsGlyph(28.dp) },
                    label = "YouTube Shorts",
                    checked = settings.blockYoutubeShorts,
                    onCheckedChange = { v -> scope.launch { repo.updateSettings { it.copy(blockYoutubeShorts = v) } } }
                )
                Spacer(Modifier.height(8.dp))
                QuickShieldRow(
                    icon = { InstagramGlyph(28.dp) },
                    label = "Instagram Reels",
                    checked = settings.blockInstagramReels,
                    onCheckedChange = { v -> scope.launch { repo.updateSettings { it.copy(blockInstagramReels = v) } } }
                )
                Spacer(Modifier.height(8.dp))
                QuickShieldRow(
                    icon = { YouTubeGlyph(28.dp) },
                    label = "YouTube Study Mode",
                    checked = settings.youtubeStudyMode,
                    onCheckedChange = { v -> scope.launch { repo.updateSettings { it.copy(youtubeStudyMode = v) } } }
                )
                Spacer(Modifier.height(8.dp))
                QuickShieldRow(
                    icon = { ChromeWebGlyph(28.dp) },
                    label = "Browser Study Mode",
                    checked = settings.browserStudyMode,
                    onCheckedChange = { v -> scope.launch { repo.updateSettings { it.copy(browserStudyMode = v) } } }
                )
            }

            val top = todayTelemetry.topApps.take(4)
            if (top.isNotEmpty()) {
                TelemetryCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenBlocks
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Most Used Today", style = MaterialTheme.typography.titleMedium)
                        Text("Limits", style = MaterialTheme.typography.labelSmall, color = FocusColors.AccentPrimary)
                    }
                    Spacer(Modifier.height(12.dp))
                    top.forEachIndexed { idx, app ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                AppIconAvatar(packageName = app.packageName, appName = app.appName, size = 34.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(app.appName, style = MaterialTheme.typography.bodyLarge)
                            }
                            Text(
                                text = formatMinutesCompact(app.foregroundMinutes),
                                style = MaterialTheme.typography.bodyLarge.tabular(),
                                color = FocusColors.TextSecondary
                            )
                        }
                        if (idx < top.lastIndex) Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakDayDot(
    label: String,
    bg: androidx.compose.ui.graphics.Color,
    isToday: Boolean,
    status: StreakStatus
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(bg)
            .then(
                if (isToday) Modifier.border(1.5.dp, FocusColors.AccentPrimary, CircleShape)
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        when (status) {
            StreakStatus.COMPLETED -> Icon(Icons.Rounded.Check, null, tint = FocusColors.CtaWhiteContent, modifier = Modifier.size(16.dp))
            StreakStatus.FROZEN -> Icon(Icons.Rounded.AcUnit, null, tint = FocusColors.CtaWhiteContent, modifier = Modifier.size(15.dp))
            else -> Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isToday) FocusColors.AccentPrimary else FocusColors.TextSecondary
            )
        }
    }
}

@Composable
private fun QuickShieldRow(
    icon: @Composable () -> Unit,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon()
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.titleMedium)
        }
        RegainSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun QuickMetricPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium.tabular(), color = FocusColors.TextPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = FocusColors.TextMuted)
    }
}

fun formatMinutesCompact(totalMinutes: Int): String {
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

fun formatFocusCompact(totalSeconds: Int): String {
    return if (totalSeconds in 1..59) {
        "${totalSeconds}s"
    } else {
        formatMinutesCompact(totalSeconds / 60)
    }
}
