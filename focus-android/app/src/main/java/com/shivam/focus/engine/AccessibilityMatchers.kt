package com.shivam.focus.engine

import java.util.concurrent.ConcurrentHashMap

enum class BlockReason {
    NONE,
    APP_FOCUS_BLOCK,
    SOCIAL_MEDIA_STRICT_BLOCK,
    DAILY_LIMIT_EXCEEDED,
    SHORTS_OR_REELS,
    YOUTUBE_DISTRACTION,
    YOUTUBE_HOMEPAGE,
    BLOCKED_WEBSITE,
    ADULT_WEBSITE,
    BROWSER_STUDY_ALLOWLIST,
    UNSUPPORTED_BROWSER,
    SPLIT_SCREEN_FLOATING,
    UNINSTALL_PROTECTION
}

object AccessibilityMatchers {
    const val YOUTUBE_PKG = "com.google.android.youtube"
    const val INSTAGRAM_PKG = "com.instagram.android"
    const val FACEBOOK_PKG = "com.facebook.katana"
    const val SNAPCHAT_PKG = "com.snapchat.android"

    /** Sensible default social media apps strictly blocked during active focus/study sessions. */
    val DEFAULT_SOCIAL_MEDIA_APPS: Map<String, String> = linkedMapOf(
        "com.instagram.android" to "Instagram",
        "com.facebook.katana" to "Facebook",
        "com.facebook.lite" to "Facebook Lite",
        "com.twitter.android" to "X (Twitter)",
        "com.zhiliaoapp.musically" to "TikTok",
        "com.ss.android.ugc.trill" to "TikTok",
        "com.snapchat.android" to "Snapchat",
        "com.reddit.frontpage" to "Reddit",
        "com.instagram.barcelona" to "Threads",
        "com.pinterest" to "Pinterest",
        "com.discord" to "Discord",
        "tv.twitch.android.app" to "Twitch"
    )

    val SUPPORTED_BROWSERS: HashSet<String> = hashSetOf(
        "com.android.chrome",
        "com.microsoft.emmx",
        "com.brave.browser",
        "org.mozilla.firefox",
        "com.sec.android.app.sbrowser"
    )

    val KNOWN_OTHER_BROWSERS: HashSet<String> = hashSetOf(
        "com.opera.browser",
        "com.opera.mini.native",
        "com.duckduckgo.mobile.android",
        "com.UCMobile.intl",
        "com.mi.globalbrowser",
        "com.kiwibrowser.browser",
        "org.torproject.torbrowser",
        "com.vivaldi.browser",
        "mark.via.gp"
    )

    val SHORTS_REELS_VIEW_IDS: HashSet<String> = hashSetOf(
        "com.google.android.youtube:id/reel_recycler",
        "com.google.android.youtube:id/reel_player_page_container",
        "com.google.android.youtube:id/reel_watch_fragment_root",
        "com.instagram.android:id/clips_viewer_view_pager",
        "com.instagram.android:id/clips_video_container",
        "com.facebook.katana:id/reels_viewer_root"
    )

    private val ADULT_KEYWORDS = listOf(
        "pornhub", "xvideos", "xnxx", "xhamster", "redtube", "youporn",
        "onlyfans", "chaturbate", "stripchat", "brazzers", "spankbang",
        "hentai", "rule34", "nhentai", "eporner", "youjizz", "beeg",
        "tube8", "tnaflix", "hqporner", "livejasmin", "bongacams",
        "myfreecams", "camgirl", "motherless", "fapello", "daftsex",
        "ixxx", "sxyprn", "thumbzilla", "pornhat", "gotporn", "porn300",
        "missav", "javhd", "javmost", "camwhores", "spankwire", "keezmovies",
        "extremetube", "drtuber", "4tube", "txxx", "fuq", "ok.xxx"
    )

