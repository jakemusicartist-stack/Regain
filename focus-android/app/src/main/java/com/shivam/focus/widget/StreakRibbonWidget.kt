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
import com.shivam.focus.data.db.StreakStatus
import com.shivam.focus.ui.MainActivity
import kotlinx.coroutines.flow.first

class StreakRibbonWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val summary = FocusApplication.instance.container.repository.streakSummary.first()

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF121513))
                    .padding(14.dp)
                    .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                    Text(
                        text = "${summary.currentStreak}-DAY STREAK • ${summary.freezesRemainingThisWeek} FREEZES",
                        style = TextStyle(color = ColorProvider(Color(0xFFF59E0B)), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(GlanceModifier.height(8.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    summary.weekDays.forEach { d ->
                        val color = when (d.status) {
                            StreakStatus.COMPLETED -> Color(0xFF5CE65C)
                            StreakStatus.FROZEN -> Color(0xFFFBBF24)
                            else -> Color(0xFF525C54)
                        }
                        Text(
                            text = " ${d.label} ",
                            style = TextStyle(color = ColorProvider(color), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

class StreakRibbonWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StreakRibbonWidget()
}
