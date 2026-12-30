package com.shivam.focus.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class FocusModeType { POMODORO, COUNTDOWN, STOPWATCH }
enum class WebsiteRuleMode { BLOCK, ALLOW_STUDY }
enum class StreakStatus { COMPLETED, FROZEN, MISSED, PENDING }

@Serializable
@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mode: String, // FocusModeType.name
    val startTimeMs: Long,
    val endTimeMs: Long,
    val plannedDurationSec: Int,
    val actualDurationSec: Int,
    val completed: Boolean,
    val aborted: Boolean,
    val strictModeUsed: Boolean,
    val routineId: Long? = null,
    val note: String = ""
)

@Serializable
@Entity(tableName = "blocked_app_rules")
data class BlockedAppRuleEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val category: String = "distracting",
    val blockDuringFocus: Boolean = false,
    val blockNotifications: Boolean = false,
    val dailyLimitMinutes: Int = 0, // 0 = no daily limit
    val usedTodayMinutes: Int = 0,
    val emergencyUsesToday: Int = 0,
    val maxEmergencyUsesPerDay: Int = 3,
    val emergencyUnlockUntilMs: Long = 0L,
    val lastResetEpochDay: Long = 0L
)

@Serializable
@Entity(tableName = "focus_routines")
data class FocusRoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String = "moon",
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val daysOfWeekMask: Int, // bit 0 = Mon .. bit 6 = Sun
    val enabled: Boolean = true,
    val strictMode: Boolean = false,
    val zenMode: Boolean = false,
    val alarmEnabled: Boolean = true,
    val blockShorts: Boolean = true,
    val youtubeStudyMode: Boolean = false,
    val blockWebsites: Boolean = false,
    val blockNotifications: Boolean = true
)

@Serializable
@Entity(
    tableName = "routine_blocked_apps",
    primaryKeys = ["routineId", "packageName"]
)
data class RoutineBlockedAppCrossRef(
    val routineId: Long,
    val packageName: String
)

@Serializable
@Entity(tableName = "blocked_websites")
data class BlockedWebsiteEntity(
    @PrimaryKey val domain: String,
    val mode: String // WebsiteRuleMode.name
)

@Serializable
@Entity(tableName = "allowed_youtube_channels")
data class AllowedYouTubeChannelEntity(
    @PrimaryKey val channelKey: String,
    val displayName: String,
    val addedAtMs: Long
)

@Serializable
@Entity(tableName = "blocked_notifications")
data class BlockedNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val title: String,
    val content: String,
    val postedAtMs: Long,
    val isRead: Boolean = false
)

@Serializable
@Entity(tableName = "streak_days")
data class StreakDayEntity(
    @PrimaryKey val epochDay: Long,
    val focusedMinutes: Int,
    val goalMinutes: Int,
    val status: String // StreakStatus.name
)

@Entity(tableName = "coach_prompts")
data class CoachPromptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // action, casual, encouragement, facts, small_action_reminders
    val appType: String, // "", social_media, video, games
    val usageBucket: String, // "", low, high
    val timeOfDayBucket: String, // "", morning, evening, night
    val message: String
)

@Serializable
@Entity(tableName = "planned_tasks")
data class PlannedTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val title: String,
    val subject: String = "",
    val estimatedMinutes: Int = 0,
    val completed: Boolean = false,
    val createdAtMs: Long = 0L
)
