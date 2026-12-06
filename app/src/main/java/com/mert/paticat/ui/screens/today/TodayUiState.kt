package com.mert.paticat.ui.screens.today

import com.mert.paticat.domain.model.CatState
import com.mert.paticat.domain.model.DailyMiniGoalType
import com.mert.paticat.ui.screens.common.DayBar
import java.time.LocalDate

data class WelcomeChecklistState(
    val fed: Boolean = false,
    val walked: Boolean = false,
    val widgetDone: Boolean = false,
    val claimed: Boolean = false
) {
    val completedCount: Int get() = listOf(fed, walked, widgetDone).count { it }
    val allDone: Boolean get() = fed && walked && widgetDone
    val visible: Boolean get() = !claimed
}

data class DailyMiniGoalState(
    val type: DailyMiniGoalType = DailyMiniGoalType.STEPS_3K,
    val met: Boolean = false,
    val claimed: Boolean = false
)

data class TodayUiState(
    val isLoading: Boolean = true,
    val today: LocalDate = LocalDate.now(),
    val userName: String = "",
    val catName: String = "Mochi",
    val catState: CatState = CatState.HAPPY,
    val hunger: Int = 60,
    val coins: Int = 0,
    val equippedHatId: String? = null,
    val steps: Int = 0,
    val stepGoal: Int = 8000,
    val distanceKm: Double = 0.0,
    val calories: Int = 0,
    val activeMinutes: Int = 0,
    val streak: Int = 0,
    val streakFreezes: Int = 1,
    val week: List<DayBar> = emptyList(),   // last 7 days, oldest first, today last
    val stepTrackingEnabled: Boolean = true,
    val hasStepSensor: Boolean = true,
    val hasStepPermission: Boolean = true,
    val walkActive: Boolean = false,
    val walkElapsedSec: Int = 0,
    val welcome: WelcomeChecklistState = WelcomeChecklistState(),
    val miniGoal: DailyMiniGoalState = DailyMiniGoalState(),
    val showReviewPrompt: Boolean = false
) {
    val progress: Float get() = (steps.toFloat() / stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
}
