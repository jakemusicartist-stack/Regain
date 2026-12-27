package com.shivam.focus.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.shivam.focus.FocusApplication
import com.shivam.focus.ui.MainActivity
import kotlinx.coroutines.flow.first

class FocusGoalWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = FocusApplication.instance.container.repository
        val settings = repo.settings.first()
        val summary = repo.streakSummary.first()
        val focusedMin = summary.todayFocusedSeconds / 60
        val goalMin = settings.dailyGoalMinutes.coerceAtLeast(1)
        val pct = ((focusedMin * 100) / goalMin).coerceIn(0, 100)

        provideContent {
            val launchTimer = Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_TIMER, true)
            }
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF121513))
                    .padding(14.dp)
                    .clickable(actionStartActivity(launchTimer)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "REGAIN GOAL",
                    style = TextStyle(color = ColorProvider(Color(0xFF5CE65C)), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    text = "${focusedMin}m / ${goalMin}m",
                    style = TextStyle(color = ColorProvider(Color(0xFFF8FAFC)), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(GlanceModifier.height(4.dp))
                Row(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                    Text(
                        text = "$pct% complete • Tap to Start",
                        style = TextStyle(color = ColorProvider(Color(0xFF94A3B8)), fontSize = 12.sp)
                    )
                }
            }
        }
    }
}

class FocusGoalWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FocusGoalWidget()
}
