package com.shivam.focus.ui.navigation

object FocusRoutes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val BLOCKS = "blocks"
    const val BLOCKS_VAULT = "blocks_vault"
    const val PLANNER = "planner"
    const val INSIGHTS = "insights"
    const val TIMER = "timer"
    const val SETTINGS = "settings"
    const val AFTER_FOCUS = "after_focus/{sessionId}/{aborted}/{durationSec}"

    fun afterFocus(sessionId: Long, aborted: Boolean, durationSec: Int): String =
        "after_focus/$sessionId/$aborted/$durationSec"
}