    private val ADULT_TERM_REGEX = Regex(
        "\\b(porn\\w*|xxx|nsfw|hentai|rule34|nhentai|onlyfans|xvideos|xnxx|xhamster|redtube|youporn|chaturbate|stripchat|brazzers|spankbang|eporner|youjizz|beeg|tube8|tnaflix|hqporner|livejasmin|bongacams|myfreecams|camgirl|motherless|fapello|erotica|nudes?|sex\\s*(?:video|vid|tube|chat|cam|story|stories|site|clip)s?)\\b",
        RegexOption.IGNORE_CASE
    )

    private val SETTINGS_INSTALLER_PACKAGES = hashSetOf(
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.settings"
    )

    private val contentDebounceTimestamps = ConcurrentHashMap<String, Long>()
    @Volatile
    private var stickyAllowedVideoTitle: String? = null

    fun shouldProcessContentEvent(packageName: String, nowMs: Long, debounceMs: Long = 150L): Boolean {
        val last = contentDebounceTimestamps[packageName] ?: 0L
        if (nowMs - last < debounceMs) return false
        contentDebounceTimestamps[packageName] = nowMs
        return true
    }

    fun resetDebounceForTests() {
        contentDebounceTimestamps.clear()
        stickyAllowedVideoTitle = null
    }

    fun evaluatePackageBlock(
        packageName: String,
        snapshot: PolicySnapshot,
        nowMs: Long,
        ownPackageName: String = "com.shivam.focus"
    ): BlockReason {
        if (packageName == ownPackageName || packageName.isBlank()) return BlockReason.NONE

        if (snapshot.effectiveBlockUnsupportedBrowsers && KNOWN_OTHER_BROWSERS.contains(packageName)) {
            return BlockReason.UNSUPPORTED_BROWSER
        }

        // Strict social media block during active study/focus: zero emergency pass bypass.
        if (snapshot.effectiveWorkBlockingActive && snapshot.socialMediaBlockedPackages.contains(packageName)) {
            return BlockReason.SOCIAL_MEDIA_STRICT_BLOCK
        }

        if (ActivePolicyCache.isEmergencyUnlocked(packageName, nowMs)) {
            return BlockReason.NONE
        }

        val blocked = snapshot.activeBlockedPackageSet
        if (blocked.contains(packageName)) {
            return if (snapshot.limitExceededPackages.contains(packageName) && !snapshot.effectiveWorkBlockingActive) {
                BlockReason.DAILY_LIMIT_EXCEEDED
            } else {
                BlockReason.APP_FOCUS_BLOCK
            }
        }
        return BlockReason.NONE
    }

    fun isShortsOrReels(
        packageName: String,
        viewIds: Collection<String>,
        selectedTabDescriptions: Collection<String>,
        snapshot: PolicySnapshot,
        hasWatchPlayer: Boolean = false
    ): Boolean {
        if (packageName == YOUTUBE_PKG && snapshot.effectiveShortsBlocked) {
            val hasExplicitShortsView = viewIds.any { id ->
                SHORTS_REELS_VIEW_IDS.contains(id) ||
                    id.contains("reel_recycler", ignoreCase = true) ||
                    id.contains("reel_player", ignoreCase = true) ||
                    id.contains("reel_watch", ignoreCase = true) ||
                    id.contains("shorts_player", ignoreCase = true)
            }
            if (hasExplicitShortsView) return true
            if (!hasWatchPlayer && selectedTabDescriptions.any { it.equals("Shorts", ignoreCase = true) }) {
                return true
            }
        }
        if ((packageName == INSTAGRAM_PKG || packageName == FACEBOOK_PKG) && snapshot.effectiveReelsBlocked) {
            if (viewIds.any { id ->
                    SHORTS_REELS_VIEW_IDS.contains(id) ||
                        id.contains("clips_viewer", ignoreCase = true) ||
                        id.contains("reels_viewer", ignoreCase = true)
                }
            ) return true
            if (selectedTabDescriptions.any { it.contains("Reels", ignoreCase = true) }) return true
        }
        return false
    }

