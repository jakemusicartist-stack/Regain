package com.shivam.focus.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
        CoachPromptEntity::class,
        PlannedTaskEntity::class
    ],
    version = 2,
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
    abstract fun plannedTaskDao(): PlannedTaskDao

    companion object {
        const val DB_NAME = "focus_telemetry.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `planned_tasks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `epochDay` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `estimatedMinutes` INTEGER NOT NULL,
                        `completed` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: FocusDatabase? = null

        fun getInstance(context: Context): FocusDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FocusDatabase::class.java,
                    DB_NAME
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
    }
}
