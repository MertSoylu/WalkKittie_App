package com.mert.paticat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mert.paticat.data.local.dao.UnlockedItemDao
import com.mert.paticat.data.local.entity.UnlockedItemEntity
import com.mert.paticat.data.local.preferences.DistanceUnit
import com.mert.paticat.data.local.preferences.ThemeMode
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.CatCoat
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.model.StickerCatalog
import com.mert.paticat.domain.model.StreakCalculator
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.FishLogRepository
import com.mert.paticat.domain.repository.HealthRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import com.mert.paticat.domain.repository.WalkSessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * App-level state: start destination, theme/unit/haptics preferences, deep-link routing,
 * live streak calculation (with Streak Freeze protection), and milestone sticker unlocks.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MainViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val userProfileRepository: UserProfileRepository,
    private val healthRepository: HealthRepository,
    private val catRepository: CatRepository,
    private val walkSessionRepository: WalkSessionRepository,
    private val fishLogRepository: FishLogRepository,
    private val unlockedItemDao: UnlockedItemDao
) : ViewModel() {

    /** [START_ONBOARDING] until onboarding is completed, then [START_MAIN]. Null until loaded. */
    val startDestination: StateFlow<String?> = preferencesRepository.isOnboardingCompleted
        .map { completed -> if (completed) START_MAIN else START_ONBOARDING }
        .catch { emit(START_ONBOARDING) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val themeMode: StateFlow<ThemeMode> = preferencesRepository.themeMode
        .catch { emit(ThemeMode.SYSTEM) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    val isDarkMode: StateFlow<Boolean> = preferencesRepository.isDarkMode
        .catch { emit(false) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val hapticsEnabled: StateFlow<Boolean> = preferencesRepository.hapticsEnabled
        .catch { emit(true) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val distanceUnit: StateFlow<DistanceUnit> = preferencesRepository.distanceUnit
        .catch { emit(DistanceUnit.KM) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, DistanceUnit.KM)

    val catCoat: StateFlow<CatCoat> = preferencesRepository.catCoat
        .map { CatCoat.fromId(it) }
        .catch { emit(CatCoat.ORANGE) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, CatCoat.ORANGE)

    private val currentDate = MutableStateFlow(LocalDate.now())

    private val _pendingDeepLink = MutableStateFlow<String?>(null)
    val pendingDeepLink: StateFlow<String?> = _pendingDeepLink.asStateFlow()

    fun onAppResumed() {
        val now = LocalDate.now()
        if (currentDate.value != now) {
            currentDate.value = now
        }
    }

    fun setDeepLink(target: String?) {
        if (!target.isNullOrBlank()) _pendingDeepLink.value = target
    }

    fun consumeDeepLink() {
        _pendingDeepLink.value = null
    }

    init {
        observeAndUpdateStreak()
        observeAndAwardStickers()
    }

    /**
     * Reactively computes the step streak whenever daily stats, goal, or frozen dates change.
     * Grants 1 weekly freeze if due, auto-applies a Streak Freeze if yesterday was missed while
     * an active streak was running, and preserves an active streak through today until midnight.
     */
    private fun observeAndUpdateStreak() {
        viewModelScope.launch {
            currentDate.flatMapLatest { today ->
                try {
                    preferencesRepository.grantWeeklyFreezeIfDue(today)
                } catch (_: Exception) {
                    // Non-fatal
                }
                val rangeStart = today.minusDays(STREAK_LOOKBACK_DAYS)
                combine(
                    userProfileRepository.getUserProfile(),
                    healthRepository.getStatsForDateRange(rangeStart, today),
                    preferencesRepository.frozenDates,
                    preferencesRepository.streakFreezeCount
                ) { profile, stats, frozenDates, freezeCount ->
                    Quad(profile, stats, frozenDates, freezeCount)
                }
            }.catch { e ->
                if (BuildConfig.DEBUG) {
                    android.util.Log.e("MainViewModel", "Streak observation failed", e)
                }
            }.collect { (profile, stats, frozenDates, freezeCount) ->
                if (profile == null) return@collect
                val nowDate = LocalDate.now()
                val byDate = stats.associateBy { it.date }

                // If yesterday was missed during an active streak and a freeze is available, protect it!
                val candidate = StreakCalculator.autoFreezeCandidate(
                    today = nowDate,
                    statsByDate = byDate,
                    defaultGoal = profile.dailyStepGoal,
                    frozenDates = frozenDates,
                    availableFreezes = freezeCount
                )
                val effectiveFrozen = if (candidate != null && preferencesRepository.consumeStreakFreeze(candidate)) {
                    frozenDates + candidate
                } else {
                    frozenDates
                }

                val streak = StreakCalculator.calculate(
                    today = nowDate,
                    statsByDate = byDate,
                    defaultGoal = profile.dailyStepGoal,
                    frozenDates = effectiveFrozen
                )
                val longest = maxOf(profile.longestStreak, streak)
                if (profile.currentStreak != streak || profile.longestStreak != longest) {
                    userProfileRepository.updateProfile(
                        profile.copy(currentStreak = streak, longestStreak = longest)
                    )
                }
            }
        }
    }

    /** Automatically unlocks milestone stickers and pays their one-time reward. */
    private fun observeAndAwardStickers() {
        viewModelScope.launch {
            combine(
                healthRepository.getAllStats(),
                userProfileRepository.getUserProfile(),
                walkSessionRepository.observeCount(),
                fishLogRepository.observeFishLog()
            ) { allStats, profile, walkCount, fishLog ->
                val totalSteps = allStats.sumOf { it.steps.toLong() }
                val bestDay = allStats.maxOfOrNull { it.steps } ?: 0
                val longestStreak = profile?.longestStreak ?: 0
                StickerCatalog.evaluateEligible(
                    totalSteps = totalSteps,
                    bestDaySteps = bestDay,
                    longestStreak = longestStreak,
                    walkCount = walkCount,
                    discoveredFishCount = fishLog.size
                )
            }.catch { /* non-fatal */ }.collect { eligibleIds ->
                for (id in eligibleIds) {
                    val inserted = unlockedItemDao.insertIfAbsent(
                        UnlockedItemEntity(
                            itemId = id,
                            category = StickerCatalog.CATEGORY_STICKER,
                            unlockedAt = System.currentTimeMillis(),
                            count = 1
                        )
                    )
                    if (inserted != -1L) {
                        val sticker = StickerCatalog.ALL.firstOrNull { it.id == id } ?: continue
                        if (sticker.coinReward > 0) {
                            catRepository.addCoins(sticker.coinReward, EconomySource.MILESTONE_REWARD, id)
                        }
                        if (sticker.tokenReward > 0) {
                            catRepository.addPlayTokens(sticker.tokenReward)
                        }
                    }
                }
            }
        }
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    companion object {
        const val START_ONBOARDING = "onboarding"
        const val START_MAIN = "main"
        const val DEEP_LINK_TODAY = "today"
        const val DEEP_LINK_CAT = "cat"
        const val DEEP_LINK_HISTORY = "history"
        const val DEEP_LINK_WALK = "walk"
        private const val STREAK_LOOKBACK_DAYS = 365L
    }
}
