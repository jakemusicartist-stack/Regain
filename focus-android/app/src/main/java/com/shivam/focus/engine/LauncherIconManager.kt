package com.shivam.focus.engine

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.shivam.focus.data.db.StreakStatus
import com.shivam.focus.domain.StreakSummary

enum class LauncherIconVariant(val aliasClass: String) {
    DEFAULT("com.shivam.focus.StreakIcon_default"),
    ACTIVE("com.shivam.focus.StreakIcon_active"),
    FROZEN("com.shivam.focus.StreakIcon_frozen")
}

object LauncherIconManager {
    fun resolveDesiredVariant(
        dynamicEnabled: Boolean,
        summary: StreakSummary
    ): LauncherIconVariant {
        if (!dynamicEnabled) return LauncherIconVariant.DEFAULT
        val today = summary.weekDays.firstOrNull { it.isToday }
        return when {
            today?.status == StreakStatus.FROZEN -> LauncherIconVariant.FROZEN
            summary.currentStreak > 0 || today?.status == StreakStatus.COMPLETED -> LauncherIconVariant.ACTIVE
            else -> LauncherIconVariant.DEFAULT
        }
    }

    fun applyVariant(context: Context, variant: LauncherIconVariant) {
        val pm = context.packageManager
        LauncherIconVariant.entries.forEach { entry ->
            val comp = ComponentName(context.packageName, entry.aliasClass)
            val isDesiredEnabled = entry == variant
            val desiredState = if (isDesiredEnabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            val currentState = pm.getComponentEnabledSetting(comp)
            val effectivelyMatchesDefault = currentState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT &&
                ((entry == LauncherIconVariant.DEFAULT && isDesiredEnabled) ||
                    (entry != LauncherIconVariant.DEFAULT && !isDesiredEnabled))
            if (currentState != desiredState && !effectivelyMatchesDefault) {
                runCatching {
                    pm.setComponentEnabledSetting(
                        comp,
                        desiredState,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }
}
