package com.shivam.focus.engine

import com.shivam.focus.data.db.StreakStatus
import com.shivam.focus.domain.StreakSummary
import com.shivam.focus.domain.WeekRibbonDay
import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherIconManagerTest {
    @Test
    fun `returns default when disabled`() {
        val summary = StreakSummary(
            currentStreak = 5,
            todayFocusedSeconds = 3600,
            freezesRemainingThisWeek = 2,
            freezesPerWeek = 2,
            weekDays = listOf(WeekRibbonDay(100L, "M", StreakStatus.COMPLETED, true)),
            latestMilestone = 3
        )
        assertEquals(
            LauncherIconVariant.DEFAULT,
            LauncherIconManager.resolveDesiredVariant(false, summary)
        )
    }

    @Test
    fun `returns frozen when today is frozen`() {
        val summary = StreakSummary(
            currentStreak = 2,
            todayFocusedSeconds = 0,
            freezesRemainingThisWeek = 1,
            freezesPerWeek = 2,
            weekDays = listOf(WeekRibbonDay(100L, "M", StreakStatus.FROZEN, true)),
            latestMilestone = null
        )
        assertEquals(
            LauncherIconVariant.FROZEN,
            LauncherIconManager.resolveDesiredVariant(true, summary)
        )
    }

    @Test
    fun `returns active when streak positive and not frozen`() {
        val summary = StreakSummary(
            currentStreak = 4,
            todayFocusedSeconds = 1800,
            freezesRemainingThisWeek = 2,
            freezesPerWeek = 2,
            weekDays = listOf(WeekRibbonDay(100L, "M", StreakStatus.PENDING, true)),
            latestMilestone = 3
        )
        assertEquals(
            LauncherIconVariant.ACTIVE,
            LauncherIconManager.resolveDesiredVariant(true, summary)
        )
    }
}
