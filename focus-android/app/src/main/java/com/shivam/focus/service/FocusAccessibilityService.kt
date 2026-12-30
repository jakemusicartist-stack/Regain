package com.shivam.focus.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.shivam.focus.engine.AccessibilityMatchers
import com.shivam.focus.engine.ActivePolicyCache
import com.shivam.focus.engine.BlockReason
import com.shivam.focus.engine.PolicySnapshot
import com.shivam.focus.ui.overlay.BlockOverlayActivity
import java.util.concurrent.ConcurrentHashMap

/**
 * Local OS enforcement engine.
 * Subscribes to TYPE_WINDOW_STATE_CHANGED | TYPE_WINDOW_CONTENT_CHANGED with 150ms per-package
 * debounce to detect blocked apps, Shorts/Reels, YouTube Study Mode violations, blocked websites,
 * split-screen/floating bypasses, Zen Mode violations, and uninstall tampering.
 */
class FocusAccessibilityService : AccessibilityService() {

    private val lastLaunchMap = ConcurrentHashMap<String, Long>()
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var cachedInstalledBrowsers: Set<String> = emptySet()
    @Volatile
    private var browsersCachedAtMs: Long = 0L

    private val exemptSystemPackages = hashSetOf(
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.server.telecom",
        "com.android.phone",
        "com.android.incallui",
        "com.android.systemui",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller"
    )

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val ev = event ?: return
        val pkg = ev.packageName?.toString() ?: return
        if (pkg == packageName) return

        val now = System.currentTimeMillis()
        if (ev.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            if (!AccessibilityMatchers.shouldProcessContentEvent(pkg, now, 150L)) {
                return
            }
        }

        val snapshot = ActivePolicyCache.snapshot

        // 0. Always allow active incoming/ongoing calls from ANY app (WhatsApp, Telegram, Discord, etc.)
        if (isActiveCallEvent(ev)) {
            return
        }

        // 1. Check split-screen / floating window bypass if enabled
        if (snapshot.blockSplitScreenFloating && snapshot.effectiveWorkBlockingActive) {
            checkSplitScreenAndFloating(snapshot, now)?.let { offendingPkg ->
                triggerOverlay(offendingPkg, BlockReason.SPLIT_SCREEN_FLOATING, now)
                return
            }
        }

        // 2. Check package-level block / daily limit / unsupported browser
        val discoveredBrowsers = getInstalledBrowserPackages(now)
        if (snapshot.effectiveBlockUnsupportedBrowsers &&
            discoveredBrowsers.contains(pkg) &&
            !AccessibilityMatchers.SUPPORTED_BROWSERS.contains(pkg)
        ) {
            triggerOverlay(pkg, BlockReason.UNSUPPORTED_BROWSER, now)
            return
        }
        val pkgReason = AccessibilityMatchers.evaluatePackageBlock(pkg, snapshot, now, packageName)
        if (pkgReason != BlockReason.NONE) {
            if (isShowingCallScreen()) return
            triggerOverlay(pkg, pkgReason, now)
            return
        }

        // 3. Check Zen Mode (allows Dialer/Emergency, Home launcher, SystemUI, Focus)
        if (snapshot.effectiveZenMode && !isZenExempt(pkg)) {
            if (isShowingCallScreen()) return
            triggerOverlay(pkg, BlockReason.APP_FOCUS_BLOCK, now, extraLabel = "Zen Mode Active")
            return
        }

