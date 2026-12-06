package com.mert.paticat.domain.model

import java.time.LocalDate

/**
 * Health statistics for a single day.
 */
data class DailyStats(
    val date: LocalDate,
    val steps: Int = 0,
    val caloriesBurned: Int = 0,
    val distanceKm: Double = (steps * 0.75) / 1000.0,
    val activeMinutes: Int = 0,
    val stepGoal: Int = 0
) {
    /** Goal that applied on this day, falling back to [fallbackGoal] for legacy rows with 0. */
    fun effectiveGoal(fallbackGoal: Int): Int = if (stepGoal > 0) stepGoal else fallbackGoal
    /**
     * Rough estimate of calories burned from steps (0.04 kcal per step).
     */
    val estimatedCaloriesFromSteps: Int
        get() = (steps * 0.04).toInt()
}
