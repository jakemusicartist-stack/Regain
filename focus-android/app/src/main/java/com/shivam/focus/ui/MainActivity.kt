package com.shivam.focus.ui

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shivam.focus.FocusApplication
import com.shivam.focus.ui.navigation.FocusNavHost
import com.shivam.focus.ui.theme.FocusTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val openTimer = intent?.getBooleanExtra(EXTRA_OPEN_TIMER, false) == true

        setContent {
            val repo = remember { FocusApplication.instance.container.repository }
            val loadedSettings by repo.settings.collectAsStateWithLifecycle(initialValue = null)
            val settings = loadedSettings

            FocusTheme(oledBlack = settings?.oledPitchBlack == true) {
                if (settings != null) {
                    FocusNavHost(
                        onboardingCompleted = settings.onboardingCompleted,
                        openTimerDirectly = openTimer
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_TIMER = "extra_open_timer"
    }
}
