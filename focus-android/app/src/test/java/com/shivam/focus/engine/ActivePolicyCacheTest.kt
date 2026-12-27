package com.shivam.focus.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivePolicyCacheTest {
    @Test
    fun pomodoroBreakLiftsBlocks_andRoutineCustomPackagesOverrideGlobal() {
        val base = PolicySnapshot(
            focusBlockedPackages = setOf("com.instagram.android", "com.snapchat.android"),
            routineBlockedPackages = setOf("com.google.android.youtube"),
            limitExceededPackages = setOf("com.zhiliaoapp.musically"),
            isFocusWorkActive = true,
            isBreakActive = false,
            activeRoutineId = 2L
        )
        val activeSet = base.activeBlockedPackageSet
        assertTrue(activeSet.contains("com.instagram.android"))
        assertTrue(activeSet.contains("com.google.android.youtube"))
        assertTrue(activeSet.contains("com.zhiliaoapp.musically"))

        // During Pomodoro break, focus/routine blocks lift while 24/7 daily limit exceeded remains
        val onBreak = base.copy(isBreakActive = true)
        assertFalse(onBreak.activeBlockedPackageSet.contains("com.instagram.android"))
        assertTrue(onBreak.activeBlockedPackageSet.contains("com.zhiliaoapp.musically"))
        assertFalse(onBreak.effectiveWorkBlockingActive)

        // Routine with empty custom list falls back to global focusBlockedPackages
        val routineFallback = PolicySnapshot(
            focusBlockedPackages = setOf("com.instagram.android"),
            routineBlockedPackages = emptySet(),
            activeRoutineId = 5L
        )
        assertEquals(setOf("com.instagram.android"), routineFallback.activeBlockedPackageSet)

        // Off-duty (not focusing and no active routine) MUST NOT block Shorts, Reels, or YouTube Study Mode
        val offDuty = PolicySnapshot(
            blockYoutubeShorts = true,
            blockInstagramReels = true,
            youtubeStudyMode = true,
            isFocusWorkActive = false,
            activeRoutineId = null
        )
        assertFalse(offDuty.effectiveShortsBlocked)
        assertFalse(offDuty.effectiveReelsBlocked)
        assertFalse(offDuty.effectiveYtStudyMode)

        // Active Focus enforces Shorts, Reels, and YouTube Study Mode
        val onDuty = offDuty.copy(isFocusWorkActive = true)
        assertTrue(onDuty.effectiveShortsBlocked)
        assertTrue(onDuty.effectiveReelsBlocked)
        assertTrue(onDuty.effectiveYtStudyMode)
    }
}
