package com.shivam.focus.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FocusSessionEntity::class,
        BlockedAppRuleEntity::class,
        FocusRoutineEntity::class,
        RoutineBlockedAppCrossRef::class,
        BlockedWebsiteEntity::class,
        AllowedYouTubeChannelEntity::class,
        BlockedNotificationEntity::class,
        StreakDayEntity::class,
        CoachPromptEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FocusDatabase : RoomDatabase() {
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun blockedAppDao(): BlockedAppDao
    abstract fun routineDao(): RoutineDao
    abstract fun websiteAndYouTubeDao(): WebsiteAndYouTubeDao
    abstract fun blockedNotificationDao(): BlockedNotificationDao
    abstract fun streakDao(): StreakDao
    abstract fun coachPromptDao(): CoachPromptDao

    companion object {
        const val DB_NAME = "focus_telemetry.db"

        @Volatile
        private var INSTANCE: FocusDatabase? = null

        fun getInstance(context: Context): FocusDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FocusDatabase::class.java,
                    DB_NAME
                ).build().also { INSTANCE = it }
            }
    }
}