    fun evaluateYouTubeStudyMode(
        snapshot: PolicySnapshot,
        videoTitle: String?,
        channelCandidates: Collection<String>,
        isOnHomeFeed: Boolean,
        isOnAllowedNavSection: Boolean
    ): BlockReason {
        if (!snapshot.effectiveYtStudyMode) return BlockReason.NONE
        if (isOnHomeFeed && snapshot.blockYoutubeHome) {
            stickyAllowedVideoTitle = null
            return BlockReason.YOUTUBE_HOMEPAGE
        }
        if (isOnAllowedNavSection) {
            // Search, Subscriptions, Library/Playlists stay navigable
            return BlockReason.NONE
        }

        val normalizedAllowlist = snapshot.allowedYoutubeChannels
        if (normalizedAllowlist.isEmpty()) {
            // If study mode is on with zero channels added yet, block distraction playback
            return if (!videoTitle.isNullOrBlank()) BlockReason.YOUTUBE_DISTRACTION else BlockReason.NONE
        }

        val cleanTitle = videoTitle?.trim().orEmpty()
        val matched = channelCandidates.any { candidate ->
            val norm = candidate.trim().lowercase()
            norm.isNotEmpty() && normalizedAllowlist.any { allowed ->
                norm == allowed || norm.contains(allowed) || allowed.contains(norm)
            }
        }
        if (matched) {
            if (cleanTitle.isNotEmpty()) stickyAllowedVideoTitle = cleanTitle
            return BlockReason.NONE
        }

        // Keep sticky allowance during fullscreen rotation or ad overlay for the same video
        if (cleanTitle.isNotEmpty() && cleanTitle == stickyAllowedVideoTitle) {
            return BlockReason.NONE
        }

        // Only block if a video player title is actively shown and doesn't match
        if (cleanTitle.isNotEmpty() && channelCandidates.isNotEmpty()) {
            stickyAllowedVideoTitle = null
            return BlockReason.YOUTUBE_DISTRACTION
        }
        return BlockReason.NONE
    }

    fun normalizeHost(rawUrl: String): String? {
        val trimmed = rawUrl.trim().lowercase()
        if (trimmed.isEmpty() || !trimmed.contains(".")) return null
        if (trimmed.contains(" ")) return null
        return trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore("#")
            .takeIf { it.isNotEmpty() }
    }

    fun containsAdultSignal(rawText: String): Boolean {
        val cleaned = rawText
            .replace("+", " ")
            .replace("%20", " ")
            .lowercase()
            .trim()
        if (cleaned.isEmpty()) return false
        if (ADULT_KEYWORDS.any { cleaned.contains(it) }) return true
        return ADULT_TERM_REGEX.containsMatchIn(cleaned)
    }

    fun evaluateBrowserUrl(rawUrl: String, snapshot: PolicySnapshot): BlockReason {
        if (snapshot.blockAdultContent && containsAdultSignal(rawUrl)) {
            return BlockReason.ADULT_WEBSITE
        }
        val host = normalizeHost(rawUrl) ?: return BlockReason.NONE
        if (snapshot.blockAdultContent && ADULT_KEYWORDS.any { host.contains(it) }) {
            return BlockReason.ADULT_WEBSITE
        }
        if (snapshot.blockedDomains.any { blocked -> host == blocked || host.endsWith(".$blocked") }) {
            return BlockReason.BLOCKED_WEBSITE
        }
        if (snapshot.effectiveBrowserStudyMode) {
            val allowed = snapshot.studyAllowDomains.any { study -> host == study || host.endsWith(".$study") }
            if (!allowed) return BlockReason.BROWSER_STUDY_ALLOWLIST
        }
        return BlockReason.NONE
    }

    fun evaluateBrowserPageTexts(visibleTexts: Collection<String>, snapshot: PolicySnapshot): BlockReason {
        if (!snapshot.blockAdultContent) return BlockReason.NONE
        for (raw in visibleTexts) {
            if (raw.length > 220) continue
            if (containsAdultSignal(raw)) {
                return BlockReason.ADULT_WEBSITE
            }
        }
        return BlockReason.NONE
    }

