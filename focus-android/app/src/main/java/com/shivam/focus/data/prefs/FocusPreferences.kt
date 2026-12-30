package com.shivam.focus.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

private val Context.focusDataStore: DataStore<Preferences> by preferencesDataStore(name = "focus_settings")

@Serializable
data class FocusSettingsState(
    val onboardingCompleted: Boolean = false,
    val studyTargetLabel: String = "Deep Work",
    val dailyGoalMinutes: Int = 240,
    val oledPitchBlack: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val soundEffectsEnabled: Boolean = true,
    val socialMediaSeeded: Boolean = false,
    val dynamicLauncherIcon: Boolean = true,
    val blockYoutubeShorts: Boolean = true,
    val blockInstagramReels: Boolean = true,
    val youtubeStudyMode: Boolean = false,
    val blockYoutubeHome: Boolean = false,
    val blockAdultContent: Boolean = true,
    val browserStudyMode: Boolean = false,
    val blockUnsupportedBrowsers: Boolean = false,
    val blockNotificationsGlobal: Boolean = false,
    val strictModeDefault: Boolean = false,
    val blockSplitScreenFloating: Boolean = false,
    val uninstallProtection: Boolean = false,
    val pomodoroWorkMinutes: Int = 25,
    val pomodoroShortBreakMinutes: Int = 5,
    val pomodoroLongBreakMinutes: Int = 15,
    val pomodoroCyclesBeforeLong: Int = 4,
    val ambientSoundKey: String = "none", // none, brown_noise, rain, soft_pulse
    val floatingBubbleEnabled: Boolean = false,
    val weeklyFreezesPerWeek: Int = 2,
    val freezesRemainingThisWeek: Int = 2,
    val freezeWeekAnchorEpochDay: Long = 0L,
    val studyRemindersEnabled: Boolean = true,
    val studyReminderIntervalMinutes: Int = 60
)

