package com.shivam.focus.engine

import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

data class PolicySnapshot(
    val focusBlockedPackages: Set<String> = emptySet(),
    val socialMediaBlockedPackages: Set<String> = emptySet(),
    val routineBlockedPackages: Set<String> = emptySet(),
    val limitExceededPackages: Set<String> = emptySet(),
    val emergencyUnlockUntilMs: Map<String, Long> = emptyMap(),
    val notificationBlockedPackages: Set<String> = emptySet(),
    val blockedDomains: Set<String> = emptySet(),
    val studyAllowDomains: Set<String> = emptySet(),
    val allowedYoutubeChannels: Set<String> = emptySet(),
    val isFocusWorkActive: Boolean = false,
    val isBreakActive: Boolean = false,
    val activeRoutineId: Long? = null,
    val activeRoutineBlocksApps: Boolean = false,
    val activeRoutineBlocksShorts: Boolean = false,
    val activeRoutineYtStudy: Boolean = false,
    val activeRoutineBlocksWeb: Boolean = false,
    val activeRoutineBlocksNotifs: Boolean = false,
    val activeRoutineStrict: Boolean = false,
    val activeRoutineZen: Boolean = false,
    val isStrictModeDefault: Boolean = false,
    val isManualZenMode: Boolean = false,
    val blockYoutubeShorts: Boolean = true,
    val blockInstagramReels: Boolean = true,
    val youtubeStudyMode: Boolean = false,
    val blockYoutubeHome: Boolean = false,
    val blockAdultContent: Boolean = true,
    val browserStudyMode: Boolean = false,
    val blockUnsupportedBrowsers: Boolean = false,
    val blockNotificationsGlobal: Boolean = false,
    val blockSplitScreenFloating: Boolean = false,
    val uninstallProtection: Boolean = false
) {
    val effectiveWorkBlockingActive: Boolean
        get() = !isBreakActive && (isFocusWorkActive || activeRoutineId != null)

    val effectiveStrictMode: Boolean
        get() = !isBreakActive && ((isFocusWorkActive && isStrictModeDefault) || activeRoutineStrict)

    val effectiveZenMode: Boolean
        get() = !isBreakActive && ((isFocusWorkActive && isManualZenMode) || activeRoutineZen)

    val effectiveShortsBlocked: Boolean
        get() = effectiveWorkBlockingActive && (blockYoutubeShorts || activeRoutineBlocksShorts)

    val effectiveReelsBlocked: Boolean
        get() = effectiveWorkBlockingActive && (blockInstagramReels || activeRoutineBlocksShorts)

    val effectiveYtStudyMode: Boolean
        get() = effectiveWorkBlockingActive && (youtubeStudyMode || activeRoutineYtStudy)

    val effectiveBrowserStudyMode: Boolean
        get() = effectiveWorkBlockingActive && (browserStudyMode || activeRoutineBlocksWeb)

    val effectiveBlockUnsupportedBrowsers: Boolean
        get() = effectiveBrowserStudyMode && (blockUnsupportedBrowsers || effectiveStrictMode)

    val effectiveNotificationsBlocked: Boolean
        get() = effectiveWorkBlockingActive && (blockNotificationsGlobal || activeRoutineBlocksNotifs)

    /** Cached HashSet union of currently enforced blocked app packages. */
    val activeBlockedPackageSet: HashSet<String>
        get() {
            val out = HashSet<String>(limitExceededPackages)
            if (!isBreakActive) {
                if (isFocusWorkActive) {
                    out.addAll(focusBlockedPackages)
                    out.addAll(socialMediaBlockedPackages)
                }
                if (activeRoutineId != null) {
                    val routineList = routineBlockedPackages.ifEmpty { focusBlockedPackages }
                    out.addAll(routineList)
                    out.addAll(socialMediaBlockedPackages)
                }
            }
            return out
        }
}

object ActivePolicyCache {
    @Volatile
    var snapshot: PolicySnapshot = PolicySnapshot()
        private set

    private val localEmergencyOverrides = ConcurrentHashMap<String, Long>()

    fun update(next: PolicySnapshot) {
        snapshot = next
    }

    fun grantLocalEmergencyPass(packageName: String, untilMs: Long) {
        localEmergencyOverrides[packageName] = untilMs
    }

    fun isEmergencyUnlocked(packageName: String, nowMs: Long): Boolean {
        val cachedUntil = snapshot.emergencyUnlockUntilMs[packageName] ?: 0L
        val localUntil = localEmergencyOverrides[packageName] ?: 0L
        return maxOf(cachedUntil, localUntil) > nowMs
    }

    fun clearForTests() {
        snapshot = PolicySnapshot()
        localEmergencyOverrides.clear()
    }
}
