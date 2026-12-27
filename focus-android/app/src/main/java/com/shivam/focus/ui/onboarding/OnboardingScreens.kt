package com.shivam.focus.ui.onboarding

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shivam.focus.FocusApplication
import com.shivam.focus.data.db.FocusRoutineEntity
import com.shivam.focus.engine.UsageStatsHelper
import com.shivam.focus.service.FocusAccessibilityService
import com.shivam.focus.ui.components.AmbientTopAura
import com.shivam.focus.ui.components.AnimatedFocusRadar
import com.shivam.focus.ui.components.CompanionMood
import com.shivam.focus.ui.components.CompanionSpeechBanner
import com.shivam.focus.ui.components.PhoneFeatureShowcase
import com.shivam.focus.ui.components.RegainInputField
import com.shivam.focus.ui.components.RegainPillChip
import com.shivam.focus.ui.components.TelemetryCard
import com.shivam.focus.ui.components.TelemetryPillButton
import com.shivam.focus.ui.components.TelemetrySelectableRow
import com.shivam.focus.ui.theme.FocusColors
import com.shivam.focus.ui.theme.FocusMotion
import com.shivam.focus.ui.theme.FocusRadii
import com.shivam.focus.ui.theme.LocalCanvasColor
import com.shivam.focus.ui.theme.tabular
import com.shivam.focus.widget.FocusGoalWidgetReceiver
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingFlowScreen(
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val repo = remember { FocusApplication.instance.container.repository }
    val scope = rememberCoroutineScope()

    var step by remember { mutableIntStateOf(0) }
    var targetLabel by remember { mutableStateOf("IIT JEE") }
    var customTarget by remember { mutableStateOf("") }
    var dailyGoalMinutes by remember { mutableIntStateOf(240) }
    var createStarterRoutine by remember { mutableStateOf(true) }

    var permRefreshTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permRefreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
                .safeDrawingPadding()
                .padding(horizontal = 22.dp, vertical = 18.dp)
        ) {
            if (step > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(4) { idx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx < step) FocusColors.AccentPrimary else FocusColors.SurfaceElevated
                                )
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
            }

            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    fadeIn(FocusMotion.standardTween()) togetherWith fadeOut(FocusMotion.microTween())
                },
                label = "onboardingStep"
            ) { currentStep ->
                when (currentStep) {
                    0 -> WelcomeRadarHero()
                    1 -> TargetAndGoalStep(
                        selectedTarget = targetLabel,
                        customTarget = customTarget,
                        dailyGoalMinutes = dailyGoalMinutes,
                        onTargetSelect = { targetLabel = it },
                        onCustomTargetChange = { customTarget = it },
                        onGoalSelect = { dailyGoalMinutes = it }
                    )
                    2 -> ShowcaseAndRoutineStep(
                        createRoutine = createStarterRoutine,
                        onToggle = { createStarterRoutine = it }
                    )
                    3 -> WidgetPinStep(context = context)
                    else -> PermissionsChecklistStep(
                        context = context,
                        targetLabel = if (targetLabel == "Custom" && customTarget.isNotBlank()) customTarget.trim() else targetLabel,
                        refreshTick = permRefreshTick
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            val finishAction: () -> Unit = {
                val chosenTarget = if (targetLabel == "Custom" && customTarget.isNotBlank()) {
                    customTarget.trim()
                } else {
                    targetLabel
                }
                scope.launch {
                    repo.updateSettings {
                        it.copy(
                            onboardingCompleted = true,
                            studyTargetLabel = chosenTarget,
                            dailyGoalMinutes = dailyGoalMinutes
                        )
                    }
                    if (createStarterRoutine) {
                        repo.saveRoutine(
                            FocusRoutineEntity(
                                name = "Night Study",
                                iconKey = "moon",
                                startMinuteOfDay = 20 * 60,
                                endMinuteOfDay = 22 * 60,
                                daysOfWeekMask = 0b1111111,
                                enabled = true,
                                alarmEnabled = true,
                                blockShorts = true,
                                blockNotifications = true
                            ),
                            emptyList()
                        )
                    }
                    onFinished()
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TelemetryPillButton(
                    text = when (step) {
                        0 -> "Get Started"
                        4 -> "Start Focusing"
                        else -> "Continue"
                    },
                    onClick = { if (step < 4) step++ else finishAction() }
                )
                if (step in 1..4) {
                    TextButton(
                        onClick = { if (step < 4) step++ else finishAction() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Skip", color = FocusColors.TextSecondary)
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "100% on-device • zero cloud tracking",
                        style = MaterialTheme.typography.bodySmall,
                        color = FocusColors.TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeRadarHero() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = FocusColors.AccentPrimary)) {
                    append("Block distractions")
                }
                append(" and\nstudy better with Regain")
            },
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center
        )

        AnimatedFocusRadar(size = 310.dp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TargetAndGoalStep(
    selectedTarget: String,
    customTarget: String,
    dailyGoalMinutes: Int,
    onTargetSelect: (String) -> Unit,
    onCustomTargetChange: (String) -> Unit,
    onGoalSelect: (Int) -> Unit
) {
    val targets = listOf("IIT JEE", "NEET", "UPSC", "Coding", "University", "Deep Work", "Custom")
    val goals = listOf(120 to "2 hr", 240 to "4 hr", 360 to "6 hr", 480 to "8 hr")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        CompanionSpeechBanner(
            mood = CompanionMood.STUDYING,
            message = buildAnnotatedString {
                append("What's your ")
                withStyle(SpanStyle(color = FocusColors.AccentPrimary)) { append("focus goal") }
                append("?")
            }
        )
        Spacer(Modifier.height(16.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            targets.forEach { target ->
                RegainPillChip(
                    text = target,
                    selected = target == selectedTarget,
                    onClick = { onTargetSelect(target) }
                )
            }
        }

        if (selectedTarget == "Custom") {
            Spacer(Modifier.height(12.dp))
            RegainInputField(
                value = customTarget,
                onValueChange = onCustomTargetChange,
                placeholder = "Custom focus goal",
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(22.dp))
        Text("Daily target", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            goals.forEach { (mins, label) ->
                TelemetrySelectableRow(
                    title = label,
                    selected = dailyGoalMinutes == mins,
                    onClick = { onGoalSelect(mins) }
                )
            }
        }
    }
}

@Composable
private fun ShowcaseAndRoutineStep(
    createRoutine: Boolean,
    onToggle: (Boolean) -> Unit
) {
    var slide by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3200L)
            slide = (slide + 1) % 2
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = buildAnnotatedString {
                    append(if (slide == 0) "Scrolling while studying?\n" else "Notifications distract you.\n")
                    withStyle(SpanStyle(color = FocusColors.AccentPrimary)) {
                        append(if (slide == 0) "Regain blocks Shorts & Reels" else "Regain batches them quietly")
                    }
                },
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            AnimatedContent(
                targetState = slide,
                transitionSpec = { fadeIn(FocusMotion.standardTween()) togetherWith fadeOut(FocusMotion.microTween()) },
                label = "phoneSlide"
            ) { s ->
                PhoneFeatureShowcase(slideIndex = s)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 1).forEach { i ->
                    Box(
                        modifier = Modifier
                            .size(width = if (slide == i) 22.dp else 8.dp, height = 8.dp)
                            .clip(CircleShape)
                            .background(if (slide == i) FocusColors.AccentPrimary else FocusColors.SurfaceElevated)
                            .clickable { slide = i }
                    )
                }
            }
        }

        TelemetrySelectableRow(
            title = "Night Study • 20:00 – 22:00",
            subtitle = "Shorts & notifications muted daily",
            selected = createRoutine,
            onClick = { onToggle(!createRoutine) },
            leading = {
                Icon(Icons.Rounded.Bedtime, null, tint = FocusColors.AccentWarning, modifier = Modifier.size(24.dp))
            }
        )
    }
}

@Composable
private fun WidgetPinStep(context: Context) {
    var pinnedRequested by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        PhoneFeatureShowcase(slideIndex = 2)

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Keep track of your goal\non your home screen",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            OutlinedButton(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        val awm = AppWidgetManager.getInstance(context)
                        val comp = ComponentName(context, FocusGoalWidgetReceiver::class.java)
                        if (awm.isRequestPinAppWidgetSupported) {
                            awm.requestPinAppWidget(comp, null, null)
                            pinnedRequested = true
                        }
                    }
                },
                shape = RoundedCornerShape(FocusRadii.Pill)
            ) {
                Text(
                    text = if (pinnedRequested) "Widget Prompt Sent" else "Add Goal Widget",
                    color = FocusColors.AccentPrimary
                )
            }
        }
    }
}

