package com.shivam.focus.domain

import com.shivam.focus.data.db.FocusRoutineEntity

sealed class RoutineValidationResult {
    data object Valid : RoutineValidationResult()
    data class Invalid(val reason: String) : RoutineValidationResult()
}

object RoutineScheduleValidator {
    /** Converts ISO DayOfWeek.value (1=Mon..7=Sun) to bit index 0..6. */
    fun dayOfWeekToBit(isoDayOfWeek: Int): Int = (isoDayOfWeek - 1).coerceIn(0, 6)

    fun isActiveAt(
        routine: FocusRoutineEntity,
        dayBit: Int,
        minuteOfDay: Int
    ): Boolean {
        if (!routine.enabled) return false
        if ((routine.daysOfWeekMask and (1 shl dayBit)) == 0) return false
        return minuteOfDay in routine.startMinuteOfDay until routine.endMinuteOfDay
    }

    fun validate(
        candidate: FocusRoutineEntity,
        existingRoutines: List<FocusRoutineEntity>
    ): RoutineValidationResult {
        if (candidate.name.isBlank()) {
            return RoutineValidationResult.Invalid("Routine name cannot be empty.")
        }
        if (candidate.daysOfWeekMask == 0) {
            return RoutineValidationResult.Invalid("Select at least one day of the week.")
        }
        if (candidate.startMinuteOfDay < 0 || candidate.endMinuteOfDay > 1440) {
            return RoutineValidationResult.Invalid("Time range must stay within 00:00–24:00.")
        }
        if (candidate.startMinuteOfDay >= candidate.endMinuteOfDay) {
            return RoutineValidationResult.Invalid("End time must be after start time.")
        }
        val overlapping = existingRoutines.firstOrNull { other ->
            other.id != candidate.id &&
                other.enabled &&
                candidate.enabled &&
                (other.daysOfWeekMask and candidate.daysOfWeekMask) != 0 &&
                candidate.startMinuteOfDay < other.endMinuteOfDay &&
                other.startMinuteOfDay < candidate.endMinuteOfDay
        }
        if (overlapping != null) {
            return RoutineValidationResult.Invalid(
                "Overlaps with \"${overlapping.name}\" on shared days."
            )
        }
        return RoutineValidationResult.Valid
    }
}