    fun isUninstallOrSettingsTamper(
        packageName: String,
        visibleTexts: Collection<String>,
        snapshot: PolicySnapshot
    ): Boolean {
        if (!snapshot.uninstallProtection && !snapshot.effectiveStrictMode) return false
        if (!SETTINGS_INSTALLER_PACKAGES.contains(packageName)) return false
        val joined = visibleTexts.joinToString(" ").lowercase()
        val mentionsApp = joined.contains("regain") || joined.contains("focus") || joined.contains("com.shivam.focus")
        if (!mentionsApp) return false
        return joined.contains("uninstall") ||
            joined.contains("force stop") ||
            joined.contains("device admin") ||
            joined.contains("deactivate") ||
            joined.contains("accessibility")
    }

    private val SUBSCRIBE_TO_REGEX = Regex("^Subscribe to (.+?)\\.?$", RegexOption.IGNORE_CASE)
    private val SUBSCRIBERS_DESC_REGEX = Regex("^(.+?)\\s+[\\d.,]+[KMBkmb]?\\s+subscribers?$", RegexOption.IGNORE_CASE)
    private val HANDLE_LINE_REGEX = Regex("^(@[A-Za-z0-9._-]{2,40})\\b")
    private val COMPACT_METRIC_REGEX = Regex("^[\\d.,]+[KMBkmb]?$")
    private val TIME_METRIC_REGEX = Regex("^\\d+:\\d+(?::\\d+)?(?:\\s*/\\s*\\d+:\\d+(?::\\d+)?)?$")

    private val YT_CHROME_LABELS = hashSetOf(
        "video player", "expand mini player", "subscribe", "subscribed", "share",
        "download", "save", "save to playlist", "report", "comments", "shorts",
        "home", "subscriptions", "you", "library", "dislike", "like", "remix",
        "thanks", "clip", "ask", "autoplay"
    )

    data class YouTubeWatchMetadata(
        val videoTitle: String?,
        val channelCandidates: List<String>
    )

    /**
     * Extracts watch title and channel candidates from modern YouTube Litho/Elements nodes
     * (which often omit resource-ids and expose channel attribution via contentDescriptions).
     */
    fun extractYouTubeWatchMetadata(
        viewIds: Collection<String>,
        allTexts: Collection<String>,
        allDescriptions: Collection<String>,
        idTitle: String? = null,
        idChannels: List<String> = emptyList()
    ): YouTubeWatchMetadata {
        val channels = LinkedHashSet<String>()
        idChannels.filter { it.isNotBlank() }.forEach { channels.add(it.trim()) }

        for (rawDesc in allDescriptions) {
            val desc = rawDesc.trim()
            if (desc.isEmpty()) continue
            SUBSCRIBE_TO_REGEX.find(desc)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
                channels.add(it)
            }
            SUBSCRIBERS_DESC_REGEX.find(desc)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
                channels.add(it)
            }
            HANDLE_LINE_REGEX.find(desc)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
                channels.add(it)
            }
        }
        for (rawTxt in allTexts) {
            HANDLE_LINE_REGEX.find(rawTxt.trim())?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
                channels.add(it)
            }
        }

        val hasWatchPlayer = viewIds.any {
            it.endsWith(":id/watch_player") || it.endsWith(":id/player_view")
        } || allDescriptions.any { it.equals("Video player", ignoreCase = true) }

        val resolvedTitle = idTitle?.trim()?.takeIf { it.isNotEmpty() } ?: if (hasWatchPlayer && channels.isNotEmpty()) {
            allTexts.asSequence()
                .map { it.trim() }
                .firstOrNull { txt ->
                    val low = txt.lowercase()
                    txt.length >= 6 &&
                        !YT_CHROME_LABELS.contains(low) &&
                        !channels.any { ch -> ch.equals(txt, ignoreCase = true) } &&
                        !txt.startsWith("@") &&
                        !COMPACT_METRIC_REGEX.matches(txt) &&
                        !TIME_METRIC_REGEX.matches(txt) &&
                        !low.startsWith("/") &&
                        !low.contains("views") &&
                        !low.endsWith("...more") &&
                        !low.contains("minutes") &&
                        !low.contains("seconds")
                }
        } else {
            null
        }

        return YouTubeWatchMetadata(
            videoTitle = resolvedTitle,
            channelCandidates = channels.toList()
        )
    }
}