        val root = rootInActiveWindow ?: return
        try {
            // 4. Uninstall / Device Admin tamper guard
            if (pkg == "com.android.settings" ||
                pkg == "com.android.packageinstaller" ||
                pkg == "com.google.android.packageinstaller"
            ) {
                val texts = ArrayList<String>(24)
                collectTexts(root, texts, maxNodes = 48)
                if (AccessibilityMatchers.isUninstallOrSettingsTamper(pkg, texts, snapshot)) {
                    performGlobalAction(GLOBAL_ACTION_HOME)
                    triggerOverlay(pkg, BlockReason.UNINSTALL_PROTECTION, now)
                    return
                }
            }

            // 5. YouTube Shorts & Study Mode inspection
            if (pkg == AccessibilityMatchers.YOUTUBE_PKG) {
                inspectYouTube(root, snapshot, now)
                return
            }

            // 6. Instagram / Facebook Reels inspection
            if (pkg == AccessibilityMatchers.INSTAGRAM_PKG || pkg == AccessibilityMatchers.FACEBOOK_PKG) {
                val quickIds = listOf(
                    "com.instagram.android:id/clips_viewer_view_pager",
                    "com.instagram.android:id/clips_video_container",
                    "com.facebook.katana:id/reels_viewer_root"
                ).filter { id -> root.findAccessibilityNodeInfosByViewId(id).isNotEmpty() }
                if (quickIds.isNotEmpty()) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    triggerOverlay(pkg, BlockReason.SHORTS_OR_REELS, now)
                    return
                }
                val viewIds = ArrayList<String>(36)
                val selectedTabs = ArrayList<String>(8)
                collectIdsAndSelectedTabs(root, viewIds, selectedTabs, maxNodes = 220)
                if (AccessibilityMatchers.isShortsOrReels(pkg, viewIds, selectedTabs, snapshot)) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    triggerOverlay(pkg, BlockReason.SHORTS_OR_REELS, now)
                    return
                }
            }

            // 7. Universal Browser URL + Search Query + Adult Page Inspection
            if (AccessibilityMatchers.SUPPORTED_BROWSERS.contains(pkg) || discoveredBrowsers.contains(pkg)) {
                val urlCandidate = findBrowserUrlText(root, pkg)
                if (!urlCandidate.isNullOrBlank()) {
                    val webReason = AccessibilityMatchers.evaluateBrowserUrl(urlCandidate, snapshot)
                    if (webReason != BlockReason.NONE) {
                        performGlobalAction(GLOBAL_ACTION_BACK)
                        triggerOverlay(pkg, webReason, now, extraLabel = urlCandidate, delayMs = 80L)
                        return
                    }
                }
                if (snapshot.blockAdultContent) {
                    val pageTexts = ArrayList<String>(48)
                    collectTexts(root, pageTexts, maxNodes = 90)
                    val pageReason = AccessibilityMatchers.evaluateBrowserPageTexts(pageTexts, snapshot)
                    if (pageReason != BlockReason.NONE) {
                        performGlobalAction(GLOBAL_ACTION_BACK)
                        triggerOverlay(pkg, pageReason, now, extraLabel = urlCandidate ?: pkg, delayMs = 80L)
                        return
                    }
                }
            }
        } finally {
            @Suppress("DEPRECATION")
            runCatching { root.recycle() }
        }
    }

    private fun inspectYouTube(root: AccessibilityNodeInfo, snapshot: PolicySnapshot, now: Long) {
        val quickShorts = snapshot.effectiveShortsBlocked && listOf(
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_watch_fragment_root",
            "com.google.android.youtube:id/reel_watch_player"
        ).any { id -> root.findAccessibilityNodeInfosByViewId(id).isNotEmpty() }

        if (quickShorts) {
            performGlobalAction(GLOBAL_ACTION_BACK)
            triggerOverlay(AccessibilityMatchers.YOUTUBE_PKG, BlockReason.SHORTS_OR_REELS, now, delayMs = 120L)
            return
        }

        val viewIds = ArrayList<String>(48)
        val selectedTabs = ArrayList<String>(10)
        val textById = HashMap<String, String>(24)
        val allTexts = ArrayList<String>(48)
        val allDescriptions = ArrayList<String>(48)

        traverseYouTubeTree(root, viewIds, selectedTabs, textById, allTexts, allDescriptions, maxNodes = 240)

        val hasWatchPlayer = viewIds.any {
            it.endsWith(":id/watch_player") || it.endsWith(":id/player_view")
        } || allDescriptions.any { it.equals("Video player", ignoreCase = true) }

        if (AccessibilityMatchers.isShortsOrReels(
                AccessibilityMatchers.YOUTUBE_PKG,
                viewIds,
                selectedTabs,
                snapshot,
                hasWatchPlayer = hasWatchPlayer
            )
        ) {
            performGlobalAction(GLOBAL_ACTION_BACK)
            triggerOverlay(AccessibilityMatchers.YOUTUBE_PKG, BlockReason.SHORTS_OR_REELS, now, delayMs = 120L)
            return
        }

        if (!snapshot.effectiveYtStudyMode) return

        val isOnHome = selectedTabs.any { it.equals("Home", ignoreCase = true) }
        val isOnAllowedNav = selectedTabs.any { tab ->
            tab.equals("Subscriptions", ignoreCase = true) ||
                tab.equals("Library", ignoreCase = true) ||
                tab.equals("You", ignoreCase = true)
        } || viewIds.any { it.endsWith(":id/search_edit_text") }

        val idTitle = textById["com.google.android.youtube:id/title"]
            ?: textById["com.google.android.youtube:id/watch_title"]
        val idChannels = listOfNotNull(
            textById["com.google.android.youtube:id/channel_name"],
            textById["com.google.android.youtube:id/owner_title"],
            textById["com.google.android.youtube:id/author"]
        )
        val extracted = AccessibilityMatchers.extractYouTubeWatchMetadata(
            viewIds = viewIds,
            allTexts = allTexts,
            allDescriptions = allDescriptions,
            idTitle = idTitle,
            idChannels = idChannels
        )
        val videoTitle = extracted.videoTitle
        val channelCandidates = extracted.channelCandidates.ifEmpty { allTexts.take(10) }

        val reason = AccessibilityMatchers.evaluateYouTubeStudyMode(
            snapshot = snapshot,
            videoTitle = videoTitle,
            channelCandidates = channelCandidates,
            isOnHomeFeed = isOnHome,
            isOnAllowedNavSection = isOnAllowedNav
        )

        if (reason != BlockReason.NONE) {
            val candidateChannel = channelCandidates.firstOrNull {
                it.isNotBlank() && it != videoTitle && it.length in 2..48
            }
            if (reason == BlockReason.YOUTUBE_DISTRACTION) {
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
            triggerOverlay(
                packageName = AccessibilityMatchers.YOUTUBE_PKG,
                reason = reason,
                now = now,
                extraLabel = videoTitle,
                candidateChannel = candidateChannel,
                delayMs = if (reason == BlockReason.YOUTUBE_DISTRACTION) 120L else 0L
            )
        }
    }

    private fun checkSplitScreenAndFloating(snapshot: PolicySnapshot, now: Long): String? {
        val currentWindows = windows ?: return null
        val blocked = snapshot.activeBlockedPackageSet
        for (win in currentWindows) {
            if (win.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val root = win.root ?: continue
            val winPkg = root.packageName?.toString()
            @Suppress("DEPRECATION")
            runCatching { root.recycle() }
            if (!winPkg.isNullOrBlank() && winPkg != packageName) {
                if (blocked.contains(winPkg) && !ActivePolicyCache.isEmergencyUnlocked(winPkg, now)) {
                    return winPkg
                }
                val inSplitOrFreeform = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    currentWindows.count { it.type == AccessibilityWindowInfo.TYPE_APPLICATION } > 1
                } else false
                if (inSplitOrFreeform && (AccessibilityMatchers.KNOWN_OTHER_BROWSERS.contains(winPkg) ||
                        winPkg == AccessibilityMatchers.YOUTUBE_PKG ||
                        winPkg == AccessibilityMatchers.INSTAGRAM_PKG)
                ) {
                    return winPkg
                }
            }
        }
        return null
    }

    private fun isActiveCallEvent(ev: AccessibilityEvent): Boolean {
        val pkg = ev.packageName?.toString().orEmpty()
        if (exemptSystemPackages.contains(pkg)) return true
        val cls = ev.className?.toString()?.lowercase().orEmpty()
        return cls.contains("voipactivity") ||
            cls.contains("incall") ||
            cls.contains("incomingcall") ||
            cls.contains("callactivity") ||
            cls.contains("videocall") ||
            cls.contains("voicecall")
    }

    private fun isShowingCallScreen(): Boolean {
        val root = rootInActiveWindow ?: return false
        return try {
            val texts = ArrayList<String>(24)
            collectTexts(root, texts, maxNodes = 48)
            val joined = texts.joinToString(" ").lowercase()
            val hasAnswerDecline = (joined.contains("decline") || joined.contains("reject")) &&
                (joined.contains("answer") || joined.contains("accept"))
            val hasInCallControls = (joined.contains("end call") || joined.contains("hang up")) &&
                (joined.contains("mute") || joined.contains("speaker"))
            val hasCallingHeader = joined.contains("incoming voice call") ||
                joined.contains("incoming video call") ||
                joined.contains("whatsapp voice call") ||
                joined.contains("whatsapp video call") ||
                joined.contains("ongoing call")
            hasAnswerDecline || hasInCallControls || hasCallingHeader
        } finally {
            @Suppress("DEPRECATION")
            runCatching { root.recycle() }
        }
    }

    private fun isZenExempt(pkg: String): Boolean {
        if (exemptSystemPackages.contains(pkg)) return true
        if (pkg.contains("launcher") || pkg.contains("inputmethod") || pkg.contains("keyboard")) return true
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolveInfo = packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        if (resolveInfo?.activityInfo?.packageName == pkg) return true
        return false
    }

    private fun getInstalledBrowserPackages(now: Long): Set<String> {
        if (now - browsersCachedAtMs < 60_000L && cachedInstalledBrowsers.isNotEmpty()) {
            return cachedInstalledBrowsers
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            } else {
                @Suppress("DEPRECATION")
                packageManager.queryIntentActivities(intent, 0)
            }
        }.getOrDefault(emptyList())
        val pkgs = resolved.mapNotNull { it.activityInfo?.packageName }
            .filter { it.isNotBlank() && it != packageName }
            .toHashSet()
        cachedInstalledBrowsers = pkgs
        browsersCachedAtMs = now
        return pkgs
    }

    private fun findBrowserUrlText(root: AccessibilityNodeInfo, pkg: String): String? {
        val directIds = listOf(
            "$pkg:id/url_bar",
            "$pkg:id/location_bar_edit_text",
            "$pkg:id/url_field",
            "$pkg:id/mozac_browser_toolbar_url_view",
            "$pkg:id/search_box_text",
            "$pkg:id/omnibox_text_field",
            "$pkg:id/address_bar_edit_text"
        )
        for (id in directIds) {
            val matches = root.findAccessibilityNodeInfosByViewId(id)
            for (node in matches) {
                val txt = node.text?.toString()?.trim().orEmpty()
                if (txt.isNotEmpty() && (
                        AccessibilityMatchers.normalizeHost(txt) != null ||
                            AccessibilityMatchers.containsAdultSignal(txt)
                        )
                ) {
                    return txt
                }
            }
        }
        val queue = ArrayDeque<AccessibilityNodeInfo>(64)
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 220) {
            val node = queue.removeFirst()
            visited++
            val id = node.viewIdResourceName.orEmpty().lowercase()
            val text = node.text?.toString()?.trim().orEmpty()
            if (text.isNotEmpty() && (
                    id.contains("url") ||
                        id.contains("location_bar") ||
                        id.contains("address") ||
                        id.contains("omnibox") ||
                        id.contains("search_box_text") ||
                        node.className == "android.widget.EditText"
                    )
            ) {
                if (AccessibilityMatchers.normalizeHost(text) != null ||
                    AccessibilityMatchers.containsAdultSignal(text)
                ) {
                    return text
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun collectTexts(root: AccessibilityNodeInfo, out: MutableList<String>, maxNodes: Int) {
        val queue = ArrayDeque<AccessibilityNodeInfo>(maxNodes)
        queue.add(root)
        var count = 0
        while (queue.isNotEmpty() && count < maxNodes) {
            val node = queue.removeFirst()
            count++
            node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
            node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
    }

    private fun collectIdsAndSelectedTabs(
        root: AccessibilityNodeInfo,
        viewIds: MutableList<String>,
        selectedTabs: MutableList<String>,
        maxNodes: Int
    ) {
        val queue = ArrayDeque<AccessibilityNodeInfo>(maxNodes)
        queue.add(root)
        var count = 0
        while (queue.isNotEmpty() && count < maxNodes) {
            val node = queue.removeFirst()
            count++
            node.viewIdResourceName?.let { viewIds.add(it) }
            if (node.isSelected) {
                val desc = node.contentDescription?.toString() ?: node.text?.toString()
                if (!desc.isNullOrBlank()) selectedTabs.add(desc)
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
    }

    private fun traverseYouTubeTree(
        root: AccessibilityNodeInfo,
        viewIds: MutableList<String>,
        selectedTabs: MutableList<String>,
        textById: MutableMap<String, String>,
        allTexts: MutableList<String>,
        allDescriptions: MutableList<String>,
        maxNodes: Int
    ) {
        val queue = ArrayDeque<AccessibilityNodeInfo>(maxNodes)
        queue.add(root)
        var count = 0
        while (queue.isNotEmpty() && count < maxNodes) {
            val node = queue.removeFirst()
            count++
            val vid = node.viewIdResourceName
            val txt = node.text?.toString()?.trim()
            val desc = node.contentDescription?.toString()?.trim()
            if (!vid.isNullOrBlank()) {
                viewIds.add(vid)
                if (!txt.isNullOrBlank()) textById.putIfAbsent(vid, txt)
            }
            if (!txt.isNullOrBlank()) allTexts.add(txt)
            if (!desc.isNullOrBlank()) allDescriptions.add(desc)
            if (node.isSelected) {
                val selLabel = desc ?: txt
                if (!selLabel.isNullOrBlank()) selectedTabs.add(selLabel)
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
    }

    private fun triggerOverlay(
        packageName: String,
        reason: BlockReason,
        now: Long,
        extraLabel: String? = null,
        candidateChannel: String? = null,
        delayMs: Long = 0L
    ) {
        val key = "$packageName:${reason.name}"
        val last = lastLaunchMap[key] ?: 0L
        if (now - last < 900L) return
        lastLaunchMap[key] = now

        val intent = Intent(this, BlockOverlayActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(BlockOverlayActivity.EXTRA_PACKAGE, packageName)
            putExtra(BlockOverlayActivity.EXTRA_REASON, reason.name)
            putExtra(BlockOverlayActivity.EXTRA_LABEL, extraLabel.orEmpty())
            putExtra(BlockOverlayActivity.EXTRA_CHANNEL_CANDIDATE, candidateChannel.orEmpty())
        }
        if (delayMs > 0L) {
            mainHandler.postDelayed({ runCatching { startActivity(intent) } }, delayMs)
        } else {
            startActivity(intent)
        }
    }

    override fun onInterrupt() = Unit
}
