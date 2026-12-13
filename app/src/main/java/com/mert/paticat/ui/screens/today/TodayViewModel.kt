package com.mert.paticat.ui.screens.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mert.paticat.LiveStepReading
import com.mert.paticat.StepBaselineCalculator
import com.mert.paticat.StepCounterManager
import com.mert.paticat.StepCounterService
import com.mert.paticat.WalkSessionManager
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.Cat
import com.mert.paticat.domain.model.DailyMiniGoalType
import com.mert.paticat.domain.model.DailyStats
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.model.UserProfile
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.HealthRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import com.mert.paticat.domain.repository.WalkSessionRepository
import com.mert.paticat.ui.screens.common.DayBar
import com.mert.paticat.ui.screens.walk.WalkSessionState
import com.mert.paticat.utils.SoundEffect
import com.mert.paticat.utils.SoundManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val catRepository: CatRepository,
    private val healthRepository: HealthRepository,
    private val userProfileRepository: UserProfileRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val walkSessionRepository: WalkSessionRepository,
    private val stepCounterManager: StepCounterManager,
    private val walkSessionManager: WalkSessionManager,
    private val soundManager: SoundManager
) : ViewModel() {

    private val hasStepSensor: Boolean = stepCounterManager.hasStepSensor()
    private val currentDate = MutableStateFlow(LocalDate.now())
    private val hasPermissionFlow = MutableStateFlow(stepCounterManager.hasPermission())

    private val coreFlow = combine(
        catRepository.getCat(),
        userProfileRepository.getUserProfile(),
        userPreferencesRepository.userName,
        userPreferencesRepository.stepCountingEnabled,
        hasPermissionFlow
    ) { cat, profile, userName, stepTracking, hasPerm ->
        CoreData(cat, profile, userName, stepTracking, hasPerm)
    }

    private val welcomeFlow = combine(
        userPreferencesRepository.welcomeFed,
        userPreferencesRepository.welcomeWalked,
        userPreferencesRepository.welcomeWidget,
        userPreferencesRepository.welcomeClaimed
    ) { fed, walked, widget, claimed ->
        WelcomeChecklistState(fed = fed, walked = walked, widgetDone = widget, claimed = claimed)
    }

    private val extraFlow = combine(
        userPreferencesRepository.trailSolvedDate,
        userPreferencesRepository.miniGoalClaimedDate,
        userPreferencesRepository.streakFreezeCount,
        userPreferencesRepository.reviewPrompted,
        walkSessionRepository.observeRecent(5)
    ) { trailDate, miniDate, freezes, reviewPrompted, recentWalks ->
        ExtraData(trailDate, miniDate, freezes, reviewPrompted, recentWalks)
    }

    val uiState: StateFlow<TodayUiState> = currentDate.flatMapLatest { today ->
        val weekStart = today.minusDays(WEEK_DAYS - 1L)
        combine(
            coreFlow,
            healthRepository.getStatsForDateRange(weekStart, today),
            stepCounterManager.liveStepReading,
            walkSessionManager.state,
            combine(welcomeFlow, extraFlow) { w, e -> w to e }
        ) { core, stats, liveReading, walk, (welcome, extra) ->
            buildState(today, weekStart, core, stats, liveReading, walk, welcome, extra)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    fun refreshOnResume() {
        val now = LocalDate.now()
        if (currentDate.value != now) {
            currentDate.value = now
            stepCounterManager.clearLiveStepsIfStale(now.toString())
        }
        val granted = stepCounterManager.hasPermission()
        hasPermissionFlow.value = granted
        if (granted && !StepCounterService.isRunning) {
            stepCounterManager.startServiceIfEnabled()
        }
    }

    fun enableStepTracking() {
        hasPermissionFlow.value = stepCounterManager.hasPermission()
        if (hasPermissionFlow.value) {
            stepCounterManager.startStepCounting()
        }
    }

    fun hasStepPermission(): Boolean = stepCounterManager.hasPermission()

    fun requiredPermissions(): List<String> = stepCounterManager.getRequiredPermissions()

    fun markWidgetAdded() {
        viewModelScope.launch {
            userPreferencesRepository.markWelcomeWidget()
            soundManager.play(SoundEffect.POP)
        }
    }

    fun claimWelcomeReward() {
        if (!uiState.value.welcome.allDone) return
        viewModelScope.launch {
            if (userPreferencesRepository.claimWelcomeChecklist()) {
                catRepository.addCoins(
                    EconomyConfig.WELCOME_CHECKLIST_GOLD_REWARD,
                    EconomySource.MILESTONE_REWARD,
                    "welcome_checklist"
                )
                soundManager.play(SoundEffect.CELEBRATE)
            }
        }
    }

    fun claimDailyMiniGoal() {
        val state = uiState.value
        if (!state.miniGoal.met || state.miniGoal.claimed) return
        viewModelScope.launch {
            if (userPreferencesRepository.claimMiniGoalReward(state.today)) {
                catRepository.addCoins(
                    state.miniGoal.type.coinReward,
                    EconomySource.ACTIVITY_REWARD,
                    "daily_mini_goal:${state.miniGoal.type.name}"
                )
                if (state.miniGoal.type.tokenReward > 0) {
                    catRepository.addPlayTokens(state.miniGoal.type.tokenReward)
                }
                soundManager.play(SoundEffect.CELEBRATE)
            }
        }
    }

    fun dismissReviewPrompt() {
        viewModelScope.launch {
            userPreferencesRepository.markReviewPrompted()
        }
    }

    fun playGoalCelebration() {
        soundManager.play(SoundEffect.CELEBRATE)
    }

    private fun buildState(
        today: LocalDate,
        weekStart: LocalDate,
        core: CoreData,
        stats: List<DailyStats>,
        liveReading: LiveStepReading?,
        walk: WalkSessionState,
        welcome: WelcomeChecklistState,
        extra: ExtraData
    ): TodayUiState {
        val goal = core.profile?.dailyStepGoal ?: UserProfile().dailyStepGoal
        val byDate = stats.associateBy { it.date }
        val storedToday = byDate[today] ?: DailyStats(date = today, stepGoal = goal)
        val todayStr = today.toString()

        val liveStepsForToday = if (liveReading?.date == todayStr) liveReading.steps else 0
        val steps = maxOf(liveStepsForToday, storedToday.steps)
        val isLive = steps > storedToday.steps

        val week = (0 until WEEK_DAYS).map { offset ->
            val date = weekStart.plusDays(offset.toLong())
            val dayRow = byDate[date]
            val daySteps = if (date == today) steps else dayRow?.steps ?: 0
            val dayGoal = if (date == today) goal else dayRow?.effectiveGoal(goal) ?: goal
            DayBar(date = date, steps = daySteps, goal = dayGoal, isToday = date == today)
        }

        val miniType = DailyMiniGoalType.forDate(today)
        val walkedToday = extra.recentWalks.any { it.date == today && it.steps > 0 }
        val miniMet = when (miniType) {
            DailyMiniGoalType.STEPS_3K -> steps >= 3_000
            DailyMiniGoalType.COMPLETE_WALK -> walkedToday
            DailyMiniGoalType.SOLVE_TRAIL -> extra.trailSolvedDate == todayStr
            DailyMiniGoalType.HALF_GOAL -> steps >= (goal / 2).coerceAtLeast(1)
        }

        val effectiveWelcome = welcome.copy(walked = welcome.walked || steps >= 100)
        val streak = core.profile?.currentStreak ?: 0
        val showReview = !extra.reviewPrompted && (streak >= 3 || extra.recentWalks.size >= 3)

        return TodayUiState(
            isLoading = false,
            today = today,
            userName = core.userName,
            catName = core.cat.name,
            catState = core.cat.state,
            hunger = core.cat.hunger,
            coins = core.cat.coins,
            equippedHatId = core.cat.equippedHatId,
            steps = steps,
            stepGoal = goal,
            distanceKm = if (isLive) StepBaselineCalculator.distanceKmFor(steps) else storedToday.distanceKm,
            calories = if (isLive) StepBaselineCalculator.caloriesFor(steps) else storedToday.caloriesBurned,
            activeMinutes = if (isLive) StepBaselineCalculator.activeMinutesFor(steps) else storedToday.activeMinutes,
            streak = streak,
            streakFreezes = extra.streakFreezes,
            week = week,
            stepTrackingEnabled = core.stepTracking,
            hasStepSensor = hasStepSensor,
            hasStepPermission = core.hasPermission,
            walkActive = walk.active,
            walkElapsedSec = walk.elapsedSec,
            welcome = effectiveWelcome,
            miniGoal = DailyMiniGoalState(
                type = miniType,
                met = miniMet,
                claimed = extra.miniGoalClaimedDate == todayStr
            ),
            showReviewPrompt = showReview
        )
    }

    private data class CoreData(
        val cat: Cat,
        val profile: UserProfile?,
        val userName: String,
        val stepTracking: Boolean,
        val hasPermission: Boolean
    )

    private data class ExtraData(
        val trailSolvedDate: String,
        val miniGoalClaimedDate: String,
        val streakFreezes: Int,
        val reviewPrompted: Boolean,
        val recentWalks: List<com.mert.paticat.domain.model.WalkSession>
    )

    private companion object {
        const val WEEK_DAYS = 7
    }
}
