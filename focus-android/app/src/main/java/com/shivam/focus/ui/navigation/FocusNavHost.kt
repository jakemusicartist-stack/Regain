package com.shivam.focus.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.shivam.focus.FocusApplication
import com.shivam.focus.service.FocusTimerStateHolder
import com.shivam.focus.ui.blocks.BlocksScreen
import com.shivam.focus.ui.home.HomeScreen
import com.shivam.focus.ui.insights.InsightsScreen
import com.shivam.focus.ui.onboarding.OnboardingFlowScreen
import com.shivam.focus.ui.planner.PlannerScreen
import com.shivam.focus.ui.settings.SettingsScreen
import com.shivam.focus.ui.theme.FocusColors
import com.shivam.focus.ui.theme.FocusMotion
import com.shivam.focus.ui.theme.LocalCanvasColor
import com.shivam.focus.ui.timer.AfterFocusScreen
import com.shivam.focus.ui.timer.FocusTimerScreen

@Composable
fun FocusNavHost(
    onboardingCompleted: Boolean,
    openTimerDirectly: Boolean
) {
    val navController = rememberNavController()
    val repo = remember { FocusApplication.instance.container.repository }
    val unreadCount by repo.unreadNotificationCount.collectAsStateWithLifecycle(initialValue = 0)
    val timerLive by FocusTimerStateHolder.state.collectAsStateWithLifecycle()

    var handledCompletedEventId by remember { mutableLongStateOf(timerLive.lastCompletedEventId) }
    LaunchedEffect(timerLive.lastCompletedEventId) {
        if (timerLive.lastCompletedEventId > handledCompletedEventId && timerLive.lastCompletedEventId > 0L) {
            handledCompletedEventId = timerLive.lastCompletedEventId
            val sid = timerLive.lastSessionId ?: 0L
            navController.navigate(
                FocusRoutes.afterFocus(sid, timerLive.lastSessionAborted, timerLive.lastSessionDurationSec)
            )
        }
    }

    LaunchedEffect(openTimerDirectly) {
        if (openTimerDirectly && onboardingCompleted) {
            navController.navigate(FocusRoutes.TIMER)
        }
    }

    val startDest = remember { if (onboardingCompleted) FocusRoutes.HOME else FocusRoutes.ONBOARDING }
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = currentRoute in setOf(
        FocusRoutes.HOME,
        FocusRoutes.BLOCKS,
        FocusRoutes.BLOCKS_VAULT,
        FocusRoutes.PLANNER,
        FocusRoutes.INSIGHTS
    )

    Scaffold(
        containerColor = LocalCanvasColor.current,
        bottomBar = {
            if (showBottomBar) {
                val items = listOf(
                    Triple(FocusRoutes.HOME, "Home", Icons.Rounded.Home),
                    Triple(FocusRoutes.BLOCKS, "Blocks", Icons.Rounded.Shield),
                    Triple(FocusRoutes.PLANNER, "Planner", Icons.Rounded.CalendarMonth),
                    Triple(FocusRoutes.INSIGHTS, "Insights", Icons.Rounded.Insights)
                )
                val dockShape = RoundedCornerShape(28.dp)
                val rimBorder = Brush.verticalGradient(
                    colors = listOf(Color(0x2BFFFFFF), Color(0x0DFFFFFF))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(16.dp, dockShape, ambientColor = Color.Black, spotColor = Color.Black)
                            .clip(dockShape)
                            .background(Color(0xF2101411))
                            .border(0.9.dp, rimBorder, dockShape)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEach { (route, label, icon) ->
                            val selected = currentRoute == route
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.12f else 1f,
                                animationSpec = FocusMotion.tactileSpring(),
                                label = "navIconScale"
                            )
                            val pillBg by animateColorAsState(
                                targetValue = if (selected) FocusColors.AccentPrimaryDim else Color.Transparent,
                                animationSpec = FocusMotion.microTween(),
                                label = "navPillBg"
                            )
                            val itemTint by animateColorAsState(
                                targetValue = if (selected) FocusColors.AccentPrimary else FocusColors.TextSecondary,
                                animationSpec = FocusMotion.microTween(),
                                label = "navTint"
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(pillBg)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = androidx.compose.material3.ripple()
                                    ) {
                                        navController.navigate(route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                    .padding(vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                                ) {
                                    if (route == FocusRoutes.BLOCKS && unreadCount > 0) {
                                        val badgeLabel = if (unreadCount > 99) "99+" else "$unreadCount"
                                        BadgedBox(
                                            badge = {
                                                Badge(
                                                    containerColor = FocusColors.AccentPrimary,
                                                    contentColor = FocusColors.CtaWhiteContent
                                                ) {
                                                    Text(badgeLabel)
                                                }
                                            }
                                        ) {
                                            Icon(icon, label, tint = itemTint, modifier = Modifier.size(22.dp))
                                        }
                                    } else {
                                        Icon(icon, label, tint = itemTint, modifier = Modifier.size(22.dp))
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = itemTint
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            NavHost(
                navController = navController,
                startDestination = startDest,
                enterTransition = {
                    fadeIn(tween(240, easing = FocusMotion.CrispBezier)) +
                        scaleIn(initialScale = 0.982f, animationSpec = tween(260, easing = FocusMotion.CrispBezier))
                },
                exitTransition = {
                    fadeOut(tween(170, easing = FocusMotion.Easing)) +
                        scaleOut(targetScale = 0.988f, animationSpec = tween(170))
                },
                popEnterTransition = {
                    fadeIn(tween(240, easing = FocusMotion.CrispBezier)) +
                        scaleIn(initialScale = 0.982f, animationSpec = tween(260, easing = FocusMotion.CrispBezier))
                },
                popExitTransition = {
                    fadeOut(tween(170, easing = FocusMotion.Easing)) +
                        scaleOut(targetScale = 0.988f, animationSpec = tween(170))
                }
            ) {
                composable(FocusRoutes.ONBOARDING) {
                    OnboardingFlowScreen(
                        onFinished = {
                            navController.navigate(FocusRoutes.HOME) {
                                popUpTo(FocusRoutes.ONBOARDING) { inclusive = true }
                            }
                        }
                    )
                }
                composable(FocusRoutes.HOME) {
                    HomeScreen(
                        onOpenTimer = { navController.navigate(FocusRoutes.TIMER) },
                        onOpenBlocks = { navController.navigate(FocusRoutes.BLOCKS) },
                        onOpenPlanner = { navController.navigate(FocusRoutes.PLANNER) },
                        onOpenSettings = { navController.navigate(FocusRoutes.SETTINGS) }
                    )
                }
                composable(FocusRoutes.BLOCKS) { BlocksScreen(initialSubTab = 0) }
                composable(FocusRoutes.BLOCKS_VAULT) { BlocksScreen(initialSubTab = 3) }
                composable(FocusRoutes.PLANNER) { PlannerScreen() }
                composable(FocusRoutes.INSIGHTS) {
                    InsightsScreen(onOpenTimer = { navController.navigate(FocusRoutes.TIMER) })
                }
                composable(FocusRoutes.TIMER) {
                    FocusTimerScreen(onBack = { navController.popBackStack() })
                }
                composable(FocusRoutes.SETTINGS) {
                    SettingsScreen(onBack = { navController.popBackStack() })
                }
                composable(
                    route = FocusRoutes.AFTER_FOCUS,
                    arguments = listOf(
                        navArgument("sessionId") { type = NavType.LongType },
                        navArgument("aborted") { type = NavType.BoolType },
                        navArgument("durationSec") { type = NavType.IntType }
                    )
                ) { entry ->
                    AfterFocusScreen(
                        sessionId = entry.arguments?.getLong("sessionId") ?: 0L,
                        aborted = entry.arguments?.getBoolean("aborted") ?: false,
                        durationSec = entry.arguments?.getInt("durationSec") ?: 0,
                        sessionStartMs = timerLive.lastSessionStartMs,
                        onOpenVault = {
                            navController.navigate(FocusRoutes.BLOCKS_VAULT) {
                                popUpTo(FocusRoutes.HOME) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        onDone = {
                            navController.navigate(FocusRoutes.HOME) {
                                popUpTo(FocusRoutes.HOME) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    )
                }
            }
        }
    }
}
