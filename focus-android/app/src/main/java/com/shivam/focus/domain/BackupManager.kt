package com.shivam.focus.domain

import com.shivam.focus.data.db.AllowedYouTubeChannelEntity
import com.shivam.focus.data.db.BlockedAppRuleEntity
import com.shivam.focus.data.db.BlockedWebsiteEntity
import com.shivam.focus.data.db.FocusRoutineEntity
import com.shivam.focus.data.db.FocusSessionEntity
import com.shivam.focus.data.db.RoutineBlockedAppCrossRef
import com.shivam.focus.data.db.StreakDayEntity
import com.shivam.focus.data.prefs.FocusSettingsState
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class FocusBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtMs: Long,
    val settings: FocusSettingsState,
    val sessions: List<FocusSessionEntity>,
    val blockedApps: List<BlockedAppRuleEntity>,
    val routines: List<FocusRoutineEntity>,
    val routineBlockedApps: List<RoutineBlockedAppCrossRef>,
    val websites: List<BlockedWebsiteEntity>,
    val allowedChannels: List<AllowedYouTubeChannelEntity>,
    val streakDays: List<StreakDayEntity>
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

object BackupSerializer {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(payload: FocusBackupPayload): String = json.encodeToString(payload)

    fun decodeAndValidate(rawJson: String): Result<FocusBackupPayload> {
        if (rawJson.isBlank()) {
            return Result.failure(IllegalArgumentException("Backup file is empty."))
        }
        return runCatching {
            val parsed = json.decodeFromString<FocusBackupPayload>(rawJson)
            require(parsed.schemaVersion == FocusBackupPayload.CURRENT_SCHEMA_VERSION) {
                "Unsupported backup schema version: ${parsed.schemaVersion}"
            }
            parsed
        }
    }

    fun isValidSqliteHeader(headerBytes: ByteArray): Boolean {
        val magic = "SQLite format 3\u0000".encodeToByteArray()
        if (headerBytes.size < magic.size) return false
        return magic.indices.all { headerBytes[it] == magic[it] }
    }
}
