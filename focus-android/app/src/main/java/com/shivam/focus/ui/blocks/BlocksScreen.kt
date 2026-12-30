package com.shivam.focus.ui.blocks

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shivam.focus.FocusApplication
import com.shivam.focus.data.db.BlockedAppRuleEntity
import com.shivam.focus.data.db.WebsiteRuleMode
import com.shivam.focus.data.prefs.FocusSettingsState
import com.shivam.focus.engine.InstalledAppItem
import com.shivam.focus.engine.UsageStatsHelper
import com.shivam.focus.service.FocusDeviceAdminReceiver
import com.shivam.focus.ui.components.AmbientTopAura
import com.shivam.focus.ui.components.AppIconAvatar
import com.shivam.focus.ui.components.ChromeWebGlyph
import com.shivam.focus.ui.components.InstagramGlyph
import com.shivam.focus.ui.components.RegainInputField
import com.shivam.focus.ui.components.RegainPillChip
import com.shivam.focus.ui.components.RegainSwitch
import com.shivam.focus.ui.components.TelemetryCard
import com.shivam.focus.ui.components.TelemetryPillButton
import com.shivam.focus.ui.components.YouTubeGlyph
import com.shivam.focus.ui.components.YouTubeShortsGlyph
import com.shivam.focus.ui.theme.FocusColors
import com.shivam.focus.ui.theme.FocusMotion
import com.shivam.focus.ui.theme.LocalCanvasColor
import com.shivam.focus.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlocksScreen(initialSubTab: Int = 0) {
    val context = LocalContext.current
    val repo = remember { FocusApplication.instance.container.repository }
    val scope = rememberCoroutineScope()

    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = FocusSettingsState())
    val blockedRules by repo.blockedApps.collectAsStateWithLifecycle(initialValue = emptyList())
    val websites by repo.websites.collectAsStateWithLifecycle(initialValue = emptyList())
    val allowedChannels by repo.allowedChannels.collectAsStateWithLifecycle(initialValue = emptyList())
    val notifications by repo.blockedNotifications.collectAsStateWithLifecycle(initialValue = emptyList())

    var installedApps by remember { mutableStateOf<List<InstalledAppItem>>(emptyList()) }
    var isLoadingApps by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) { UsageStatsHelper.getLaunchableApps(context) }
        isLoadingApps = false
    }

    var subTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab.coerceIn(0, 4)) }
    val tabs = listOf("Apps", "YouTube", "Web", "Vault", "Strict")
    val canvas = LocalCanvasColor.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvas)
    ) {
        AmbientTopAura()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text("Blocks", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    RegainPillChip(
                        text = label,
                        selected = subTab == idx,
                        onClick = { subTab = idx }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            AnimatedContent(
                targetState = subTab,
                transitionSpec = {
                    val forward = targetState >= initialState
                    (fadeIn(tween(220, easing = FocusMotion.CrispBezier)) +
                        slideInHorizontally(tween(240, easing = FocusMotion.CrispBezier)) { w ->
                            if (forward) w / 8 else -w / 8
                        }) togetherWith
                        (fadeOut(tween(150)) +
                            slideOutHorizontally(tween(170)) { w ->
                                if (forward) -w / 10 else w / 10
                            })
                },
                label = "blocksSubTab"
            ) { activeTab ->
                when (activeTab) {
                    0 -> AppsAndLimitsTab(
                        installedApps = installedApps,
                        isLoading = isLoadingApps,
                        rules = blockedRules,
                        onUpsertRule = { rule -> scope.launch { repo.upsertBlockedApp(rule) } }
                    )
                    1 -> YouTubeAndShortsTab(
                        settings = settings,
                        channels = allowedChannels,
                        onUpdateSettings = { fn -> scope.launch { repo.updateSettings(fn) } },
                        onAddChannel = { name -> scope.launch { repo.addAllowedYouTubeChannel(name) } },
                        onDeleteChannel = { key -> scope.launch { repo.deleteAllowedYouTubeChannel(key) } }
                    )
                    2 -> WebsitesTab(
                        settings = settings,
                        websites = websites,
                        onUpdateSettings = { fn -> scope.launch { repo.updateSettings(fn) } },
                        onAddDomain = { domain, mode -> scope.launch { repo.upsertWebsite(domain, mode) } },
                        onDeleteDomain = { domain -> scope.launch { repo.deleteWebsite(domain) } }
                    )
                    3 -> NotificationsInboxTab(
                        settings = settings,
                        notifications = notifications,
                        onUpdateSettings = { fn -> scope.launch { repo.updateSettings(fn) } },
                        onMarkRead = { scope.launch { repo.markNotificationsRead() } },
                        onClear = { scope.launch { repo.clearNotifications() } }
                    )
                    else -> StrictGuardTab(
                        context = context,
                        settings = settings,
                        onUpdateSettings = { fn -> scope.launch { repo.updateSettings(fn) } }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppsAndLimitsTab(
    installedApps: List<InstalledAppItem>,
    isLoading: Boolean,
    rules: List<BlockedAppRuleEntity>,
    onUpsertRule: (BlockedAppRuleEntity) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filterMode by remember { mutableIntStateOf(0) } // 0=All, 1=Social, 2=Blocked
    val ruleMap = remember(rules) { rules.associateBy { it.packageName } }
    val socialCount = remember(installedApps, ruleMap) {
        installedApps.count { (ruleMap[it.packageName]?.category ?: it.category).equals("social_media", ignoreCase = true) }
    }
    val blockedCount = remember(installedApps, ruleMap) {
        installedApps.count {
            val r = ruleMap[it.packageName]
            r?.blockDuringFocus == true || r?.category.equals("social_media", ignoreCase = true)
        }
    }
    val filtered = remember(installedApps, search, filterMode, ruleMap) {
        installedApps.filter { app ->
            val matchesSearch = search.isBlank() ||
                app.appName.contains(search, ignoreCase = true) ||
                app.packageName.contains(search, ignoreCase = true)
            val rule = ruleMap[app.packageName]
            val isSocial = (rule?.category ?: app.category).equals("social_media", ignoreCase = true)
            val isBlocked = rule?.blockDuringFocus == true || isSocial
            val matchesFilter = when (filterMode) {
                1 -> isSocial
                2 -> isBlocked
                else -> true
            }
            matchesSearch && matchesFilter
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            RegainInputField(
                value = search,
                onValueChange = { search = it },
                placeholder = "Search apps...",
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RegainPillChip("All (${installedApps.size})", filterMode == 0, { filterMode = 0 }, textStyle = MaterialTheme.typography.labelSmall)
                RegainPillChip("Social ($socialCount)", filterMode == 1, { filterMode = 1 }, accentColor = FocusColors.AccentWarning, textStyle = MaterialTheme.typography.labelSmall)
                RegainPillChip("Blocked ($blockedCount)", filterMode == 2, { filterMode = 2 }, textStyle = MaterialTheme.typography.labelSmall)
            }
        }
        item {
            val scope = rememberCoroutineScope()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RegainPillChip(
                    text = "10m Fun Limit • Social & Video",
                    selected = true,
                    onClick = {
                        scope.launch {
                            val funCategories = setOf("distracting", "social_media", "video", "games")
                            installedApps.filter { app ->
                                app.category.lowercase() in funCategories ||
                                    app.packageName.contains("instagram") ||
                                    app.packageName.contains("youtube") ||
                                    app.packageName.contains("snapchat") ||
                                    app.packageName.contains("reddit")
                            }.forEach { app ->
                                val existing = ruleMap[app.packageName] ?: BlockedAppRuleEntity(
                                    packageName = app.packageName,
                                    appName = app.appName,
                                    category = app.category
                                )
                                onUpsertRule(existing.copy(dailyLimitMinutes = 10))
                            }
                            FocusApplication.instance.refreshDailyUsageLimits()
                        }
                    },
                    textStyle = MaterialTheme.typography.labelSmall
                )
            }
        }
        if (isLoading) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        color = FocusColors.AccentPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("Loading installed apps…", color = FocusColors.TextSecondary)
                }
            }
        } else if (filtered.isEmpty()) {
            item {
                Text(
                    text = if (search.isBlank()) "No apps found on this device." else "No apps match \"$search\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FocusColors.TextSecondary,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }
        }
        items(filtered, key = { it.packageName }) { app ->
            val currentRule = ruleMap[app.packageName] ?: BlockedAppRuleEntity(
                packageName = app.packageName,
                appName = app.appName,
                category = app.category
            )
            val isSocial = currentRule.category.equals("social_media", ignoreCase = true)
            TelemetryCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (isSocial) FocusColors.AccentWarning.copy(alpha = 0.45f) else FocusColors.BorderHairline
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        AppIconAvatar(packageName = app.packageName, appName = app.appName, size = 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(app.appName, style = MaterialTheme.typography.titleMedium)
                            val meta = buildList {
                                if (isSocial) add("Social • Strict during study")
                                if (currentRule.dailyLimitMinutes > 0) add("${currentRule.usedTodayMinutes}m / ${currentRule.dailyLimitMinutes}m")
                            }.joinToString(" · ")
                            if (meta.isNotEmpty()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = if (isSocial) FocusColors.AccentWarning else FocusColors.AccentPrimary
                                )
                            }
                        }
                    }
                    RegainSwitch(
                        checked = currentRule.blockDuringFocus || isSocial,
                        onCheckedChange = { checked ->
                            val nextCategory = if (!checked && isSocial) "other" else currentRule.category
                            onUpsertRule(currentRule.copy(blockDuringFocus = checked, category = nextCategory))
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val limitScope = rememberCoroutineScope()
                    RegainPillChip(
                        text = if (isSocial) "Social ★" else "+ Social",
                        selected = isSocial,
                        accentColor = FocusColors.AccentWarning,
                        onClick = {
                            onUpsertRule(
                                currentRule.copy(
                                    category = if (isSocial) "other" else "social_media",
                                    blockDuringFocus = if (!isSocial) true else currentRule.blockDuringFocus,
                                    blockNotifications = if (!isSocial) true else currentRule.blockNotifications
                                )
                            )
                        },
                        textStyle = MaterialTheme.typography.labelSmall
                    )
                    listOf(0 to "Off", 10 to "10m", 15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h").forEach { (mins, label) ->
                        RegainPillChip(
                            text = label,
                            selected = currentRule.dailyLimitMinutes == mins,
                            onClick = {
                                onUpsertRule(currentRule.copy(dailyLimitMinutes = mins))
                                if (mins > 0) {
                                    limitScope.launch { FocusApplication.instance.refreshDailyUsageLimits() }
                                }
                            },
                            textStyle = MaterialTheme.typography.labelSmall.tabular()
                        )
                    }
                    RegainPillChip(
                        text = "Mute",
                        selected = currentRule.blockNotifications,
                        onClick = { onUpsertRule(currentRule.copy(blockNotifications = !currentRule.blockNotifications)) },
                        textStyle = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun YouTubeAndShortsTab(
    settings: FocusSettingsState,
    channels: List<com.shivam.focus.data.db.AllowedYouTubeChannelEntity>,
    onUpdateSettings: ((FocusSettingsState) -> FocusSettingsState) -> Unit,
    onAddChannel: (String) -> Unit,
    onDeleteChannel: (String) -> Unit
) {
    var channelInput by remember { mutableStateOf("") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                IconToggleRow("Block YouTube Shorts", settings.blockYoutubeShorts, { YouTubeShortsGlyph(26.dp) }) {
                    onUpdateSettings { s -> s.copy(blockYoutubeShorts = it) }
                }
                Spacer(Modifier.height(10.dp))
                IconToggleRow("Block Instagram Reels", settings.blockInstagramReels, { InstagramGlyph(26.dp) }) {
                    onUpdateSettings { s -> s.copy(blockInstagramReels = it) }
                }
                Spacer(Modifier.height(10.dp))
                IconToggleRow("YouTube Study Mode", settings.youtubeStudyMode, { YouTubeGlyph(26.dp) }) {
                    onUpdateSettings { s -> s.copy(youtubeStudyMode = it) }
                }
                Spacer(Modifier.height(10.dp))
                IconToggleRow("Hide YouTube Home Feed", settings.blockYoutubeHome, { YouTubeGlyph(26.dp) }) {
                    onUpdateSettings { s -> s.copy(blockYoutubeHome = it) }
                }
            }
        }
        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("Allowed Study Channels", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RegainInputField(
                        value = channelInput,
                        onValueChange = { channelInput = it },
                        placeholder = "Channel name",
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (channelInput.isNotBlank()) {
                                onAddChannel(channelInput.trim())
                                channelInput = ""
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Add, "Add channel", tint = FocusColors.AccentPrimary)
                    }
                }
            }
        }
        items(channels, key = { it.channelKey }) { ch ->
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(ch.displayName, style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { onDeleteChannel(ch.channelKey) }) {
                        Icon(Icons.Rounded.Delete, "Remove", tint = FocusColors.StateBlocked)
                    }
                }
            }
        }
    }
}

@Composable
private fun WebsitesTab(
    settings: FocusSettingsState,
    websites: List<com.shivam.focus.data.db.BlockedWebsiteEntity>,
    onUpdateSettings: ((FocusSettingsState) -> FocusSettingsState) -> Unit,
    onAddDomain: (String, String) -> Unit,
    onDeleteDomain: (String) -> Unit
) {
    var domainInput by remember { mutableStateOf("") }
    var ruleMode by remember { mutableStateOf(WebsiteRuleMode.BLOCK) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                IconToggleRow("Adult Content Filter", settings.blockAdultContent, { ChromeWebGlyph(26.dp) }) {
                    onUpdateSettings { s -> s.copy(blockAdultContent = it) }
                }
                Spacer(Modifier.height(10.dp))
                IconToggleRow("Study Allowlist Mode", settings.browserStudyMode, { ChromeWebGlyph(26.dp) }) {
                    onUpdateSettings { s -> s.copy(browserStudyMode = it) }
                }
                Spacer(Modifier.height(10.dp))
                IconToggleRow("Block Other Browsers", settings.blockUnsupportedBrowsers, { ChromeWebGlyph(26.dp) }) {
                    onUpdateSettings { s -> s.copy(blockUnsupportedBrowsers = it) }
                }
            }
        }
        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RegainPillChip(
                        text = "Block",
                        selected = ruleMode == WebsiteRuleMode.BLOCK,
                        onClick = { ruleMode = WebsiteRuleMode.BLOCK },
                        accentColor = FocusColors.StateBlocked
                    )
                    RegainPillChip(
                        text = "Study Allow",
                        selected = ruleMode == WebsiteRuleMode.ALLOW_STUDY,
                        onClick = { ruleMode = WebsiteRuleMode.ALLOW_STUDY }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RegainInputField(
                        value = domainInput,
                        onValueChange = { domainInput = it },
                        placeholder = "domain.com",
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (domainInput.isNotBlank()) {
                                onAddDomain(domainInput.trim(), ruleMode.name)
                                domainInput = ""
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Add, "Add domain", tint = FocusColors.AccentPrimary)
                    }
                }
            }
        }
        items(websites, key = { it.domain }) { site ->
            val isBlock = site.mode == WebsiteRuleMode.BLOCK.name
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(site.domain, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (isBlock) "Blocked" else "Study",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isBlock) FocusColors.StateBlocked else FocusColors.StateSuccess
                        )
                    }
                    IconButton(onClick = { onDeleteDomain(site.domain) }) {
                        Icon(Icons.Rounded.Delete, "Delete", tint = FocusColors.TextMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationsInboxTab(
    settings: FocusSettingsState,
    notifications: List<com.shivam.focus.data.db.BlockedNotificationEntity>,
    onUpdateSettings: ((FocusSettingsState) -> FocusSettingsState) -> Unit,
    onMarkRead: () -> Unit,
    onClear: () -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                SettingToggleRow("Silence During Focus", null, settings.blockNotificationsGlobal) {
                    onUpdateSettings { s -> s.copy(blockNotificationsGlobal = it) }
                }
                if (notifications.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(onClick = onMarkRead) { Text("Mark Read", color = FocusColors.AccentPrimary) }
                        TextButton(onClick = onClear) { Text("Clear", color = FocusColors.StateBlocked) }
                    }
                }
            }
        }
        items(notifications, key = { it.id }) { item ->
            TelemetryCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (!item.isRead) FocusColors.AccentPrimary.copy(alpha = 0.45f) else FocusColors.BorderHairline
            ) {
                Text(item.appName, style = MaterialTheme.typography.labelSmall, color = FocusColors.AccentPrimary)
                Spacer(Modifier.height(2.dp))
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                if (item.content.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(item.content, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun StrictGuardTab(
    context: Context,
    settings: FocusSettingsState,
    onUpdateSettings: ((FocusSettingsState) -> FocusSettingsState) -> Unit
) {
    val dpm = remember(context) { context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager }
    val adminComp = remember(context) { ComponentName(context, FocusDeviceAdminReceiver::class.java) }
    var refreshTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val isAdminActive = remember(refreshTick) { dpm.isAdminActive(adminComp) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TelemetryCard(modifier = Modifier.fillMaxWidth()) {
            SettingToggleRow("Default Strict Lock", null, settings.strictModeDefault) {
                onUpdateSettings { s -> s.copy(strictModeDefault = it) }
            }
            Spacer(Modifier.height(10.dp))
            SettingToggleRow("Multi-Window Guard", null, settings.blockSplitScreenFloating) {
                onUpdateSettings { s -> s.copy(blockSplitScreenFloating = it) }
            }
            Spacer(Modifier.height(10.dp))
            SettingToggleRow("Uninstall Guard", null, settings.uninstallProtection) {
                onUpdateSettings { s -> s.copy(uninstallProtection = it) }
            }
        }
        TelemetryPillButton(
            text = if (isAdminActive) "Disable Device Admin" else "Enable Device Admin",
            containerColor = if (isAdminActive) FocusColors.SurfaceElevated else FocusColors.CtaWhite,
            contentColor = if (isAdminActive) FocusColors.AccentWarning else FocusColors.CtaWhiteContent,
            onClick = {
                if (isAdminActive) {
                    runCatching { dpm.removeActiveAdmin(adminComp) }
                    refreshTick++
                } else {
                    val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                        putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComp)
                        putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Prevents accidental uninstallation.")
                    }
                    context.startActivity(intent)
                }
            }
        )
    }
}

@Composable
fun IconToggleRow(
    title: String,
    checked: Boolean,
    icon: @Composable () -> Unit,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            icon()
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.width(12.dp))
        RegainSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun SettingToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.width(12.dp))
        RegainSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
