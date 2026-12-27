package com.shivam.focus.data.coach

import com.shivam.focus.data.db.CoachPromptEntity

/**
 * Clean-room local contextual coaching prompts categorized by app type,
 * usage intensity, and time of day—zero network calls required.
 */
object LocalCoachSeed {
    fun defaultPrompts(): List<CoachPromptEntity> = listOf(
        // Morning / action
        CoachPromptEntity(category = "action", appType = "", usageBucket = "", timeOfDayBucket = "morning", message = "Your morning energy sets the trajectory for today. Lock in 25 minutes before opening any feed."),
        CoachPromptEntity(category = "action", appType = "social_media", usageBucket = "", timeOfDayBucket = "morning", message = "Morning scroll steals peak prefrontal focus. Close this app and start one deep block."),
        // Evening / Night
        CoachPromptEntity(category = "casual", appType = "social_media", usageBucket = "high", timeOfDayBucket = "night", message = "Late-night reels compound tomorrow's fatigue. Close it now and protect tomorrow's streak."),
        CoachPromptEntity(category = "action", appType = "", usageBucket = "high", timeOfDayBucket = "evening", message = "High distraction load detected today. Reset with a 15-minute sprint right now."),
        // Low usage encouragement
        CoachPromptEntity(category = "encouragement", appType = "", usageBucket = "low", timeOfDayBucket = "", message = "You've kept distractions low today. Keep the streak intact—step back into your work."),
        CoachPromptEntity(category = "encouragement", appType = "", usageBucket = "", timeOfDayBucket = "", message = "Every resisted impulse builds attention endurance. Close this screen and finish one task."),
        // Small action reminders
        CoachPromptEntity(category = "small_action_reminders", appType = "", usageBucket = "", timeOfDayBucket = "", message = "Take three slow breaths, put the phone face down, and read just the next two pages."),
        CoachPromptEntity(category = "small_action_reminders", appType = "social_media", usageBucket = "", timeOfDayBucket = "", message = "Nothing urgent happened in the last five minutes. Close the app and reclaim your next hour."),
        // Facts
        CoachPromptEntity(category = "facts", appType = "", usageBucket = "", timeOfDayBucket = "", message = "Context-switching can cost up to 23 minutes of recovery time before full concentration returns."),
        CoachPromptEntity(category = "facts", appType = "video", usageBucket = "", timeOfDayBucket = "", message = "Short-form video loops spike novelty dopamine and make slow problem-solving feel artificially harder."),
        // High usage direct
        CoachPromptEntity(category = "action", appType = "", usageBucket = "high", timeOfDayBucket = "", message = "Daily usage threshold crossed. Close this app and lock in a Focus block to recover today's target."),
        CoachPromptEntity(category = "casual", appType = "", usageBucket = "", timeOfDayBucket = "", message = "Is this moving you closer to your goal, or just filling silence? Step back into Focus.")
    )

    fun pickContextualPrompt(
        prompts: List<CoachPromptEntity>,
        categoryHint: String,
        usageMinutes: Int,
        hourOfDay: Int
    ): String {
        val pool = prompts.ifEmpty { defaultPrompts() }
        val usageBucket = if (usageMinutes >= 45) "high" else "low"
        val timeBucket = when (hourOfDay) {
            in 5..11 -> "morning"
            in 17..20 -> "evening"
            in 21..23, in 0..4 -> "night"
            else -> ""
        }
        val scored = pool.sortedByDescending { p ->
            var score = 0
            if (p.appType == categoryHint && categoryHint.isNotEmpty()) score += 3
            if (p.usageBucket == usageBucket) score += 2
            if (p.timeOfDayBucket == timeBucket && timeBucket.isNotEmpty()) score += 2
            if (p.category == "action") score += 1
            score
        }
        val top = scored.take(4)
        return top.random().message
    }
}
