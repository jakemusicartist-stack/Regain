package com.shivam.focus.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AccessibilityMatchersTest {
    @Before
    fun setup() {
        ActivePolicyCache.clearForTests()
        AccessibilityMatchers.resetDebounceForTests()
    }

    @Test
    fun contentEventDebounce_throttlesWithin150msPerPackage() {
        assertTrue(AccessibilityMatchers.shouldProcessContentEvent("com.google.android.youtube", 1000L))
        assertFalse(AccessibilityMatchers.shouldProcessContentEvent("com.google.android.youtube", 1100L))
        // Different package is not throttled by YouTube's debounce
        assertTrue(AccessibilityMatchers.shouldProcessContentEvent("com.instagram.android", 1100L))
        assertTrue(AccessibilityMatchers.shouldProcessContentEvent("com.google.android.youtube", 1160L))
    }

    @Test
    fun shortsAndReels_detectedByViewIdAndSelectedTab_whenFocusActive() {
        val offDuty = PolicySnapshot(blockYoutubeShorts = true, blockInstagramReels = true)
        assertFalse(
            AccessibilityMatchers.isShortsOrReels(
                AccessibilityMatchers.YOUTUBE_PKG,
                listOf("com.google.android.youtube:id/reel_recycler"),
                emptyList(),
                offDuty
            )
        )
        val snap = offDuty.copy(isFocusWorkActive = true)
        assertTrue(
            AccessibilityMatchers.isShortsOrReels(
                AccessibilityMatchers.YOUTUBE_PKG,
                listOf("com.google.android.youtube:id/reel_recycler"),
                emptyList(),
                snap
            )
        )
        assertTrue(
            AccessibilityMatchers.isShortsOrReels(
                AccessibilityMatchers.INSTAGRAM_PKG,
                emptyList(),
                listOf("Reels"),
                snap
            )
        )
    }

    @Test
    fun youtubeStudyMode_keepsStickyAllowanceAcrossFullscreen_andAllowsSearchNav() {
        val snap = PolicySnapshot(
            youtubeStudyMode = true,
            blockYoutubeHome = true,
            isFocusWorkActive = true,
            allowedYoutubeChannels = setOf("physics wallah")
        )
        // Allowed channel sets sticky video title
        assertEquals(
            BlockReason.NONE,
            AccessibilityMatchers.evaluateYouTubeStudyMode(
                snap,
                videoTitle = "Electrostatics Lecture 1",
                channelCandidates = listOf("Physics Wallah - Alakh Pandey"),
                isOnHomeFeed = false,
                isOnAllowedNavSection = false
            )
        )
        // Fullscreen / ad hides channel name -> sticky title still allowed
        assertEquals(
            BlockReason.NONE,
            AccessibilityMatchers.evaluateYouTubeStudyMode(
                snap,
                videoTitle = "Electrostatics Lecture 1",
                channelCandidates = emptyList(),
                isOnHomeFeed = false,
                isOnAllowedNavSection = false
            )
        )
        // Different distracting channel video is blocked
        assertEquals(
            BlockReason.YOUTUBE_DISTRACTION,
            AccessibilityMatchers.evaluateYouTubeStudyMode(
                snap,
                videoTitle = "Funny Gaming Highlights",
                channelCandidates = listOf("Random Gaming"),
                isOnHomeFeed = false,
                isOnAllowedNavSection = false
            )
        )
        // Search / Subscriptions stay accessible when Home is blocked
        assertEquals(
            BlockReason.NONE,
            AccessibilityMatchers.evaluateYouTubeStudyMode(
                snap,
                videoTitle = null,
                channelCandidates = emptyList(),
                isOnHomeFeed = false,
                isOnAllowedNavSection = true
            )
        )
        // Home feed blocked when blockYoutubeHome is enabled
        assertEquals(
            BlockReason.YOUTUBE_HOMEPAGE,
            AccessibilityMatchers.evaluateYouTubeStudyMode(
                snap,
                videoTitle = null,
                channelCandidates = emptyList(),
                isOnHomeFeed = true,
                isOnAllowedNavSection = false
            )
        )
    }

    @Test
    fun browserRules_adultAndBlock24x7_studyAllowlistFocusOnly_andUnsupportedBrowserInStrict() {
        val offFocus = PolicySnapshot(
            blockAdultContent = true,
            blockedDomains = setOf("reddit.com"),
            studyAllowDomains = setOf("ncert.nic.in"),
            browserStudyMode = true,
            isFocusWorkActive = false
        )
        assertEquals(BlockReason.ADULT_WEBSITE, AccessibilityMatchers.evaluateBrowserUrl("https://www.pornhub.com/video", offFocus))
        assertEquals(BlockReason.BLOCKED_WEBSITE, AccessibilityMatchers.evaluateBrowserUrl("old.reddit.com/r/all", offFocus))
        // Off-focus does not enforce ALLOW_STUDY allowlist
        assertEquals(BlockReason.NONE, AccessibilityMatchers.evaluateBrowserUrl("news.ycombinator.com", offFocus))

        val onFocusStrict = offFocus.copy(isFocusWorkActive = true, isStrictModeDefault = true, blockUnsupportedBrowsers = true)
        assertEquals(BlockReason.BROWSER_STUDY_ALLOWLIST, AccessibilityMatchers.evaluateBrowserUrl("news.ycombinator.com", onFocusStrict))
        assertEquals(BlockReason.NONE, AccessibilityMatchers.evaluateBrowserUrl("https://ncert.nic.in/textbook.php", onFocusStrict))
        assertEquals(BlockReason.UNSUPPORTED_BROWSER, AccessibilityMatchers.evaluatePackageBlock("com.opera.browser", onFocusStrict, 5000L))
    }

    @Test
    fun youtubeStudyMode_extractsModernLithoTitleAndChannelMetadata() {
        val meta = AccessibilityMatchers.extractYouTubeWatchMetadata(
            viewIds = listOf("com.google.android.youtube:id/watch_player"),
            allTexts = listOf(
                "Big Buck Bunny 60fps 4K - Official Blender Foundation Short Film",
                "23M views. 12 years ago ...more",
                "Blender",
                "1.26M",
                "Subscribe"
            ),
            allDescriptions = listOf(
                "Video player",
                "Blender 1.26M subscribers",
                "Subscribe to Blender."
            )
        )
        assertEquals("Big Buck Bunny 60fps 4K - Official Blender Foundation Short Film", meta.videoTitle)
        assertTrue(meta.channelCandidates.contains("Blender"))

        val snap = PolicySnapshot(
            youtubeStudyMode = true,
            isFocusWorkActive = true,
            allowedYoutubeChannels = setOf("physics wallah")
        )
        assertEquals(
            BlockReason.YOUTUBE_DISTRACTION,
            AccessibilityMatchers.evaluateYouTubeStudyMode(
                snap,
                videoTitle = meta.videoTitle,
                channelCandidates = meta.channelCandidates,
                isOnHomeFeed = false,
                isOnAllowedNavSection = false
            )
        )

        // Watch timestamp "0:02 / 10:35" and "@BlenderOfficial" handle parsing
        val handleMeta = AccessibilityMatchers.extractYouTubeWatchMetadata(
            viewIds = listOf("com.google.android.youtube:id/watch_player"),
            allTexts = listOf(
                "0:02 / 10:35",
                "Big Buck Bunny 60fps 4K - Official Blender Foundation Short Film",
                "@BlenderOfficial 2.3 crore views 12 yr ago"
            ),
            allDescriptions = listOf("Video player")
        )
        assertEquals("Big Buck Bunny 60fps 4K - Official Blender Foundation Short Film", handleMeta.videoTitle)
        assertTrue(handleMeta.channelCandidates.contains("@BlenderOfficial"))
    }

    @Test
    fun adultSearchAndPageText_blocksPornQueriesWithoutBlockingStudyTerms() {
        val snap = PolicySnapshot(blockAdultContent = true)
        assertEquals(
            BlockReason.ADULT_WEBSITE,
            AccessibilityMatchers.evaluateBrowserUrl("https://www.google.com/search?q=porn+videos", snap)
        )
        assertEquals(
            BlockReason.ADULT_WEBSITE,
            AccessibilityMatchers.evaluateBrowserPageTexts(
                listOf("google.com", "porn - Google Search", "Free XXX Videos"),
                snap
            )
        )
        assertEquals(
            BlockReason.NONE,
            AccessibilityMatchers.evaluateBrowserPageTexts(
                listOf("google.com", "human reproduction class 12 ncert", "sexual reproduction in flowering plants"),
                snap
            )
        )
        // Watch player suppresses false Shorts detection from a previously selected Shorts tab
        assertFalse(
            AccessibilityMatchers.isShortsOrReels(
                AccessibilityMatchers.YOUTUBE_PKG,
                viewIds = listOf("com.google.android.youtube:id/watch_player"),
                selectedTabDescriptions = listOf("Shorts"),
                snapshot = PolicySnapshot(blockYoutubeShorts = true, isFocusWorkActive = true),
                hasWatchPlayer = true
            )
        )
    }

    @Test
    fun socialMediaStrictBlock_blocksDuringFocusWithZeroEmergencyBypass() {
        val socialPkg = "com.instagram.android"
        ActivePolicyCache.grantLocalEmergencyPass(socialPkg, 999_999L)

        // Off-focus: social media is allowed
        val offFocus = PolicySnapshot(
            socialMediaBlockedPackages = setOf(socialPkg),
            isFocusWorkActive = false
        )
        assertEquals(BlockReason.NONE, AccessibilityMatchers.evaluatePackageBlock(socialPkg, offFocus, 1000L))

        // Active focus: strictly blocked EVEN IF an emergency pass exists
        val onFocus = offFocus.copy(isFocusWorkActive = true)
        assertEquals(
            BlockReason.SOCIAL_MEDIA_STRICT_BLOCK,
            AccessibilityMatchers.evaluatePackageBlock(socialPkg, onFocus, 1000L)
        )
    }
}
