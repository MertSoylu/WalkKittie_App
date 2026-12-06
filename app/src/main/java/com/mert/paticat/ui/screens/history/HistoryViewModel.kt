package com.mert.paticat.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.ads.nativead.NativeAd
import com.mert.paticat.data.ads.AdManager
import com.mert.paticat.domain.model.DailyStats
import com.mert.paticat.domain.model.UserProfile
import com.mert.paticat.domain.model.WalkSession
import com.mert.paticat.domain.repository.HealthRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import com.mert.paticat.domain.repository.WalkSessionRepository
import com.mert.paticat.ui.screens.common.DayBar
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val healthRepository: HealthRepository,
    private val userProfileRepository: UserProfileRepository,
    private val walkSessionRepository: WalkSessionRepository,
    private val adManager: AdManager
) : ViewModel() {

    private val selectedRange = MutableStateFlow(HistoryRange.WEEK)

    /** Native ad card shown on the history screen. Loaded and refreshed by [AdManager]. */
    val nativeAd: StateFlow<NativeAd?> = adManager.nativeAd

    init {
        adManager.loadNativeAd()
    }

    val uiState: StateFlow<HistoryUiState> = selectedRange
        .flatMapLatest { range ->
            val today = LocalDate.now()
            val start = today.minusDays(range.dayCount - 1L)
            combine(
                healthRepository.getStatsForDateRange(start, today),
                userProfileRepository.getUserProfile(),
                walkSessionRepository.observeRecent(RECENT_WALK_LIMIT)
            ) { stats, profile, walks -> buildState(range, today, stats, profile, walks) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun setRange(range: HistoryRange) {
        selectedRange.value = range
    }

    private fun buildState(
        range: HistoryRange,
        today: LocalDate,
        stats: List<DailyStats>,
        profile: UserProfile?,
        walks: List<WalkSession>
    ): HistoryUiState {
        val dayCount = range.dayCount
        val goal = profile?.dailyStepGoal ?: UserProfile().dailyStepGoal
        val byDate = stats.associateBy { it.date }

        // Oldest first, today last. Days without a stored row count as zero.
        val dayStats = (0 until dayCount).map { offset ->
            val date = today.minusDays((dayCount - 1 - offset).toLong())
            byDate[date] ?: DailyStats(date = date)
        }
        val days = dayStats.map { day ->
            DayBar(date = day.date, steps = day.steps, goal = goal, isToday = day.date == today)
        }
        val totalSteps = dayStats.sumOf { it.steps }

        return HistoryUiState(
            isLoading = false,
            range = range,
            days = days,
            stepGoal = goal,
            totalSteps = totalSteps,
            avgSteps = totalSteps / dayCount,
            totalKm = dayStats.sumOf { it.distanceKm },
            totalCalories = dayStats.sumOf { it.caloriesBurned },
            goalDaysHit = days.count { it.reached },
            bestDay = days.maxByOrNull { it.steps }?.takeIf { it.steps > 0 },
            currentStreak = profile?.currentStreak ?: 0,
            longestStreak = profile?.longestStreak ?: 0,
            sessions = walks.map { walk ->
                WalkSessionItem(
                    id = walk.id,
                    date = walk.date,
                    durationSec = walk.durationSec,
                    steps = walk.steps,
                    avgCadence = walk.avgCadence,
                    coins = walk.coinsEarned
                )
            }
        )
    }

    private companion object {
        const val RECENT_WALK_LIMIT = 10
    }
}

private val HistoryRange.dayCount: Int
    get() = when (this) {
        HistoryRange.WEEK -> 7
        HistoryRange.MONTH -> 30
    }