class FocusPreferences(private val context: Context) {
    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val STUDY_TARGET = stringPreferencesKey("study_target")
        val DAILY_GOAL_MIN = intPreferencesKey("daily_goal_min")
        val OLED_BLACK = booleanPreferencesKey("oled_black")
        val HAPTICS = booleanPreferencesKey("haptics")
        val SOUND_EFFECTS = booleanPreferencesKey("sound_effects")
        val SOCIAL_MEDIA_SEEDED = booleanPreferencesKey("social_media_seeded")
        val DYNAMIC_ICON = booleanPreferencesKey("dynamic_icon")
        val BLOCK_SHORTS = booleanPreferencesKey("block_shorts")
        val BLOCK_REELS = booleanPreferencesKey("block_reels")
        val YT_STUDY_MODE = booleanPreferencesKey("yt_study_mode")
        val BLOCK_YT_HOME = booleanPreferencesKey("block_yt_home")
        val BLOCK_ADULT = booleanPreferencesKey("block_adult")
        val BROWSER_STUDY = booleanPreferencesKey("browser_study")
        val BLOCK_UNSUPPORTED_BROWSERS = booleanPreferencesKey("block_unsupported_browsers")
        val BLOCK_NOTIFS = booleanPreferencesKey("block_notifs")
        val STRICT_MODE = booleanPreferencesKey("strict_mode")
        val BLOCK_SPLIT_SCREEN = booleanPreferencesKey("block_split_screen")
        val UNINSTALL_PROT = booleanPreferencesKey("uninstall_prot")
        val POMO_WORK = intPreferencesKey("pomo_work")
        val POMO_SHORT = intPreferencesKey("pomo_short")
        val POMO_LONG = intPreferencesKey("pomo_long")
        val POMO_CYCLES = intPreferencesKey("pomo_cycles")
        val AMBIENT_SOUND = stringPreferencesKey("ambient_sound")
        val FLOATING_BUBBLE = booleanPreferencesKey("floating_bubble")
        val FREEZES_REMAINING = intPreferencesKey("freezes_remaining")
        val FREEZE_WEEK_ANCHOR = longPreferencesKey("freeze_week_anchor")
        val STUDY_REMINDERS_ENABLED = booleanPreferencesKey("study_reminders_enabled")
        val STUDY_REMINDER_INTERVAL_MIN = intPreferencesKey("study_reminder_interval_min")
    }

    val state: Flow<FocusSettingsState> = context.focusDataStore.data.map { p ->
        FocusSettingsState(
            onboardingCompleted = p[Keys.ONBOARDING_DONE] ?: false,
            studyTargetLabel = p[Keys.STUDY_TARGET] ?: "Deep Work",
            dailyGoalMinutes = p[Keys.DAILY_GOAL_MIN] ?: 240,
            oledPitchBlack = p[Keys.OLED_BLACK] ?: false,
            hapticsEnabled = p[Keys.HAPTICS] ?: true,
            soundEffectsEnabled = p[Keys.SOUND_EFFECTS] ?: true,
            socialMediaSeeded = p[Keys.SOCIAL_MEDIA_SEEDED] ?: false,
            dynamicLauncherIcon = p[Keys.DYNAMIC_ICON] ?: true,
            blockYoutubeShorts = p[Keys.BLOCK_SHORTS] ?: true,
            blockInstagramReels = p[Keys.BLOCK_REELS] ?: true,
            youtubeStudyMode = p[Keys.YT_STUDY_MODE] ?: false,
            blockYoutubeHome = p[Keys.BLOCK_YT_HOME] ?: false,
            blockAdultContent = p[Keys.BLOCK_ADULT] ?: true,
            browserStudyMode = p[Keys.BROWSER_STUDY] ?: false,
            blockUnsupportedBrowsers = p[Keys.BLOCK_UNSUPPORTED_BROWSERS] ?: false,
            blockNotificationsGlobal = p[Keys.BLOCK_NOTIFS] ?: false,
            strictModeDefault = p[Keys.STRICT_MODE] ?: false,
            blockSplitScreenFloating = p[Keys.BLOCK_SPLIT_SCREEN] ?: false,
            uninstallProtection = p[Keys.UNINSTALL_PROT] ?: false,
            pomodoroWorkMinutes = p[Keys.POMO_WORK] ?: 25,
            pomodoroShortBreakMinutes = p[Keys.POMO_SHORT] ?: 5,
            pomodoroLongBreakMinutes = p[Keys.POMO_LONG] ?: 15,
            pomodoroCyclesBeforeLong = p[Keys.POMO_CYCLES] ?: 4,
            ambientSoundKey = p[Keys.AMBIENT_SOUND] ?: "none",
            floatingBubbleEnabled = p[Keys.FLOATING_BUBBLE] ?: false,
            freezesRemainingThisWeek = p[Keys.FREEZES_REMAINING] ?: 2,
            freezeWeekAnchorEpochDay = p[Keys.FREEZE_WEEK_ANCHOR] ?: 0L,
            studyRemindersEnabled = p[Keys.STUDY_REMINDERS_ENABLED] ?: true,
            studyReminderIntervalMinutes = p[Keys.STUDY_REMINDER_INTERVAL_MIN] ?: 60
        )
    }

    suspend fun getSnapshot(): FocusSettingsState = state.first()

    suspend fun update(block: (FocusSettingsState) -> FocusSettingsState) {
        context.focusDataStore.edit { p ->
            val current = FocusSettingsState(
                onboardingCompleted = p[Keys.ONBOARDING_DONE] ?: false,
                studyTargetLabel = p[Keys.STUDY_TARGET] ?: "Deep Work",
                dailyGoalMinutes = p[Keys.DAILY_GOAL_MIN] ?: 240,
                oledPitchBlack = p[Keys.OLED_BLACK] ?: false,
                hapticsEnabled = p[Keys.HAPTICS] ?: true,
                soundEffectsEnabled = p[Keys.SOUND_EFFECTS] ?: true,
                socialMediaSeeded = p[Keys.SOCIAL_MEDIA_SEEDED] ?: false,
                dynamicLauncherIcon = p[Keys.DYNAMIC_ICON] ?: true,
                blockYoutubeShorts = p[Keys.BLOCK_SHORTS] ?: true,
                blockInstagramReels = p[Keys.BLOCK_REELS] ?: true,
                youtubeStudyMode = p[Keys.YT_STUDY_MODE] ?: false,
                blockYoutubeHome = p[Keys.BLOCK_YT_HOME] ?: false,
                blockAdultContent = p[Keys.BLOCK_ADULT] ?: true,
                browserStudyMode = p[Keys.BROWSER_STUDY] ?: false,
                blockUnsupportedBrowsers = p[Keys.BLOCK_UNSUPPORTED_BROWSERS] ?: false,
                blockNotificationsGlobal = p[Keys.BLOCK_NOTIFS] ?: false,
                strictModeDefault = p[Keys.STRICT_MODE] ?: false,
                blockSplitScreenFloating = p[Keys.BLOCK_SPLIT_SCREEN] ?: false,
                uninstallProtection = p[Keys.UNINSTALL_PROT] ?: false,
                pomodoroWorkMinutes = p[Keys.POMO_WORK] ?: 25,
                pomodoroShortBreakMinutes = p[Keys.POMO_SHORT] ?: 5,
                pomodoroLongBreakMinutes = p[Keys.POMO_LONG] ?: 15,
                pomodoroCyclesBeforeLong = p[Keys.POMO_CYCLES] ?: 4,
                ambientSoundKey = p[Keys.AMBIENT_SOUND] ?: "none",
                floatingBubbleEnabled = p[Keys.FLOATING_BUBBLE] ?: false,
                freezesRemainingThisWeek = p[Keys.FREEZES_REMAINING] ?: 2,
                freezeWeekAnchorEpochDay = p[Keys.FREEZE_WEEK_ANCHOR] ?: 0L,
                studyRemindersEnabled = p[Keys.STUDY_REMINDERS_ENABLED] ?: true,
                studyReminderIntervalMinutes = p[Keys.STUDY_REMINDER_INTERVAL_MIN] ?: 60
            )
            val next = block(current)
            p[Keys.ONBOARDING_DONE] = next.onboardingCompleted
            p[Keys.STUDY_TARGET] = next.studyTargetLabel
            p[Keys.DAILY_GOAL_MIN] = next.dailyGoalMinutes
            p[Keys.OLED_BLACK] = next.oledPitchBlack
            p[Keys.HAPTICS] = next.hapticsEnabled
            p[Keys.SOUND_EFFECTS] = next.soundEffectsEnabled
            p[Keys.SOCIAL_MEDIA_SEEDED] = next.socialMediaSeeded
            p[Keys.DYNAMIC_ICON] = next.dynamicLauncherIcon
            p[Keys.BLOCK_SHORTS] = next.blockYoutubeShorts
            p[Keys.BLOCK_REELS] = next.blockInstagramReels
            p[Keys.YT_STUDY_MODE] = next.youtubeStudyMode
            p[Keys.BLOCK_YT_HOME] = next.blockYoutubeHome
            p[Keys.BLOCK_ADULT] = next.blockAdultContent
            p[Keys.BROWSER_STUDY] = next.browserStudyMode
            p[Keys.BLOCK_UNSUPPORTED_BROWSERS] = next.blockUnsupportedBrowsers
            p[Keys.BLOCK_NOTIFS] = next.blockNotificationsGlobal
            p[Keys.STRICT_MODE] = next.strictModeDefault
            p[Keys.BLOCK_SPLIT_SCREEN] = next.blockSplitScreenFloating
            p[Keys.UNINSTALL_PROT] = next.uninstallProtection
            p[Keys.POMO_WORK] = next.pomodoroWorkMinutes
            p[Keys.POMO_SHORT] = next.pomodoroShortBreakMinutes
            p[Keys.POMO_LONG] = next.pomodoroLongBreakMinutes
            p[Keys.POMO_CYCLES] = next.pomodoroCyclesBeforeLong
            p[Keys.AMBIENT_SOUND] = next.ambientSoundKey
            p[Keys.FLOATING_BUBBLE] = next.floatingBubbleEnabled
            p[Keys.FREEZES_REMAINING] = next.freezesRemainingThisWeek
            p[Keys.FREEZE_WEEK_ANCHOR] = next.freezeWeekAnchorEpochDay
            p[Keys.STUDY_REMINDERS_ENABLED] = next.studyRemindersEnabled
            p[Keys.STUDY_REMINDER_INTERVAL_MIN] = next.studyReminderIntervalMinutes
        }
    }
}
