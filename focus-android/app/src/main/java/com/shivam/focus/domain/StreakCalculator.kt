package com.shivam.focus.domain

import com.shivam.focus.data.db.FocusSessionEntity
import com.shivam.focus.data.db.StreakDayEntity
import com.shivam.focus.data.db.StreakStatus
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class WeekRibbonDay(
    val epochDay: Long,
    val label: String, // M, T, W, T, F, S, S
    val status: StreakStatus,
    val isToday: Boolean
)

data class StreakSummary(
    val currentStreak: Int,
    val todayFocusedSeconds: Int,
    val freezesRemainingThisWeek: Int,
    val freezesPerWeek: Int,
    val weekDays: List<WeekRibbonDay>,
    val latestMilestone: Int?,
    val longestStreak: Int = currentStreak
)

object StreakCalculator {
    private val MILESTONES = listOf(3, 7, 14, 30, 50, 100, 200, 365, 500, 1000)
    private val DAY_LABELS = listOf("M", "T", "W", "T", "F", "S", "S")

    /**
     * Computes credited focus seconds for streak credit on a date.
     * Rules: aborted == true (Emergency Hold-to-Exit) forfeits streak credit; normal stops require >= 60s.
     */
    fun creditedFocusSecondsForDay(
        sessions: List<FocusSessionEntity>,
        epochDay: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int {
        return sessions.asSequence()
            .filter { !it.aborted && it.actualDurationSec >= 60 }
            .filter {
                Instant.ofEpochMilli(it.startTimeMs).atZone(zoneId).toLocalDate().toEpochDay() == epochDay
            }
            .sumOf { it.actualDurationSec }
    }

    /**
     * Computes total real focus seconds for a date (includes early-exited sessions >= 60s).
     */
    fun totalFocusedSecondsForDay(
        sessions: List<FocusSessionEntity>,
        epochDay: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int {
        return sessions.asSequence()
            .filter { it.actualDurationSec >= 60 }
            .filter {
                Instant.ofEpochMilli(it.startTimeMs).atZone(zoneId).toLocalDate().toEpochDay() == epochDay
            }
            .sumOf { it.actualDurationSec }
    }

    /** Returns Monday's epochDay for the week containing [epochDay]. */
    fun mondayOfWeek(epochDay: Long): Long {
        val date = LocalDate.ofEpochDay(epochDay)
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
    }

    /**
     * Reconciles streak history up to [todayEpochDay], consuming weekly freezes for missed past days
     * when a streak was active, and resetting freezes every Monday.
     */
    fun computeSummary(
        storedDays: List<StreakDayEntity>,
        sessions: List<FocusSessionEntity>,
        todayEpochDay: Long,
        dailyGoalMinutes: Int,
        storedFreezesRemaining: Int,
        storedFreezeWeekAnchor: Long,
        freezesPerWeek: Int = 2,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<StreakSummary, Pair<Int, Long>> {
        val currentMonday = mondayOfWeek(todayEpochDay)
        var freezesLeft = if (storedFreezeWeekAnchor != currentMonday) freezesPerWeek else storedFreezesRemaining.coerceIn(0, freezesPerWeek)

        val dayMap = storedDays.associateBy { it.epochDay }.toMutableMap()
        val todaySec = totalFocusedSecondsForDay(sessions, todayEpochDay, zoneId)
        val todayMin = todaySec / 60
        val todayStatus = if (todayMin >= dailyGoalMinutes && dailyGoalMinutes > 0) {
            StreakStatus.COMPLETED
        } else {
            StreakStatus.PENDING
        }
        dayMap[todayEpochDay] = StreakDayEntity(
            epochDay = todayEpochDay,
            focusedMinutes = todayMin,
            goalMinutes = dailyGoalMinutes,
            status = todayStatus.name
        )

        // Check backward up to 365 days from yesterday to count streak and apply freezes on current week gaps
        var streak = if (todayStatus == StreakStatus.COMPLETED) 1 else 0
        var cursor = todayEpochDay - 1
        var consecutiveNonComplete = 0
        while (cursor >= todayEpochDay - 365) {
            val existing = dayMap[cursor]
            val sessionMin = totalFocusedSecondsForDay(sessions, cursor, zoneId) / 60
            val creditedMin = maxOf(existing?.focusedMinutes ?: 0, sessionMin)
            val goal = existing?.goalMinutes ?: dailyGoalMinutes
            val status = when {
                existing?.status == StreakStatus.COMPLETED.name || (goal > 0 && creditedMin >= goal) -> StreakStatus.COMPLETED
                existing?.status == StreakStatus.FROZEN.name -> StreakStatus.FROZEN
                else -> StreakStatus.MISSED
            }
            if (status == StreakStatus.COMPLETED) {
                streak++
                consecutiveNonComplete = 0
                cursor--
            } else if (status == StreakStatus.FROZEN) {
                streak++
                consecutiveNonComplete = 0
                cursor--
            } else {
                // Only auto-freeze if there was an active streak before this gap and within current week & freezes remain
                if (cursor >= currentMonday && freezesLeft > 0 && consecutiveNonComplete == 0) {
                    // Verify there is at least one completed day before cursor so we don't burn freezes on day 0
                    val hasPrior = (cursor - 1 downTo cursor - 7).any { d ->
                        val e = dayMap[d]
                        e?.status == StreakStatus.COMPLETED.name || e?.status == StreakStatus.FROZEN.name
                    }
                    if (hasPrior) {
                        freezesLeft--
                        dayMap[cursor] = StreakDayEntity(cursor, creditedMin, goal, StreakStatus.FROZEN.name)
                        streak++
                        consecutiveNonComplete++
                        cursor--
                        continue
                    }
                }
                break
            }
        }

        val weekDays = (0 until 7).map { offset ->
            val d = currentMonday + offset
            val entry = dayMap[d]
            val status = when {
                d > todayEpochDay -> StreakStatus.PENDING
                entry != null -> runCatching { StreakStatus.valueOf(entry.status) }.getOrDefault(StreakStatus.PENDING)
                else -> StreakStatus.MISSED
            }
            WeekRibbonDay(
                epochDay = d,
                label = DAY_LABELS[offset],
                status = status,
                isToday = d == todayEpochDay
            )
        }

        // Compute longest historical streak across all stored/computed completed or frozen days
        val completedEpochs = dayMap.entries
            .filter { (_, v) ->
                v.status == StreakStatus.COMPLETED.name ||
                    v.status == StreakStatus.FROZEN.name ||
                    (v.goalMinutes > 0 && v.focusedMinutes >= v.goalMinutes)
            }
            .map { it.key }
            .sorted()
        var longest = 0
        var run = 0
        var prevEpoch: Long? = null
        for (ep in completedEpochs) {
            run = if (prevEpoch != null && ep == prevEpoch + 1L) run + 1 else 1
            if (run > longest) longest = run
            prevEpoch = ep
        }
        longest = maxOf(longest, streak)

        val milestone = MILESTONES.lastOrNull { streak >= it }
        val summary = StreakSummary(
            currentStreak = streak,
            todayFocusedSeconds = todaySec,
            freezesRemainingThisWeek = freezesLeft,
            freezesPerWeek = freezesPerWeek,
            weekDays = weekDays,
            latestMilestone = milestone,
            longestStreak = longest
        )
        return summary to (freezesLeft to currentMonday)
    }
}