@Composable
private fun PermissionsChecklistStep(
    context: Context,
    targetLabel: String,
    refreshTick: Int
) {
    val usageGranted = remember(refreshTick) { UsageStatsHelper.hasUsageAccess(context) }
    val overlayGranted = remember(refreshTick) { Settings.canDrawOverlays(context) }
    val notifGranted = remember(refreshTick) {
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }
    val accessibilityGranted = remember(refreshTick) { isAccessibilityServiceEnabled(context) }
    val batteryIgnored = remember(refreshTick) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CompanionSpeechBanner(
            mood = CompanionMood.HAPPY,
            message = buildAnnotatedString {
                append("Ready to block distractions for ")
                withStyle(SpanStyle(color = FocusColors.AccentPrimary)) { append(targetLabel) }
                append(".")
            }
        )
        Spacer(Modifier.height(4.dp))

        PermissionTile("Usage Stats", usageGranted) {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        PermissionTile("Accessibility Guard", accessibilityGranted) {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        PermissionTile("Display Over Apps", overlayGranted) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        PermissionTile("Notification Batching", notifGranted) {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        PermissionTile("Battery Unrestricted", batteryIgnored) {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

@Composable
private fun PermissionTile(
    title: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    TelemetryCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (granted) FocusColors.AccentPrimary.copy(alpha = 0.45f) else FocusColors.BorderHairline,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(FocusRadii.Pill))
                    .background(if (granted) FocusColors.AccentPrimaryDim else FocusColors.SurfaceElevated)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = if (granted) "Active" else "Allow",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (granted) FocusColors.AccentPrimary else FocusColors.TextPrimary
                )
            }
        }
    }
}

fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ).orEmpty()
    val expectedShort = "${context.packageName}/.service.FocusAccessibilityService"
    val expectedFull = "${context.packageName}/${FocusAccessibilityService::class.java.name}"
    if (enabled.contains(expectedShort, ignoreCase = true) || enabled.contains(expectedFull, ignoreCase = true)) {
        return true
    }
    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return false
    return am.getEnabledAccessibilityServiceList(-1).any {
        it.resolveInfo.serviceInfo.packageName == context.packageName
    }
}
