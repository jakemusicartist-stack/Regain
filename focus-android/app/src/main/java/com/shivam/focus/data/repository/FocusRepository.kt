package com.shivam.focus.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.shivam.focus.data.coach.LocalCoachSeed
import com.shivam.focus.data.db.AllowedYouTubeChannelEntity
import com.shivam.focus.data.db.BlockedAppRuleEntity
import com.shivam.focus.data.db.BlockedNotificationEntity
import com.shivam.focus.data.db.BlockedWebsiteEntity
import com.shivam.focus.data.db.CoachPromptEntity
import com.shivam.focus.data.db.FocusDatabase
import com.shivam.focus.data.db.FocusRoutineEntity
import com.shivam.focus.data.db.FocusSessionEntity
import com.shivam.focus.data.db.PlannedTaskEntity
import com.shivam.focus.data.db.RoutineBlockedAppCrossRef
import com.shivam.focus.data.db.StreakDayEntity
import com.shivam.focus.data.db.StreakStatus
import com.shivam.focus.data.prefs.FocusPreferences
import com.shivam.focus.data.prefs.FocusSettingsState
import com.shivam.focus.domain.BackupSerializer
import com.shivam.focus.domain.FocusBackupPayload
import com.shivam.focus.domain.RoutineScheduleValidator
import com.shivam.focus.domain.RoutineValidationResult
import com.shivam.focus.domain.StreakCalculator
import com.shivam.focus.domain.StreakSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.io.File
import java.time.LocalDate

