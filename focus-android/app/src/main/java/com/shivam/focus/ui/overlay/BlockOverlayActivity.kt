package com.shivam.focus.ui.overlay

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shivam.focus.FocusApplication
import com.shivam.focus.engine.ActivePolicyCache
import com.shivam.focus.engine.BlockReason
import com.shivam.focus.engine.FeedbackEngine
import com.shivam.focus.service.ActiveRoutineHolder
import com.shivam.focus.service.FocusTimerService
import com.shivam.focus.service.FocusTimerStateHolder
import com.shivam.focus.ui.components.AuroraFocusBackdrop
import com.shivam.focus.ui.components.CompanionMood
import com.shivam.focus.ui.components.CompanionSpeechBanner
import com.shivam.focus.ui.components.EmergencyHoldButton
import com.shivam.focus.ui.components.RegainInputField
import com.shivam.focus.ui.components.TelemetryCard
import com.shivam.focus.ui.components.TelemetryPillButton
import androidx.compose.ui.text.AnnotatedString
import com.shivam.focus.ui.theme.FocusColors
import com.shivam.focus.ui.theme.FocusRadii
import com.shivam.focus.ui.theme.FocusTheme
import com.shivam.focus.ui.theme.tabular
import kotlinx.coroutines.launch
import java.util.Calendar

class BlockOverlayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        renderFromIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        renderFromIntent(intent)
    }

    private fun renderFromIntent(intent: Intent?) {
        val pkg = intent?.getStringExtra(EXTRA_PACKAGE).orEmpty()
        val reasonName = intent?.getStringExtra(EXTRA_REASON) ?: BlockReason.APP_FOCUS_BLOCK.name
        val reason = runCatching { BlockReason.valueOf(reasonName) }.getOrDefault(BlockReason.APP_FOCUS_BLOCK)
        val extraLabel = intent?.getStringExtra(EXTRA_LABEL).orEmpty()
        val channelCandidate = intent?.getStringExtra(EXTRA_CHANNEL_CANDIDATE).orEmpty()

        val appLabel = runCatching {
            if (pkg.isNotBlank()) {
                val ai = packageManager.getApplicationInfo(pkg, 0)
                packageManager.getApplicationLabel(ai).toString()
            } else "Blocked Surface"
        }.getOrDefault(pkg.ifBlank { "Distracting App" })

        val repo = FocusApplication.instance.container.repository
        FeedbackEngine.playBlockIntercept(this)

        setContent {
            FocusTheme(oledBlack = false) {
                BlockOverlayContent(
                    packageName = pkg,
                    appLabel = appLabel,
                    reason = reason,
                    extraLabel = extraLabel,
                    channelCandidate = channelCandidate,
                    loadCoachPrompt = {
                        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                        repo.getCoachPrompt(reason.name.lowercase(), 25, hour)
                    },
                    onReturnToFocus = {
                        startActivity(
                            Intent(Intent.ACTION_MAIN).apply {
                                addCategory(Intent.CATEGORY_HOME)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                        )
                        finish()
                    },
                    onEmergencyPass = {
                        val granted = repo.grantEmergencyPass(pkg, 5)
                        if (granted) {
                            ActivePolicyCache.grantLocalEmergencyPass(pkg, System.currentTimeMillis() + 5 * 60_000L)
                            finish()
                        }
                        granted
                    },
                    onAddStudyChannel = { channel ->
                        repo.addAllowedYouTubeChannel(channel)
                        finish()
                    },
                    onEmergencyHoldExit = {
                        ActiveRoutineHolder.setActive(null)
                        if (FocusTimerStateHolder.state.value.isRunning) {
                            startService(
                                Intent(this, FocusTimerService::class.java).apply {
                                    action = FocusTimerService.ACTION_EMERGENCY_ABORT
                                }
                            )
                        }
                        ActivePolicyCache.grantLocalEmergencyPass(pkg, System.currentTimeMillis() + 5 * 60_000L)
                        finish()
                    }
                )
            }
        }
    }

    companion object {
        const val EXTRA_PACKAGE = "extra_package"
        const val EXTRA_REASON = "extra_reason"
        const val EXTRA_LABEL = "extra_label"
        const val EXTRA_CHANNEL_CANDIDATE = "extra_channel_candidate"
    }
}

