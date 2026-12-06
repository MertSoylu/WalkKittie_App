package com.mert.paticat.ui.screens.common

import java.time.LocalDate

/**
 * One day in a step chart: steps taken against the daily goal.
 */
data class DayBar(
    val date: LocalDate,
    val steps: Int,
    val goal: Int,
    val isToday: Boolean
) {
    val reached: Boolean get() = steps >= goal
}