class FocusRepository(
    private val context: Context,
    private val db: FocusDatabase,
    private val prefs: FocusPreferences
) {
    val settings: Flow<FocusSettingsState> = prefs.state
    val sessions: Flow<List<FocusSessionEntity>> = db.focusSessionDao().observeAll()
    val blockedApps: Flow<List<BlockedAppRuleEntity>> = db.blockedAppDao().observeAll()
    val routines: Flow<List<FocusRoutineEntity>> = db.routineDao().observeAll()
    val routineAppCrossRefs: Flow<List<RoutineBlockedAppCrossRef>> = db.routineDao().observeCrossRefs()
    val websites: Flow<List<BlockedWebsiteEntity>> = db.websiteAndYouTubeDao().observeWebsites()
    val allowedChannels: Flow<List<AllowedYouTubeChannelEntity>> = db.websiteAndYouTubeDao().observeChannels()
    val blockedNotifications: Flow<List<BlockedNotificationEntity>> = db.blockedNotificationDao().observeRecent()
    val unreadNotificationCount: Flow<Int> = db.blockedNotificationDao().observeUnreadCount()
    val streakDays: Flow<List<StreakDayEntity>> = db.streakDao().observeAll()
    val plannedTasks: Flow<List<PlannedTaskEntity>> = db.plannedTaskDao().observeAll()

    val streakSummary: Flow<StreakSummary> = combine(
        streakDays,
        sessions,
        settings
    ) { days, sessionList, s ->
        val today = LocalDate.now().toEpochDay()
        val (summary, _) = StreakCalculator.computeSummary(
            storedDays = days,
            sessions = sessionList,
            todayEpochDay = today,
            dailyGoalMinutes = s.dailyGoalMinutes,
            storedFreezesRemaining = s.freezesRemainingThisWeek,
            storedFreezeWeekAnchor = s.freezeWeekAnchorEpochDay,
            freezesPerWeek = s.weeklyFreezesPerWeek
        )
        summary
    }

    suspend fun ensureSeeded() {
        if (db.coachPromptDao().count() == 0) {
            db.coachPromptDao().insertAll(LocalCoachSeed.defaultPrompts())
        }
        // Pre-populate sensible default social media apps once so users can add/remove freely.
        val currentSettings = prefs.getSnapshot()
        if (!currentSettings.socialMediaSeeded) {
            val existingByPkg = db.blockedAppDao().getAllOnce().associateBy { it.packageName }
            val defaults = com.shivam.focus.engine.AccessibilityMatchers.DEFAULT_SOCIAL_MEDIA_APPS.map { (pkg, name) ->
                val existing = existingByPkg[pkg]
                if (existing != null) {
                    existing.copy(
                        category = "social_media",
                        blockDuringFocus = true,
                        blockNotifications = true
                    )
                } else {
                    BlockedAppRuleEntity(
                        packageName = pkg,
                        appName = name,
                        category = "social_media",
                        blockDuringFocus = true,
                        blockNotifications = true
                    )
                }
            }
            db.blockedAppDao().insertAll(defaults)
            prefs.update { it.copy(socialMediaSeeded = true) }
        }
        // Reconcile weekly freezes on startup
        val s = prefs.getSnapshot()
        val today = LocalDate.now().toEpochDay()
        val (_, freezeState) = StreakCalculator.computeSummary(
            storedDays = db.streakDao().getAllOnce(),
            sessions = db.focusSessionDao().getAllOnce(),
            todayEpochDay = today,
            dailyGoalMinutes = s.dailyGoalMinutes,
            storedFreezesRemaining = s.freezesRemainingThisWeek,
            storedFreezeWeekAnchor = s.freezeWeekAnchorEpochDay,
            freezesPerWeek = s.weeklyFreezesPerWeek
        )
        if (freezeState.first != s.freezesRemainingThisWeek || freezeState.second != s.freezeWeekAnchorEpochDay) {
            prefs.update {
                it.copy(
                    freezesRemainingThisWeek = freezeState.first,
                    freezeWeekAnchorEpochDay = freezeState.second
                )
            }
        }
    }

    suspend fun updateSettings(transform: (FocusSettingsState) -> FocusSettingsState) {
        prefs.update(transform)
    }

    suspend fun recordSession(session: FocusSessionEntity): Long {
        val id = db.focusSessionDao().insert(session)
        // Update today's streak record if credited
        val today = LocalDate.now().toEpochDay()
        val s = prefs.getSnapshot()
        val allSessions = db.focusSessionDao().getAllOnce()
        val todaySec = StreakCalculator.totalFocusedSecondsForDay(allSessions, today)
        val todayMin = todaySec / 60
        val status = if (todayMin >= s.dailyGoalMinutes && s.dailyGoalMinutes > 0) {
            StreakStatus.COMPLETED.name
        } else {
            StreakStatus.PENDING.name
        }
        db.streakDao().upsert(StreakDayEntity(today, todayMin, s.dailyGoalMinutes, status))
        return id
    }

    suspend fun updateSessionNote(sessionId: Long, note: String) {
        db.focusSessionDao().updateNote(sessionId, note)
    }

    suspend fun deleteSession(sessionId: Long) {
        db.focusSessionDao().deleteById(sessionId)
    }

    suspend fun addPlannedTask(epochDay: Long, title: String, subject: String, estimatedMinutes: Int): Long {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return -1L
        return db.plannedTaskDao().insert(
            PlannedTaskEntity(
                epochDay = epochDay,
                title = cleanTitle,
                subject = subject.trim(),
                estimatedMinutes = estimatedMinutes.coerceAtLeast(0),
                completed = false,
                createdAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun togglePlannedTask(task: PlannedTaskEntity) {
        db.plannedTaskDao().update(task.copy(completed = !task.completed))
    }

    suspend fun deletePlannedTask(taskId: Long) {
        db.plannedTaskDao().deleteById(taskId)
    }

    suspend fun upsertBlockedApp(rule: BlockedAppRuleEntity) {
        db.blockedAppDao().upsert(rule)
    }

    suspend fun toggleSocialMediaCategory(packageName: String, appName: String, isSocial: Boolean) {
        val current = db.blockedAppDao().getByPackage(packageName)
        if (current != null) {
            db.blockedAppDao().upsert(
                current.copy(
                    category = if (isSocial) "social_media" else "other",
                    blockDuringFocus = if (isSocial) true else current.blockDuringFocus,
                    blockNotifications = if (isSocial) true else current.blockNotifications
                )
            )
        } else {
            db.blockedAppDao().upsert(
                BlockedAppRuleEntity(
                    packageName = packageName,
                    appName = appName,
                    category = if (isSocial) "social_media" else "other",
                    blockDuringFocus = isSocial,
                    blockNotifications = isSocial
                )
            )
        }
    }

    suspend fun getBlockedNotificationsSince(sinceMs: Long): List<BlockedNotificationEntity> {
        return blockedNotifications.first().filter { it.postedAtMs >= sinceMs }
    }

    suspend fun removeBlockedApp(packageName: String) {
        db.blockedAppDao().delete(packageName)
    }

    suspend fun grantEmergencyPass(packageName: String, minutes: Int = 5): Boolean {
        val today = LocalDate.now().toEpochDay()
        val current = db.blockedAppDao().getByPackage(packageName) ?: return false
        val resetCount = if (current.lastResetEpochDay != today) 0 else current.emergencyUsesToday
        if (resetCount >= current.maxEmergencyUsesPerDay) return false
        val until = System.currentTimeMillis() + minutes * 60_000L
        db.blockedAppDao().upsert(
            current.copy(
                emergencyUsesToday = resetCount + 1,
                emergencyUnlockUntilMs = until,
                lastResetEpochDay = today
            )
        )
        return true
    }

    suspend fun saveRoutine(
        routine: FocusRoutineEntity,
        selectedPackages: List<String>
    ): RoutineValidationResult {
        val existing = db.routineDao().getAllOnce()
        val validation = RoutineScheduleValidator.validate(routine, existing)
        if (validation is RoutineValidationResult.Invalid) return validation
        db.withTransaction {
            val id = db.routineDao().upsert(routine)
            val resolvedId = if (routine.id != 0L) routine.id else id
            db.routineDao().replaceRoutineApps(resolvedId, selectedPackages)
        }
        return RoutineValidationResult.Valid
    }

    suspend fun toggleRoutineEnabled(routine: FocusRoutineEntity, enabled: Boolean): RoutineValidationResult {
        val updated = routine.copy(enabled = enabled)
        if (enabled) {
            val validation = RoutineScheduleValidator.validate(updated, db.routineDao().getAllOnce())
            if (validation is RoutineValidationResult.Invalid) return validation
        }
        db.routineDao().upsert(updated)
        return RoutineValidationResult.Valid
    }

    suspend fun deleteRoutine(routineId: Long) {
        db.withTransaction {
            db.routineDao().deleteCrossRefsForRoutine(routineId)
            db.routineDao().deleteById(routineId)
        }
    }

    suspend fun upsertWebsite(domain: String, mode: String) {
        val clean = domain.trim().lowercase()
            .removePrefix("https://").removePrefix("http://").removePrefix("www.")
            .substringBefore("/")
        if (clean.isNotEmpty()) {
            db.websiteAndYouTubeDao().upsertWebsite(BlockedWebsiteEntity(clean, mode))
        }
    }

    suspend fun deleteWebsite(domain: String) {
        db.websiteAndYouTubeDao().deleteWebsite(domain)
    }

    suspend fun addAllowedYouTubeChannel(name: String) {
        val clean = name.trim()
        if (clean.isNotEmpty()) {
            db.websiteAndYouTubeDao().upsertChannel(
                AllowedYouTubeChannelEntity(
                    channelKey = clean.lowercase(),
                    displayName = clean,
                    addedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun deleteAllowedYouTubeChannel(key: String) {
        db.websiteAndYouTubeDao().deleteChannel(key)
    }

    suspend fun logBlockedNotification(item: BlockedNotificationEntity) {
        db.blockedNotificationDao().insert(item)
    }

    suspend fun markNotificationsRead() {
        db.blockedNotificationDao().markAllRead()
    }

    suspend fun clearNotifications() {
        db.blockedNotificationDao().clearAll()
    }

    suspend fun getCoachPrompt(categoryHint: String, usageMinutes: Int, hourOfDay: Int): String {
        val prompts: List<CoachPromptEntity> = db.coachPromptDao().getAllOnce()
        return LocalCoachSeed.pickContextualPrompt(prompts, categoryHint, usageMinutes, hourOfDay)
    }

    suspend fun exportBackupJson(): String {
        val payload = FocusBackupPayload(
            exportedAtMs = System.currentTimeMillis(),
            settings = prefs.getSnapshot(),
            sessions = db.focusSessionDao().getAllOnce(),
            blockedApps = db.blockedAppDao().getAllOnce(),
            routines = db.routineDao().getAllOnce(),
            routineBlockedApps = db.routineDao().getAllCrossRefsOnce(),
            websites = db.websiteAndYouTubeDao().getWebsitesOnce(),
            allowedChannels = db.websiteAndYouTubeDao().getChannelsOnce(),
            streakDays = db.streakDao().getAllOnce()
        )
        return BackupSerializer.encode(payload)
    }

    suspend fun importBackupJson(rawJson: String): Result<Unit> {
        val decoded = BackupSerializer.decodeAndValidate(rawJson)
        val payload = decoded.getOrElse { return Result.failure(it) }
        db.withTransaction {
            db.focusSessionDao().clearAll()
            db.blockedAppDao().clearAll()
            db.routineDao().clearCrossRefs()
            db.routineDao().clearAll()
            db.websiteAndYouTubeDao().clearWebsites()
            db.websiteAndYouTubeDao().clearChannels()
            db.streakDao().clearAll()

            db.focusSessionDao().insertAll(payload.sessions)
            db.blockedAppDao().insertAll(payload.blockedApps)
            db.routineDao().insertAll(payload.routines)
            db.routineDao().insertCrossRefs(payload.routineBlockedApps)
            db.websiteAndYouTubeDao().insertWebsites(payload.websites)
            db.websiteAndYouTubeDao().insertChannels(payload.allowedChannels)
            db.streakDao().insertAll(payload.streakDays)
        }
        prefs.update { payload.settings }
        return Result.success(Unit)
    }

    suspend fun exportSqliteToUri(uri: Uri): Result<Unit> = runCatching {
        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
        val dbFile = context.getDatabasePath(FocusDatabase.DB_NAME)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            dbFile.inputStream().use { input -> input.copyTo(out) }
        } ?: error("Unable to open destination file.")
    }

    suspend fun importSqliteFromUri(uri: Uri): Result<Unit> = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to open source file.")
        require(BackupSerializer.isValidSqliteHeader(bytes)) { "Invalid SQLite database file." }
        val dbFile = context.getDatabasePath(FocusDatabase.DB_NAME)
        val walFile = File(dbFile.path + "-wal")
        val shmFile = File(dbFile.path + "-shm")
        db.close()
        walFile.delete()
        shmFile.delete()
        dbFile.writeBytes(bytes)
    }
}
