package com.shivam.focus.domain

import com.shivam.focus.data.db.FocusSessionEntity
import com.shivam.focus.data.db.StreakDayEntity
import com.shivam.focus.data.db.StreakStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset

class StreakCalculatorTest {
    @Test
    fun abortedSessionsForfeitCredit_andUnder60sIgnored() {
        val day = LocalDate.of(2026, 12, 21) // Monday
        val epochDay = day.toEpochDay()
        val startMs = day.atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

        val sessions = listOf(
            FocusSessionEntity(id = 1, mode = "COUNTDOWN", startTimeMs = startMs, endTimeMs = startMs + 1_800_000, plannedDurationSec = 1800, actualDurationSec = 1800, completed = false, aborted = true, strictModeUsed = true),
            FocusSessionEntity(id = 2, mode = "COUNTDOWN", startTimeMs = startMs, endTimeMs = startMs + 45_000, plannedDurationSec = 1800, actualDurationSec = 45, completed = false, aborted = false, strictModeUsed = false),
            FocusSessionEntity(id = 3, mode = "POMODORO", startTimeMs = startMs, endTimeMs = startMs + 1_500_000, plannedDurationSec = 1500, actualDurationSec = 1500, completed = true, aborted = false, strictModeUsed = false)
        )
        val credited = StreakCalculator.creditedFocusSecondsForDay(sessions, epochDay, ZoneOffset.UTC)
        assertEquals(1500, credited)
    }

    @Test
    fun mondayResetsWeeklyFreezes_andYesterdayGapConsumesOneFreeze() {
        val monday = LocalDate.of(2026, 12, 21)
        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
        val tuesday = monday.plusDays(1)
        val wednesday = monday.plusDays(2)

        val stored = listOf(
            StreakDayEntity(monday.toEpochDay(), 120, 120, StreakStatus.COMPLETED.name)
            // Tuesday missed
        )
        val wedSessionStart = wednesday.atTime(10, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val sessions = listOf(
            FocusSessionEntity(id = 10, mode = "COUNTDOWN", startTimeMs = wedSessionStart, endTimeMs = wedSessionStart + 7200_000, plannedDurationSec = 7200, actualDurationSec = 7200, completed = true, aborted = false, strictModeUsed = false)
        )
        val (summary, freezePair) = StreakCalculator.computeSummary(
            storedDays = stored,
            sessions = sessions,
            todayEpochDay = wednesday.toEpochDay(),
            dailyGoalMinutes = 120,
            storedFreezesRemaining = 0, // stale from prior week
            storedFreezeWeekAnchor = monday.minusWeeks(1).toEpochDay(),
            freezesPerWeek = 2,
            zoneId = ZoneOffset.UTC
        )
        assertEquals(3, summary.currentStreak) // Mon + Tue(frozen) + Wed
        assertEquals(1, summary.freezesRemainingThisWeek)
        assertEquals(1, freezePair.first)
        assertEquals(monday.toEpochDay(), freezePair.second)
    }

    @Test
    fun longestStreakAndEarlyExitFocusTimeCountTowardDailyGoal() {
        val day1 = LocalDate.of(2026, 12, 20)
        val day2 = day1.plusDays(1)
        val day3 = day1.plusDays(2)
        val d2Start = day2.atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

        val stored = listOf(
            StreakDayEntity(day1.toEpochDay(), 120, 120, StreakStatus.COMPLETED.name),
            StreakDayEntity(day2.toEpochDay(), 120, 120, StreakStatus.COMPLETED.name)
        )
        val earlyExitLong = FocusSessionEntity(
            id = 42,
            mode = "POMODORO",
            startTimeMs = d2Start,
            endTimeMs = d2Start + 7_200_000L,
            plannedDurationSec = 7200,
            actualDurationSec = 7200,
            completed = false,
            aborted = true,
            strictModeUsed = true
        )
        assertEquals(7200, StreakCalculator.totalFocusedSecondsForDay(listOf(earlyExitLong), day2.toEpochDay(), ZoneOffset.UTC))

        val (summary, _) = StreakCalculator.computeSummary(
            storedDays = stored,
            sessions = emptyList(),
            todayEpochDay = day3.toEpochDay(),
            dailyGoalMinutes = 120,
            storedFreezesRemaining = 2,
            storedFreezeWeekAnchor = StreakCalculator.mondayOfWeek(day3.toEpochDay()),
            zoneId = ZoneOffset.UTC
        )
        assertEquals(2, summary.longestStreak)
    }
}
