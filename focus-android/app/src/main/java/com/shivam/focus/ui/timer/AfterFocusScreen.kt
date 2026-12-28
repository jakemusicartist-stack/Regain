package com.shivam.focus.ui.timer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shivam.focus.FocusApplication
import com.shivam.focus.ui.components.AuroraFocusBackdrop
import com.shivam.focus.ui.components.CompanionMood
import com.shivam.focus.ui.components.FocusCompanionAvatar
import com.shivam.focus.ui.components.RegainInputField
import com.shivam.focus.ui.components.TelemetryPillButton
import com.shivam.focus.ui.theme.FocusColors
import com.shivam.focus.ui.theme.LocalCanvasColor
import com.shivam.focus.ui.theme.tabular
import kotlinx.coroutines.launch

@Composable
fun AfterFocusScreen(
    sessionId: Long,
    aborted: Boolean,
    durationSec: Int,
    onDone: () -> Unit
) {
    val repo = remember { FocusApplication.instance.container.repository }
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }

    val canvas = LocalCanvasColor.current
    val credited = !aborted && durationSec >= 60
    val accent = when {
        aborted -> FocusColors.AccentWarning
        credited -> FocusColors.AccentPrimary
        else -> FocusColors.TextSecondary
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvas)
    ) {
        AuroraFocusBackdrop(accent = accent)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FocusCompanionAvatar(
                    mood = if (aborted) CompanionMood.HAPPY else CompanionMood.CHEERING,
                    size = 92.dp
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = when {
                        aborted -> "Session Ended Early"
                        credited -> "Session Completed"
                        else -> "Session Ended"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "%02d:%02d • %s".format(
                        durationSec / 60,
                        durationSec % 60,
                        when {
                            aborted && durationSec >= 60 -> "Counted in focused time • 0 streak credit"
                            aborted -> "Under 60s • 0 streak credit"
                            credited -> "Added to daily goal"
                            else -> "Under 60s"
                        }
                    ),
                    style = MaterialTheme.typography.bodyLarge.tabular(),
                    color = FocusColors.TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(24.dp))
                RegainInputField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = "Optional reflection note...",
                    singleLine = false,
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            TelemetryPillButton(
                text = "Done",
                onClick = {
                    scope.launch {
                        if (sessionId > 0L && note.isNotBlank()) {
                            repo.updateSessionNote(sessionId, note.trim())
                        }
                        onDone()
                    }
                }
            )
        }
    }
}
