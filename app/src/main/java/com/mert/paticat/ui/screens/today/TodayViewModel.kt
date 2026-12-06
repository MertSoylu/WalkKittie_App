package com.mert.paticat.ui.screens.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mert.paticat.StepCounterManager
import com.mert.paticat.WalkSessionManager
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.Cat
import com.mert.paticat.domain.model.DailyStats
import com.mert.paticat.domain.model.UserProfile
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.HealthRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import com.mert.paticat.ui.screens.common.DayBar
import com.mert.paticat.ui.screens.walk.WalkSessionState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val catRepository: CatRepository,
    private val healthRepository: HealthRepository,
    private val userProfileRepository: UserProfileRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val stepCounterManager: StepCounterManager,
    private val walkSessionManager: WalkSessionManager
) : ViewModel() {

    private val today: LocalDate = LocalDate.now()
    private val weekStart: LocalDate = today.minusDays(WEEK_DAYS - 1L)
    private val hasStepSensor: Boolean = stepCounterManager.hasStepSensor()

    val uiState: StateFlow<TodayUiState> = combine(
        catRepository.getCat(),
        userProfileRepository.getUserProfile(),
        combine(
            userPreferencesRepository.userName,
            userPreferencesRepository.stepCountingEnabled
        ) { name, enabled -> name to enabled },
        combine(
            healthRepository.getStatsForDateRange(weekStart, today),
            stepCounterManager.liveSteps,
            walkSessionManager.state
        ) { stats, live, walk -> Triple(stats, live, walk) }
    ) { cat, profile, (userName, stepTracking), (stats, liveSteps, walk) ->
        buildState(cat, profile, userName, stepTracking, stats, liveSteps, walk)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    fun enableStepTracking() {
        stepCounterManager.startStepCounting()
    }

    fun hasStepPermission(): Boolean = stepCounterManager.hasPermission()

    fun requiredPermissions(): List<String> = stepCounterManager.getRequiredPermissions()

    private fun buildState(
        cat: Cat,
        profile: UserProfile?,
        userName: String,
        stepTracking: Boolean,
        stats: List<DailyStats>,
        liveSteps: Int,
        walk: WalkSessionState
    ): TodayUiState {
        val goal = profile?.dailyStepGoal ?: UserProfile().dailyStepGoal
        val byDate = stats.associateBy { it.date }
        val storedToday = byDate[today] ?: DailyStats(date = today)

        // The live counter can be ahead of the persisted row; use whichever is higher.
        val steps = maxOf(liveSteps, storedToday.steps)
        val isLive = steps > storedToday.steps
        val liveView = DailyStats(date = today, steps = steps)

        val week = (0 until WEEK_DAYS).map { offset ->
            val date = weekStart.plusDays(offset.toLong())
            val daySteps = if (date == today) steps else byDate[date]?.steps ?: 0
            DayBar(date = date, steps = daySteps, goal = goal, isToday = date == today)
        }

        return TodayUiState(
            isLoading = false,
            userName = userName,
            catName = cat.name,
            catState = cat.state,
            hunger = cat.hunger,
            coins = cat.coins,
            steps = steps,
            stepGoal = goal,
            distanceKm = if (isLive) liveView.distanceKm else storedToday.distanceKm,
            calories = if (isLive) liveView.estimatedCaloriesFromSteps else storedToday.caloriesBurned,
            activeMinutes = storedToday.activeMinutes,
            streak = profile?.currentStreak ?: 0,
            week = week,
            stepTrackingEnabled = stepTracking,
            hasStepSensor = hasStepSensor,
            walkActive = walk.active,
            walkElapsedSec = walk.elapsedSec
        )
    }

    private companion object {
        const val WEEK_DAYS = 7
    }
}
