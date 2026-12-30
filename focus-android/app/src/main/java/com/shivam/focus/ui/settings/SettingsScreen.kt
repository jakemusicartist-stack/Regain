package com.shivam.focus.ui.settings

import android.app.AlarmManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shivam.focus.FocusApplication
import com.shivam.focus.data.prefs.FocusSettingsState
import com.shivam.focus.engine.UsageStatsHelper
import com.shivam.focus.service.FocusDeviceAdminReceiver
import com.shivam.focus.service.StudyReminderScheduler
import com.shivam.focus.ui.blocks.SettingToggleRow
import com.shivam.focus.ui.components.AmbientTopAura
import com.shivam.focus.ui.components.RegainPillChip
import com.shivam.focus.ui.components.TelemetryCard
import com.shivam.focus.ui.onboarding.isAccessibilityServiceEnabled
import com.shivam.focus.ui.theme.FocusColors
import com.shivam.focus.ui.theme.LocalCanvasColor
import com.shivam.focus.ui.theme.tabular
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val repo = remember { FocusApplication.instance.container.repository }
    val scope = rememberCoroutineScope()
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = FocusSettingsState())
    var backupStatus by remember { mutableStateOf<String?>(null) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = runCatching {
                    val json = repo.exportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Open failed")
                }
                backupStatus = res.fold(
                    onSuccess = { "JSON exported" },
                    onFailure = { "Export error: ${it.message}" }
                )
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = runCatching {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Read failed")
                    repo.importBackupJson(raw).getOrThrow()
                }
                backupStatus = res.fold(
                    onSuccess = { "JSON restored" },
                    onFailure = { "Restore error: ${it.message}" }
                )
            }
        }
    }

    val exportDbLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupStatus = repo.exportSqliteToUri(uri).fold(
                    onSuccess = { "SQLite exported" },
                    onFailure = { "Export error: ${it.message}" }
                )
            }
        }
    }

    val importDbLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupStatus = repo.importSqliteFromUri(uri).fold(
                    onSuccess = { "SQLite restored" },
                    onFailure = { "Import error: ${it.message}" }
                )
            }
        }
    }

    val canvas = LocalCanvasColor.current
    var permRefreshTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permRefreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val dpm = remember(context) { context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager }
    val adminComp = remember(context) { ComponentName(context, FocusDeviceAdminReceiver::class.java) }

    val usageOk = remember(permRefreshTick) { UsageStatsHelper.hasUsageAccess(context) }
    val a11yOk = remember(permRefreshTick) { isAccessibilityServiceEnabled(context) }
    val overlayOk = remember(permRefreshTick) { Settings.canDrawOverlays(context) }
    val notifOk = remember(permRefreshTick) {
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }
    val alarmOk = remember(permRefreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
        } else true
    }
    val batteryOk = remember(permRefreshTick) {
        (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .isIgnoringBatteryOptimizations(context.packageName)
    }
    val adminOk = remember(permRefreshTick) { dpm.isAdminActive(adminComp) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvas)
    ) {
        AmbientTopAura()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = FocusColors.TextPrimary)
                }
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
            }

            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("Daily Goal • ${settings.dailyGoalMinutes / 60}h", style = MaterialTheme.typography.titleMedium.tabular())
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(120 to "2h", 240 to "4h", 360 to "6h", 480 to "8h").forEach { (mins, label) ->
                        RegainPillChip(
                            text = label,
                            selected = settings.dailyGoalMinutes == mins,
                            onClick = { scope.launch { repo.updateSettings { it.copy(dailyGoalMinutes = mins) } } }
                        )
                    }
                }
            }

            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                SettingToggleRow(
                    "Recurring Study Reminders",
                    "Nudges you with today's screen time wasted & top app",
                    settings.studyRemindersEnabled
                ) { enabled ->
                    scope.launch {
                        repo.updateSettings { it.copy(studyRemindersEnabled = enabled) }
                        StudyReminderScheduler.sync(context, enabled, settings.studyReminderIntervalMinutes)
                    }
                }
                if (settings.studyRemindersEnabled) {
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h").forEach { (mins, label) ->
                            RegainPillChip(
                                text = label,
                                selected = settings.studyReminderIntervalMinutes == mins,
                                onClick = {
                                    scope.launch {
                                        repo.updateSettings { it.copy(studyReminderIntervalMinutes = mins) }
                                        StudyReminderScheduler.sync(context, true, mins)
                                    }
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { StudyReminderScheduler.sendTestNow(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Send Test Reminder")
                    }
                }
            }

            if (!a11yOk) {
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Unlock Accessibility (Android 13+)",
                        style = MaterialTheme.typography.titleMedium,
                        color = FocusColors.AccentWarning
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "If Android says \"Restricted setting\":\n1. Tap Accessibility → Regain once.\n2. Open App Info → ⋮ (top right) → Allow restricted settings.\n3. Return and toggle Accessibility ON.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FocusColors.TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("App Info")
                        }
                        OutlinedButton(
                            onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Accessibility")
                        }
                    }
                }
            }

            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                SettingToggleRow("Pure Black Mode", null, settings.oledPitchBlack) {
                    scope.launch { repo.updateSettings { s -> s.copy(oledPitchBlack = it) } }
                }
                Spacer(Modifier.height(10.dp))
                SettingToggleRow("Sound Effects", "Crisp chimes for start, pause, complete & blocks", settings.soundEffectsEnabled) {
                    scope.launch {
                        repo.updateSettings { s -> s.copy(soundEffectsEnabled = it) }
                        com.shivam.focus.engine.FeedbackEngine.syncPrefs(it, settings.hapticsEnabled)
                        if (it) com.shivam.focus.engine.FeedbackEngine.playSessionStart(context)
                    }
                }
                Spacer(Modifier.height(10.dp))
                SettingToggleRow("Haptics", "Subtle tactile clicks & intercept pulses", settings.hapticsEnabled) {
                    scope.launch {
                        repo.updateSettings { s -> s.copy(hapticsEnabled = it) }
                        com.shivam.focus.engine.FeedbackEngine.syncPrefs(settings.soundEffectsEnabled, it)
                    }
                }
                Spacer(Modifier.height(10.dp))
                SettingToggleRow("Dynamic Streak Icon", null, settings.dynamicLauncherIcon) {
                    scope.launch { repo.updateSettings { s -> s.copy(dynamicLauncherIcon = it) } }
                }
                Spacer(Modifier.height(10.dp))
                SettingToggleRow("Floating Timer Chip", null, settings.floatingBubbleEnabled) {
                    scope.launch { repo.updateSettings { s -> s.copy(floatingBubbleEnabled = it) } }
                }
            }

            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("Permissions", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                DiagRow("Usage Access", usageOk) {
                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }
                DiagRow("Accessibility", a11yOk) {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                DiagRow("Overlay", overlayOk) {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                }
                DiagRow("Notifications", notifOk) {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
                DiagRow("Exact Alarms", alarmOk) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                    }
                }
                DiagRow("Battery", batteryOk) {
                    context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")))
                }
                DiagRow("Device Admin", adminOk) {
                    if (adminOk) {
                        runCatching { dpm.removeActiveAdmin(adminComp) }
                        permRefreshTick++
                    } else {
                        context.startActivity(
                            Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComp)
                                putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Prevents accidental uninstallation.")
                            }
                        )
                    }
                }
            }

            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("Background Survival (MIUI / One UI / ColorOS)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Enable Autostart, allow background pop-ups, set Battery to Unrestricted, and lock Regain in Recents.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FocusColors.TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:${context.packageName}")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open Regain App Info & Permissions", color = FocusColors.AccentPrimary)
                }
            }

            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("Local Backup", style = MaterialTheme.typography.titleMedium)
                if (!backupStatus.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(backupStatus!!, style = MaterialTheme.typography.bodyMedium, color = FocusColors.AccentPrimary)
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { exportJsonLauncher.launch("regain-backup.json") },
                        modifier = Modifier.weight(1f)
                    ) { Text("Export JSON") }
                    OutlinedButton(
                        onClick = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Import JSON") }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { exportDbLauncher.launch("regain_db.sqlite") },
                        modifier = Modifier.weight(1f)
                    ) { Text("Export DB") }
                    OutlinedButton(
                        onClick = { importDbLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Import DB") }
                }
            }

            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("About Developer", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Shivam Kumar",
                    style = MaterialTheme.typography.titleSmall,
                    color = FocusColors.TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Grade 11 student (2026) building useful, fast, distraction-free apps & tools that solve real everyday problems—late-night debugging, clean UI craft, and shipping offline-first Android software.",
                    style = MaterialTheme.typography.bodySmall,
                    color = FocusColors.TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://github.com/jakemusicartist-stack/")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "GitHub • github.com/jakemusicartist-stack",
                        color = FocusColors.AccentPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagRow(label: String, ok: Boolean, onFix: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(onClick = onFix) {
            Text(
                text = if (ok) "OK" else "Grant",
                color = if (ok) FocusColors.StateSuccess else FocusColors.AccentWarning
            )
        }
    }
}
