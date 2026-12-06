package com.mert.paticat.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mert.paticat.data.local.dao.UnlockedItemDao
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.BondTier
import com.mert.paticat.domain.model.DailyStats
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.model.StickerCatalog
import com.mert.paticat.domain.model.UserProfile
import com.mert.paticat.domain.model.WalkSession
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.HealthRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import com.mert.paticat.domain.repository.WalkSessionRepository
import com.mert.paticat.ui.screens.common.DayBar
import com.mert.paticat.utils.SoundEffect
import com.mert.paticat.utils.SoundManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val healthRepository: HealthRepository,
    private val userProfileRepository: UserProfileRepository,
    private val walkSessionRepository: WalkSessionRepository,
    private val catRepository: CatRepository,
    private val unlockedItemDao: UnlockedItemDao,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val soundManager: SoundManager
) : ViewModel() {

    private val currentDate = MutableStateFlow(LocalDate.now())
    private val selectedRange = MutableStateFlow(HistoryRange.WEEK)
    private val periodOffset = MutableStateFlow(0) // 0 = latest, -1 = previous window

    private val lifetimeFlow = combine(
        healthRepository.getTotalSteps(),
        healthRepository.getActiveDayCount(),
        unlockedItemDao.observeByCategory(StickerCatalog.CATEGORY_STICKER).map { rows -> rows.map { it.itemId }.toSet() },
        userPreferencesRepository.streakFreezeCount,
        userPreferencesRepository.firstInstallDate
    ) { totalSteps, activeDays, stickers, freezes, installDate ->
        LifetimeData(totalSteps, activeDays, stickers, freezes, installDate)
    }

    val uiState: StateFlow<HistoryUiState> = combine(currentDate, selectedRange, periodOffset) { today, range, offset ->
        Triple(today, range, offset)
    }.flatMapLatest { (today, range, offset) ->
        val dayCount = range.dayCount
        val end = today.plusDays(offset.toLong() * dayCount)
        val start = end.minusDays(dayCount - 1L)
        combine(
            healthRepository.getStatsForDateRange(start, end),
            userProfileRepository.getUserProfile(),
            walkSessionRepository.observeRecent(RECENT_WALK_LIMIT),
            catRepository.getCat(),
            lifetimeFlow
        ) { stats, profile, walks, cat, life ->
            buildState(range, offset, today, start, end, stats, profile, walks, cat.coins, life)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun refreshOnResume() {
        val now = LocalDate.now()
        if (currentDate.value != now) currentDate.value = now
    }

    fun setRange(range: HistoryRange) {
        selectedRange.value = range
        periodOffset.value = 0
    }

    fun previousPeriod() {
        periodOffset.value = (periodOffset.value - 1).coerceAtLeast(-MAX_PERIOD_BACK)
    }

    fun nextPeriod() {
        periodOffset.value = (periodOffset.value + 1).coerceAtMost(0)
    }

    fun deleteWalk(id: Long) {
        viewModelScope.launch {
            walkSessionRepository.delete(id)
            soundManager.play(SoundEffect.POP)
        }
    }

    fun buyStreakFreeze(onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val current = userPreferencesRepository.streakFreezeCount.first()
            if (current >= UserPreferencesRepository.MAX_STREAK_FREEZES) {
                onResult(false)
                return@launch
            }
            val cat = catRepository.getCatOnce()
            if (cat.coins < EconomyConfig.STREAK_FREEZE_PRICE) {
                soundManager.play(SoundEffect.SOFT_REJECT)
                onResult(false)
                return@launch
            }
            catRepository.addCoins(-EconomyConfig.STREAK_FREEZE_PRICE, EconomySource.STREAK_FREEZE_PURCHASE)
            userPreferencesRepository.addStreakFreeze(1)
            soundManager.play(SoundEffect.CELEBRATE)
            onResult(true)
        }
    }

    private fun buildState(
        range: HistoryRange,
        offset: Int,
        today: LocalDate,
        start: LocalDate,
        end: LocalDate,
        stats: List<DailyStats>,
        profile: UserProfile?,
        walks: List<WalkSession>,
        coins: Int,
        life: LifetimeData
    ): HistoryUiState {
        val dayCount = range.dayCount
        val goal = profile?.dailyStepGoal ?: UserProfile().dailyStepGoal
        val byDate = stats.associateBy { it.date }

        val dayStats = (0 until dayCount).map { i ->
            val date = start.plusDays(i.toLong())
            byDate[date] ?: DailyStats(date = date, stepGoal = goal)
        }
        val days = dayStats.map { day ->
            val dayGoal = if (day.date == today) goal else day.effectiveGoal(goal)
            DayBar(date = day.date, steps = day.steps, goal = dayGoal, isToday = day.date == today)
        }
        val totalSteps = dayStats.sumOf { it.steps }
        // Divide by active days (>0 steps) so Day 1 users aren't demoralized by dividing by 7 or 30!
        val activeInWindow = dayStats.count { it.steps > 0 }
        val avgSteps = if (activeInWindow > 0) totalSteps / activeInWindow else 0

        return HistoryUiState(
            isLoading = false,
            range = range,
            periodOffset = offset,
            rangeStart = start,
            rangeEnd = end,
            days = days,
            stepGoal = goal,
            totalSteps = totalSteps,
            avgSteps = avgSteps,
            totalKm = dayStats.sumOf { it.distanceKm },
            totalCalories = dayStats.sumOf { it.caloriesBurned },
            goalDaysHit = days.count { it.reached },
            bestDay = days.maxByOrNull { it.steps }?.takeIf { it.steps > 0 },
            currentStreak = profile?.currentStreak ?: 0,
            longestStreak = profile?.longestStreak ?: 0,
            streakFreezes = life.freezes,
            coins = coins,
            lifetimeSteps = life.totalSteps,
            lifetimeKm = (life.totalSteps * 0.75) / 1000.0,
            bondTier = BondTier.forProgress(life.totalSteps, life.activeDays),
            unlockedStickerIds = life.stickers,
            isFirstDay = life.installDate.isBlank() || life.installDate == today.toString(),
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

    private data class LifetimeData(
        val totalSteps: Long,
        val activeDays: Int,
        val stickers: Set<String>,
        val freezes: Int,
        val installDate: String
    )

    private companion object {
        const val RECENT_WALK_LIMIT = 15
        const val MAX_PERIOD_BACK = 52
    }
}

private val HistoryRange.dayCount: Int
    get() = when (this) {
        HistoryRange.WEEK -> 7
        HistoryRange.MONTH -> 30
    }
