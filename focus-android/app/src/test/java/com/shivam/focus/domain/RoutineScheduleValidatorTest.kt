package com.shivam.focus.domain

import com.shivam.focus.data.db.FocusRoutineEntity
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutineScheduleValidatorTest {
    @Test
    fun detectsOverlapOnSharedDays_allowsDisjointDaysOrTouchingBounds() {
        val existing = listOf(
            FocusRoutineEntity(id = 1, name = "Night Study", startMinuteOfDay = 1200, endMinuteOfDay = 1320, daysOfWeekMask = 0b0011111)
        )
        val overlapping = FocusRoutineEntity(id = 0, name = "Late Drill", startMinuteOfDay = 1260, endMinuteOfDay = 1380, daysOfWeekMask = 0b0000100)
        assertTrue(RoutineScheduleValidator.validate(overlapping, existing) is RoutineValidationResult.Invalid)

        val touchingEnd = FocusRoutineEntity(id = 0, name = "Wind Down", startMinuteOfDay = 1320, endMinuteOfDay = 1380, daysOfWeekMask = 0b0011111)
        assertTrue(RoutineScheduleValidator.validate(touchingEnd, existing) is RoutineValidationResult.Valid)

        val weekendOnly = FocusRoutineEntity(id = 0, name = "Weekend Mock", startMinuteOfDay = 1200, endMinuteOfDay = 1320, daysOfWeekMask = 0b1100000)
        assertTrue(RoutineScheduleValidator.validate(weekendOnly, existing) is RoutineValidationResult.Valid)
    }
}
