package com.mert.paticat.ui.screens.today

import com.mert.paticat.domain.model.CatState
import com.mert.paticat.ui.screens.common.DayBar

data class TodayUiState(
    val isLoading: Boolean = true,
    val userName: String = "",
    val catName: String = "Mochi",
    val catState: CatState = CatState.HAPPY,
    val hunger: Int = 60,
    val coins: Int = 0,
    val steps: Int = 0,
    val stepGoal: Int = 8000,
    val distanceKm: Double = 0.0,
    val calories: Int = 0,
    val activeMinutes: Int = 0,
    val streak: Int = 0,
    val week: List<DayBar> = emptyList(),   // last 7 days, oldest first, today last
    val stepTrackingEnabled: Boolean = true,
    val hasStepSensor: Boolean = true,
    val walkActive: Boolean = false,
    val walkElapsedSec: Int = 0
) {
    val progress: Float get() = (steps.toFloat() / stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
}
