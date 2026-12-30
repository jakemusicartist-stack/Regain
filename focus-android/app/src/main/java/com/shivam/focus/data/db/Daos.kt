package com.shivam.focus.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startTimeMs DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE startTimeMs >= :startMs AND startTimeMs < :endMs ORDER BY startTimeMs DESC")
    fun observeBetween(startMs: Long, endMs: Long): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY startTimeMs DESC")
    suspend fun getAllOnce(): List<FocusSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: FocusSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<FocusSessionEntity>)

    @Query("UPDATE focus_sessions SET note = :note WHERE id = :id")
    suspend fun updateNote(id: Long, note: String)

    @Query("DELETE FROM focus_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAll()
}

@Dao
interface BlockedAppDao {
    @Query("SELECT * FROM blocked_app_rules ORDER BY appName ASC")
    fun observeAll(): Flow<List<BlockedAppRuleEntity>>

    @Query("SELECT * FROM blocked_app_rules")
    suspend fun getAllOnce(): List<BlockedAppRuleEntity>

    @Query("SELECT * FROM blocked_app_rules WHERE packageName = :pkg")
    suspend fun getByPackage(pkg: String): BlockedAppRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: BlockedAppRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rules: List<BlockedAppRuleEntity>)

    @Query("DELETE FROM blocked_app_rules WHERE packageName = :pkg")
    suspend fun delete(pkg: String)

    @Query("DELETE FROM blocked_app_rules")
    suspend fun clearAll()
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM focus_routines ORDER BY startMinuteOfDay ASC")
    fun observeAll(): Flow<List<FocusRoutineEntity>>

    @Query("SELECT * FROM focus_routines")
    suspend fun getAllOnce(): List<FocusRoutineEntity>

    @Query("SELECT * FROM focus_routines WHERE id = :id")
    suspend fun getById(id: Long): FocusRoutineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(routine: FocusRoutineEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<FocusRoutineEntity>)

    @Query("DELETE FROM focus_routines WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM routine_blocked_apps")
    fun observeCrossRefs(): Flow<List<RoutineBlockedAppCrossRef>>

    @Query("SELECT * FROM routine_blocked_apps")
    suspend fun getAllCrossRefsOnce(): List<RoutineBlockedAppCrossRef>

    @Query("SELECT packageName FROM routine_blocked_apps WHERE routineId = :routineId")
    suspend fun getPackageNamesForRoutine(routineId: Long): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRefs(refs: List<RoutineBlockedAppCrossRef>)

    @Query("DELETE FROM routine_blocked_apps WHERE routineId = :routineId")
    suspend fun deleteCrossRefsForRoutine(routineId: Long)

    @Transaction
    suspend fun replaceRoutineApps(routineId: Long, packageNames: List<String>) {
        deleteCrossRefsForRoutine(routineId)
        if (packageNames.isNotEmpty()) {
            insertCrossRefs(packageNames.distinct().map { RoutineBlockedAppCrossRef(routineId, it) })
        }
    }

    @Query("DELETE FROM routine_blocked_apps")
    suspend fun clearCrossRefs()

    @Query("DELETE FROM focus_routines")
    suspend fun clearAll()
}

@Dao
interface WebsiteAndYouTubeDao {
    @Query("SELECT * FROM blocked_websites ORDER BY domain ASC")
    fun observeWebsites(): Flow<List<BlockedWebsiteEntity>>

    @Query("SELECT * FROM blocked_websites")
    suspend fun getWebsitesOnce(): List<BlockedWebsiteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWebsite(item: BlockedWebsiteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWebsites(items: List<BlockedWebsiteEntity>)

    @Query("DELETE FROM blocked_websites WHERE domain = :domain")
    suspend fun deleteWebsite(domain: String)

    @Query("DELETE FROM blocked_websites")
    suspend fun clearWebsites()

    @Query("SELECT * FROM allowed_youtube_channels ORDER BY addedAtMs DESC")
    fun observeChannels(): Flow<List<AllowedYouTubeChannelEntity>>

    @Query("SELECT * FROM allowed_youtube_channels")
    suspend fun getChannelsOnce(): List<AllowedYouTubeChannelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannel(channel: AllowedYouTubeChannelEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(items: List<AllowedYouTubeChannelEntity>)

    @Query("DELETE FROM allowed_youtube_channels WHERE channelKey = :key")
    suspend fun deleteChannel(key: String)

    @Query("DELETE FROM allowed_youtube_channels")
    suspend fun clearChannels()
}

@Dao
interface BlockedNotificationDao {
    @Query("SELECT * FROM blocked_notifications ORDER BY postedAtMs DESC LIMIT 200")
    fun observeRecent(): Flow<List<BlockedNotificationEntity>>

    @Query("SELECT COUNT(*) FROM blocked_notifications WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: BlockedNotificationEntity)

    @Query("UPDATE blocked_notifications SET isRead = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM blocked_notifications")
    suspend fun clearAll()
}

@Dao
interface StreakDao {
    @Query("SELECT * FROM streak_days ORDER BY epochDay DESC")
    fun observeAll(): Flow<List<StreakDayEntity>>

    @Query("SELECT * FROM streak_days ORDER BY epochDay DESC")
    suspend fun getAllOnce(): List<StreakDayEntity>

    @Query("SELECT * FROM streak_days WHERE epochDay = :epochDay")
    suspend fun getByDay(epochDay: Long): StreakDayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(day: StreakDayEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(days: List<StreakDayEntity>)

    @Query("DELETE FROM streak_days")
    suspend fun clearAll()
}

@Dao
interface CoachPromptDao {
    @Query("SELECT COUNT(*) FROM coach_prompts")
    suspend fun count(): Int

    @Query("SELECT * FROM coach_prompts")
    suspend fun getAllOnce(): List<CoachPromptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(prompts: List<CoachPromptEntity>)
}

@Dao
interface PlannedTaskDao {
    @Query("SELECT * FROM planned_tasks ORDER BY epochDay ASC, completed ASC, id ASC")
    fun observeAll(): Flow<List<PlannedTaskEntity>>

    @Query("SELECT * FROM planned_tasks WHERE epochDay = :epochDay ORDER BY completed ASC, id ASC")
    fun observeForDay(epochDay: Long): Flow<List<PlannedTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: PlannedTaskEntity): Long

    @Update
    suspend fun update(task: PlannedTaskEntity)

    @Query("DELETE FROM planned_tasks WHERE id = :id")
    suspend fun deleteById(id: Long)
}