@Composable
private fun BlockOverlayContent(
    packageName: String,
    appLabel: String,
    reason: BlockReason,
    extraLabel: String,
    channelCandidate: String,
    loadCoachPrompt: suspend () -> String,
    onReturnToFocus: () -> Unit,
    onEmergencyPass: suspend () -> Boolean,
    onAddStudyChannel: suspend (String) -> Unit,
    onEmergencyHoldExit: () -> Unit
) {
    val snapshot = ActivePolicyCache.snapshot
    val isStrictSocial = reason == BlockReason.SOCIAL_MEDIA_STRICT_BLOCK
    val strict = snapshot.effectiveStrictMode || reason == BlockReason.UNINSTALL_PROTECTION || isStrictSocial
    val scope = rememberCoroutineScope()
    var coachPrompt by remember { mutableStateOf("Protect your attention block. Return to what matters right now.") }
    var passMessage by remember { mutableStateOf<String?>(null) }
    var showChannelGate by remember { mutableStateOf(false) }
    var channelNameInput by remember(channelCandidate) { mutableStateOf(channelCandidate) }
    var confirmPhrase by remember { mutableStateOf("") }

    LaunchedEffect(reason, packageName) {
        coachPrompt = runCatching { loadCoachPrompt() }
            .getOrDefault("Protect your attention block. Return to what matters right now.")
    }

    val accent = if (strict) FocusColors.AccentWarning else FocusColors.StateBlocked
    val headline = when (reason) {
        BlockReason.SOCIAL_MEDIA_STRICT_BLOCK -> "Social Media Strictly Blocked"
        BlockReason.SHORTS_OR_REELS -> "Short-Form Feed Intercepted"
        BlockReason.YOUTUBE_DISTRACTION -> "Outside Study Channels"
        BlockReason.YOUTUBE_HOMEPAGE -> "YouTube Home Hidden"
        BlockReason.ADULT_WEBSITE -> "Adult Content Blocked"
        BlockReason.BLOCKED_WEBSITE -> "Site Blocked"
        BlockReason.BROWSER_STUDY_ALLOWLIST -> "Non-Study Domain Blocked"
        BlockReason.UNSUPPORTED_BROWSER -> "Unsupported Browser Guard"
        BlockReason.SPLIT_SCREEN_FLOATING -> "Multi-Window Bypass Blocked"
        BlockReason.UNINSTALL_PROTECTION -> "Uninstall Protection Active"
        BlockReason.DAILY_LIMIT_EXCEEDED -> "Daily App Budget Reached"
        else -> "$appLabel Paused"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FocusColors.BgCanvas)
            .safeDrawingPadding()
            .padding(20.dp)
    ) {
        AuroraFocusBackdrop(accent = accent)
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (strict) "STRICT TELEMETRY LOCK" else "REGAIN GUARD INTERCEPT",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
                if (extraLabel.isNotBlank()) {
                    Text(
                        text = extraLabel.take(28),
                        style = MaterialTheme.typography.bodySmall,
                        color = FocusColors.TextMuted
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f))
                        .border(1.dp, accent.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (reason) {
                            BlockReason.UNINSTALL_PROTECTION -> Icons.Rounded.Lock
                            BlockReason.YOUTUBE_DISTRACTION, BlockReason.YOUTUBE_HOMEPAGE -> Icons.Rounded.School
                            BlockReason.APP_FOCUS_BLOCK -> Icons.Rounded.Shield
                            else -> Icons.Rounded.Block
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(Modifier.height(20.dp))

                Text(
                    text = headline,
                    style = MaterialTheme.typography.headlineMedium,
                    color = FocusColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = appLabel,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = FocusColors.TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(20.dp))

                CompanionSpeechBanner(
                    mood = CompanionMood.STUDYING,
                    message = AnnotatedString(coachPrompt)
                )

                if (reason == BlockReason.YOUTUBE_DISTRACTION) {
                    Spacer(Modifier.height(12.dp))
                    if (!showChannelGate) {
                        OutlinedButton(
                            onClick = { showChannelGate = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(FocusRadii.Pill)
                        ) {
                            Text("Add as Study Channel", color = FocusColors.AccentPrimary)
                        }
                    } else {
                        TelemetryCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = FocusColors.SurfaceElevated
                        ) {
                            Text(
                                text = "Type \"I am studying\" to allow this channel",
                                style = MaterialTheme.typography.titleSmall,
                                color = FocusColors.TextPrimary
                            )
                            Spacer(Modifier.height(8.dp))
                            RegainInputField(
                                value = channelNameInput,
                                onValueChange = { channelNameInput = it },
                                placeholder = "Channel name",
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            RegainInputField(
                                value = confirmPhrase,
                                onValueChange = { confirmPhrase = it },
                                placeholder = "Type: I am studying",
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(10.dp))
                            val canConfirm = channelNameInput.isNotBlank() &&
                                confirmPhrase.trim().equals("I am studying", ignoreCase = false)
                            TelemetryPillButton(
                                text = "Confirm Study Channel",
                                enabled = canConfirm,
                                onClick = {
                                    scope.launch { onAddStudyChannel(channelNameInput.trim()) }
                                }
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TelemetryPillButton(
                    text = "Return to Regain",
                    onClick = onReturnToFocus
                )

                if (isStrictSocial && !snapshot.effectiveStrictMode) {
                    Text(
                        text = "Social media apps are strictly blocked with zero bypass during active study sessions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FocusColors.AccentWarning,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (strict) {
                    Text(
                        text = "Strict Lock active. Holding 10s ends any running session as Aborted and forfeits today's streak credit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FocusColors.AccentWarning,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    EmergencyHoldButton(
                        label = "Hold 10s for Emergency Exit",
                        onCompleted = onEmergencyHoldExit
                    )
                } else if (reason != BlockReason.ADULT_WEBSITE && packageName.isNotBlank()) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                val granted = onEmergencyPass()
                                if (!granted) {
                                    passMessage = "Daily emergency passes exhausted."
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = passMessage ?: "Use 5-min Emergency Pass",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            color = FocusColors.TextSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
