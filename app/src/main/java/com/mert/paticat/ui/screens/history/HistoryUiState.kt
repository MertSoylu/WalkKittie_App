package com.mert.paticat.ui.screens.history

import com.mert.paticat.domain.model.BondTier
import com.mert.paticat.ui.screens.common.DayBar
import java.time.LocalDate

enum class HistoryRange { WEEK, MONTH }

data class HistoryUiState(
    val isLoading: Boolean = true,
    val range: HistoryRange = HistoryRange.WEEK,
    val periodOffset: Int = 0, // 0 = current period, -1 = previous, etc.
    val rangeStart: LocalDate = LocalDate.now().minusDays(6),
    val rangeEnd: LocalDate = LocalDate.now(),
    val days: List<DayBar> = emptyList(),
    val stepGoal: Int = 8000,
    val totalSteps: Int = 0,
    val avgSteps: Int = 0,
    val totalKm: Double = 0.0,
    val totalCalories: Int = 0,
    val goalDaysHit: Int = 0,
    val bestDay: DayBar? = null,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val streakFreezes: Int = 1,
    val coins: Int = 0,
    val lifetimeSteps: Long = 0L,
    val lifetimeKm: Double = 0.0,
    val bondTier: BondTier = BondTier.NEW_FRIEND,
    val unlockedStickerIds: Set<String> = emptySet(),
    val isFirstDay: Boolean = true,
    val sessions: List<WalkSessionItem> = emptyList()
) {
    val isEmptyHistory: Boolean get() = !isLoading && lifetimeSteps == 0L && sessions.isEmpty()
}

/** One finished walk shown in the history list. */
data class WalkSessionItem(
    val id: Long,
    val date: LocalDate,
    val durationSec: Int,
    val steps: Int,
    val avgCadence: Int,
    val coins: Int
)
