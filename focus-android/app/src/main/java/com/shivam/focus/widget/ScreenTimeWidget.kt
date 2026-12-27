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
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.shivam.focus.engine.UsageStatsHelper
import com.shivam.focus.ui.MainActivity

class ScreenTimeWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val telemetry = UsageStatsHelper.queryTodayTelemetry(context)
        val h = telemetry.totalScreenMinutes / 60
        val m = telemetry.totalScreenMinutes % 60
        val topLine = telemetry.topApps.take(2).joinToString(" • ") { "${it.appName} ${it.foregroundMinutes}m" }

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF121513))
                    .padding(14.dp)
                    .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SCREEN TIME • ${telemetry.unlockCount} UNLOCKS",
                    style = TextStyle(color = ColorProvider(Color(0xFF94A3B8)), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    text = if (h > 0) "${h}h ${m}m" else "${m}m",
                    style = TextStyle(color = ColorProvider(Color(0xFFF8FAFC)), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                )
                if (topLine.isNotBlank()) {
                    Spacer(GlanceModifier.height(4.dp))
                    Text(
                        text = topLine,
                        style = TextStyle(color = ColorProvider(Color(0xFF64748B)), fontSize = 11.sp)
                    )
                }
            }
        }
    }
}

class ScreenTimeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ScreenTimeWidget()
}
