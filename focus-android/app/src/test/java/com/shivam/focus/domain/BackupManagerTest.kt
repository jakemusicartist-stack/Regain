package com.shivam.focus.domain

import com.shivam.focus.data.db.AllowedYouTubeChannelEntity
import com.shivam.focus.data.db.BlockedAppRuleEntity
import com.shivam.focus.data.db.BlockedWebsiteEntity
import com.shivam.focus.data.db.FocusRoutineEntity
import com.shivam.focus.data.db.FocusSessionEntity
import com.shivam.focus.data.db.RoutineBlockedAppCrossRef
import com.shivam.focus.data.db.StreakDayEntity
import com.shivam.focus.data.prefs.FocusSettingsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {
    @Test
    fun backupRoundTrip_preservesAllEntities_andRejectsMalformedOrFutureSchema() {
        val payload = FocusBackupPayload(
            exportedAtMs = 1798357484000L,
            settings = FocusSettingsState(onboardingCompleted = true, studyTargetLabel = "IIT JEE", dailyGoalMinutes = 360),
            sessions = listOf(FocusSessionEntity(1, "POMODORO", 100L, 1600L, 1500, 1500, true, false, true, null, "Physics optics")),
            blockedApps = listOf(BlockedAppRuleEntity("com.instagram.android", "Instagram", blockDuringFocus = true, dailyLimitMinutes = 20)),
            routines = listOf(FocusRoutineEntity(1, "Night", "moon", 1200, 1320, 0b1111111)),
            routineBlockedApps = listOf(RoutineBlockedAppCrossRef(1, "com.instagram.android")),
            websites = listOf(BlockedWebsiteEntity("reddit.com", "BLOCK")),
            allowedChannels = listOf(AllowedYouTubeChannelEntity("physics wallah", "Physics Wallah", 50L)),
            streakDays = listOf(StreakDayEntity(20400L, 360, 360, "COMPLETED"))
        )
        val encoded = BackupSerializer.encode(payload)
        val decoded = BackupSerializer.decodeAndValidate(encoded)
        assertTrue(decoded.isSuccess)
        assertEquals(payload, decoded.getOrNull())

        assertTrue(BackupSerializer.decodeAndValidate("").isFailure)
        assertTrue(BackupSerializer.decodeAndValidate("{bad json").isFailure)
        assertTrue(BackupSerializer.decodeAndValidate("""{"schemaVersion":99}""").isFailure)

        assertTrue(BackupSerializer.isValidSqliteHeader("SQLite format 3\u0000extra".encodeToByteArray()))
        assertFalse(BackupSerializer.isValidSqliteHeader("Not sqlite".encodeToByteArray()))
    }
}
