package com.mert.paticat.ui.screens.history

import com.mert.paticat.ui.screens.common.DayBar

enum class HistoryRange { WEEK, MONTH }

data class HistoryUiState(
    val isLoading: Boolean = true,
    val range: HistoryRange = HistoryRange.WEEK,
    val days: List<DayBar> = emptyList(),   // 7 or 30 days, oldest first, missing days = 0 steps
    val stepGoal: Int = 8000,
    val totalSteps: Int = 0,
    val avgSteps: Int = 0,
    val totalKm: Double = 0.0,
    val totalCalories: Int = 0,
    val goalDaysHit: Int = 0,
    val bestDay: DayBar? = null,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val sessions: List<WalkSessionItem> = emptyList()   // last 10 walks, most recent first
)

/** One finished walk shown in the history list. */
data class WalkSessionItem(
    val id: Long,
    val date: java.time.LocalDate,
    val durationSec: Int,
    val steps: Int,
    val avgCadence: Int,
    val coins: Int
)
