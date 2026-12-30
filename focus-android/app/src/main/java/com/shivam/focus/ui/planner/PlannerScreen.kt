package com.shivam.focus.ui.planner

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shivam.focus.FocusApplication
import com.shivam.focus.data.db.FocusRoutineEntity
import com.shivam.focus.domain.RoutineValidationResult
import com.shivam.focus.engine.InstalledAppItem
import com.shivam.focus.engine.UsageStatsHelper
import com.shivam.focus.service.ActiveRoutineHolder
import com.shivam.focus.ui.blocks.SettingToggleRow
import com.shivam.focus.ui.components.AmbientTopAura
import com.shivam.focus.ui.components.RegainInputField
import com.shivam.focus.ui.components.RegainPillChip
import com.shivam.focus.ui.components.RegainSwitch
import com.shivam.focus.ui.components.TelemetryCard
import com.shivam.focus.ui.components.TelemetryPillButton
import com.shivam.focus.ui.theme.FocusColors
import com.shivam.focus.ui.theme.FocusRadii
import com.shivam.focus.ui.theme.LocalCanvasColor
import com.shivam.focus.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerScreen() {
    val context = LocalContext.current
    val repo = remember { FocusApplication.instance.container.repository }
    val scope = rememberCoroutineScope()
    val routines by repo.routines.collectAsStateWithLifecycle(initialValue = emptyList())
    val crossRefs by repo.routineAppCrossRefs.collectAsStateWithLifecycle(initialValue = emptyList())
    val manualActiveId by ActiveRoutineHolder.manualOverrideRoutineId.collectAsStateWithLifecycle()

    var editingRoutine by remember { mutableStateOf<FocusRoutineEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var errorBanner by remember { mutableStateOf<String?>(null) }

    var installedApps by remember { mutableStateOf<List<InstalledAppItem>>(emptyList()) }
    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) { UsageStatsHelper.getLaunchableApps(context) }
    }
    val canvas = LocalCanvasColor.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvas)
    ) {
        AmbientTopAura()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Planner", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold))
                IconButton(
                    onClick = {
                        editingRoutine = FocusRoutineEntity(
                            name = "Deep Study",
                            startMinuteOfDay = 18 * 60,
                            endMinuteOfDay = 21 * 60,
                            daysOfWeekMask = 0b0011111
                        )
                        errorBanner = null
                        showEditor = true
                    }
                ) {
                    Icon(Icons.Rounded.Add, "New Routine", tint = FocusColors.AccentPrimary)
                }
            }

            if (!errorBanner.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                TelemetryCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = FocusColors.StateBlocked.copy(alpha = 0.6f)
                ) {
                    Text(errorBanner!!, style = MaterialTheme.typography.bodyMedium, color = FocusColors.StateBlocked)
                }
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (routines.isEmpty()) {
                    item {
                        TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                            Text("No routines yet", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Schedule automatic study blocks with modern time pickers.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = FocusColors.TextSecondary
                            )
                            Spacer(Modifier.height(12.dp))
                            TelemetryPillButton(
                                text = "Add Routine",
                                onClick = {
                                    editingRoutine = FocusRoutineEntity(
                                        name = "Night Study",
                                        startMinuteOfDay = 20 * 60,
                                        endMinuteOfDay = 22 * 60,
                                        daysOfWeekMask = 0b1111111
                                    )
                                    showEditor = true
                                }
                            )
                        }
                    }
                }
                items(routines, key = { it.id }) { routine ->
                    val assignedCount = crossRefs.count { it.routineId == routine.id }
                    val isManuallyActive = manualActiveId == routine.id
                    TelemetryCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (isManuallyActive) FocusColors.AccentPrimary else FocusColors.BorderHairline,
                        onClick = {
                            editingRoutine = routine
                            errorBanner = null
                            showEditor = true
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(routine.name, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "${formatMinute(routine.startMinuteOfDay)} – ${formatMinute(routine.endMinuteOfDay)} (${formatDuration(routine.startMinuteOfDay, routine.endMinuteOfDay)}) • ${formatDaysMask(routine.daysOfWeekMask)}",
                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                    color = FocusColors.AccentPrimary
                                )
                            }
                            RegainSwitch(
                                checked = routine.enabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        when (val res = repo.toggleRoutineEnabled(routine, enabled)) {
                                            is RoutineValidationResult.Invalid -> errorBanner = res.reason
                                            RoutineValidationResult.Valid -> errorBanner = null
                                        }
                                    }
                                }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        val tags = buildList {
                            if (assignedCount > 0) add("$assignedCount apps")
                            if (routine.strictMode) add("Strict")
                            if (routine.zenMode) add("Zen")
                            if (routine.youtubeStudyMode) add("YT Study")
                            if (routine.blockWebsites) add("Web")
                        }
                        if (tags.isNotEmpty()) {
                            Text(tags.joinToString(" · "), style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.height(8.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    ActiveRoutineHolder.setActive(if (isManuallyActive) null else routine.id)
                                },
                                shape = RoundedCornerShape(FocusRadii.Pill)
                            ) {
                                Text(
                                    text = if (isManuallyActive) "Stop" else "Start Now",
                                    color = if (isManuallyActive) FocusColors.AccentWarning else FocusColors.AccentPrimary
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        editingRoutine = routine
                                        errorBanner = null
                                        showEditor = true
                                    }
                                ) {
                                    Icon(Icons.Rounded.Edit, "Edit", tint = FocusColors.TextSecondary)
                                }
                                IconButton(onClick = { scope.launch { repo.deleteRoutine(routine.id) } }) {
                                    Icon(Icons.Rounded.Delete, "Delete", tint = FocusColors.TextMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor && editingRoutine != null) {
        val initialApps = remember(editingRoutine!!.id, crossRefs) {
            crossRefs.filter { it.routineId == editingRoutine!!.id }.map { it.packageName }.toSet()
        }
        RoutineEditorDialog(
            initial = editingRoutine!!,
            initialSelectedApps = initialApps,
            installedApps = installedApps,
            errorText = errorBanner,
            onDismiss = { showEditor = false },
            onSave = { updated, selectedPkgs ->
                scope.launch {
                    when (val res = repo.saveRoutine(updated, selectedPkgs.toList())) {
                        is RoutineValidationResult.Invalid -> errorBanner = res.reason
                        RoutineValidationResult.Valid -> {
                            errorBanner = null
                            showEditor = false
                        }
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun RoutineEditorDialog(
    initial: FocusRoutineEntity,
    initialSelectedApps: Set<String>,
    installedApps: List<InstalledAppItem>,
    errorText: String?,
    onDismiss: () -> Unit,
    onSave: (FocusRoutineEntity, Set<String>) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var startMin by remember { mutableIntStateOf(initial.startMinuteOfDay) }
    var endMin by remember { mutableIntStateOf(initial.endMinuteOfDay) }
    var mask by remember { mutableIntStateOf(initial.daysOfWeekMask) }
    var alarmEnabled by remember { mutableStateOf(initial.alarmEnabled) }
    var strictMode by remember { mutableStateOf(initial.strictMode) }
    var zenMode by remember { mutableStateOf(initial.zenMode) }
    var blockShorts by remember { mutableStateOf(initial.blockShorts) }
    var ytStudy by remember { mutableStateOf(initial.youtubeStudyMode) }
    var blockWeb by remember { mutableStateOf(initial.blockWebsites) }
    var blockNotifs by remember { mutableStateOf(initial.blockNotifications) }
    var selectedPkgs by remember { mutableStateOf(initialSelectedApps) }
    var appSearch by remember { mutableStateOf("") }

    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    val visibleApps = remember(installedApps, appSearch) {
        if (appSearch.isBlank()) installedApps else installedApps.filter {
            it.appName.contains(appSearch, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val sheetShape = RoundedCornerShape(28.dp)
        val rimBorder = Brush.verticalGradient(listOf(Color(0x2BFFFFFF), Color(0x0AFFFFFF)))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .clip(sheetShape)
                .background(Color(0xFF111512))
                .border(1.dp, rimBorder, sheetShape)
                .padding(20.dp)
        ) {
            Text(
                text = if (initial.id == 0L) "New Routine" else "Edit Routine",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!errorText.isNullOrBlank()) {
                    Text(errorText, color = FocusColors.StateBlocked, style = MaterialTheme.typography.bodyMedium)
                }
                RegainInputField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "Routine name (e.g. Deep Study)",
                    modifier = Modifier.fillMaxWidth()
                )

                // Modern tappable Start / End time cards opening Material 3 TimePicker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TimePickerCard(
                        label = "Start Time",
                        timeText = formatMinute(startMin),
                        onClick = { showStartPicker = true },
                        modifier = Modifier.weight(1f)
                    )
                    TimePickerCard(
                        label = "End Time",
                        timeText = formatMinute(endMin),
                        onClick = { showEndPicker = true },
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "Duration: ${formatDuration(startMin, endMin)}",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = FocusColors.AccentPrimary
                )

                // Day presets + individual day toggles
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RegainPillChip("Daily", mask == 0b1111111, { mask = 0b1111111 }, textStyle = MaterialTheme.typography.labelSmall)
                    RegainPillChip("Weekdays", mask == 0b0011111, { mask = 0b0011111 }, textStyle = MaterialTheme.typography.labelSmall)
                    RegainPillChip("Weekends", mask == 0b1100000, { mask = 0b1100000 }, textStyle = MaterialTheme.typography.labelSmall)
                }
                val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    dayLabels.forEachIndexed { bit, lbl ->
                        val active = (mask and (1 shl bit)) != 0
                        RegainPillChip(
                            text = lbl,
                            selected = active,
                            onClick = { mask = mask xor (1 shl bit) },
                            textStyle = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                SettingToggleRow("Alarm", null, alarmEnabled) { alarmEnabled = it }
                SettingToggleRow("Strict Lock", null, strictMode) { strictMode = it }
                SettingToggleRow("Zen Mode", null, zenMode) { zenMode = it }
                SettingToggleRow("Block Shorts & Reels", null, blockShorts) { blockShorts = it }
                SettingToggleRow("YouTube Study Mode", null, ytStudy) { ytStudy = it }
                SettingToggleRow("Website Study Mode", null, blockWeb) { blockWeb = it }
                SettingToggleRow("Silence Notifications", null, blockNotifs) { blockNotifs = it }

                Text("Blocked Apps (${selectedPkgs.size} selected)", style = MaterialTheme.typography.labelSmall)
                RegainInputField(
                    value = appSearch,
                    onValueChange = { appSearch = it },
                    placeholder = "Filter apps...",
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    visibleApps.take(40).forEach { app ->
                        val sel = selectedPkgs.contains(app.packageName)
                        RegainPillChip(
                            text = app.appName,
                            selected = sel,
                            onClick = {
                                selectedPkgs = if (sel) selectedPkgs - app.packageName else selectedPkgs + app.packageName
                            },
                            textStyle = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            TelemetryPillButton(
                text = if (initial.id == 0L) "Create Routine" else "Save Changes",
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            startMinuteOfDay = startMin,
                            endMinuteOfDay = endMin,
                            daysOfWeekMask = mask,
                            alarmEnabled = alarmEnabled,
                            strictMode = strictMode,
                            zenMode = zenMode,
                            blockShorts = blockShorts,
                            youtubeStudyMode = ytStudy,
                            blockWebsites = blockWeb,
                            blockNotifications = blockNotifs
                        ),
                        selectedPkgs
                    )
                }
            )
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel", color = FocusColors.TextSecondary)
            }
        }
    }

    if (showStartPicker) {
        NativeTimePickerModal(
            title = "Select Start Time",
            initialMinuteOfDay = startMin,
            onDismiss = { showStartPicker = false },
            onConfirm = { newMin ->
                startMin = newMin
                showStartPicker = false
            }
        )
    }
    if (showEndPicker) {
        NativeTimePickerModal(
            title = "Select End Time",
            initialMinuteOfDay = endMin,
            onDismiss = { showEndPicker = false },
            onConfirm = { newMin ->
                endMin = newMin
                showEndPicker = false
            }
        )
    }
}

@Composable
private fun TimePickerCard(
    label: String,
    timeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0C0F0D))
            .border(0.85.dp, FocusColors.AccentPrimary.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = FocusColors.TextMuted)
            Spacer(Modifier.height(2.dp))
            Text(timeText, style = MaterialTheme.typography.titleLarge.tabular(), color = FocusColors.AccentPrimary)
        }
        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = FocusColors.AccentPrimary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NativeTimePickerModal(
    title: String,
    initialMinuteOfDay: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = (initialMinuteOfDay / 60).coerceIn(0, 23),
        initialMinute = (initialMinuteOfDay % 60).coerceIn(0, 59),
        is24Hour = true
    )
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(shape)
                .background(Color(0xFF131814))
                .border(1.dp, FocusColors.BorderHairline, shape)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = FocusColors.TextPrimary)
            Spacer(Modifier.height(16.dp))
            TimePicker(
                state = state,
                colors = TimePickerDefaults.colors(
                    clockDialColor = Color(0xFF0C0F0D),
                    selectorColor = FocusColors.AccentPrimary,
                    containerColor = Color(0xFF131814),
                    timeSelectorSelectedContainerColor = FocusColors.AccentPrimaryDim,
                    timeSelectorUnselectedContainerColor = Color(0xFF0C0F0D),
                    timeSelectorSelectedContentColor = FocusColors.AccentPrimary,
                    timeSelectorUnselectedContentColor = FocusColors.TextPrimary,
                    clockDialSelectedContentColor = FocusColors.CtaWhiteContent,
                    clockDialUnselectedContentColor = FocusColors.TextSecondary
                )
            )
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(FocusRadii.Pill)
                ) {
                    Text("Cancel", color = FocusColors.TextSecondary)
                }
                TelemetryPillButton(
                    text = "Set Time",
                    onClick = { onConfirm(state.hour * 60 + state.minute) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun formatMinute(minOfDay: Int): String {
    val normalized = ((minOfDay % 1440) + 1440) % 1440
    val h = normalized / 60
    val m = normalized % 60
    return "%02d:%02d".format(h, m)
}

private fun formatDuration(startMin: Int, endMin: Int): String {
    val diff = if (endMin > startMin) endMin - startMin else (1440 - startMin) + endMin
    val h = diff / 60
    val m = diff % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

private fun formatDaysMask(mask: Int): String {
    if (mask == 0b1111111) return "Daily"
    if (mask == 0b0011111) return "Mon–Fri"
    if (mask == 0b1100000) return "Weekends"
    val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    return names.filterIndexed { bit, _ -> (mask and (1 shl bit)) != 0 }.joinToString(", ")
}
