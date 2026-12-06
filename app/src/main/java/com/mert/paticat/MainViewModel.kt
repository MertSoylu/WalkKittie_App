package com.mert.paticat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.CatCoat
import com.mert.paticat.domain.repository.HealthRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * App-level state: which start screen to show, dark mode, and the step streak.
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val userProfileRepository: UserProfileRepository,
    private val healthRepository: HealthRepository
) : ViewModel() {

    /** [START_ONBOARDING] until onboarding is completed, then [START_MAIN]. Null until loaded. */
    val startDestination: StateFlow<String?> = preferencesRepository.isOnboardingCompleted
        .map { completed -> if (completed) START_MAIN else START_ONBOARDING }
        .catch { emit(START_ONBOARDING) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val isDarkMode: StateFlow<Boolean> = preferencesRepository.isDarkMode
        .catch { emit(false) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val catCoat: StateFlow<CatCoat> = preferencesRepository.catCoat
        .map { CatCoat.fromId(it) }
        .catch { emit(CatCoat.ORANGE) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, CatCoat.ORANGE)

    init {
        calculateAndSaveStreak()
    }

    /** Counts consecutive days (ending today) that reached the step goal and stores the result. */
    private fun calculateAndSaveStreak() {
        viewModelScope.launch {
            try {
                val profile = userProfileRepository.getUserProfileOnce() ?: return@launch
                val today = LocalDate.now()
                val rangeStart = today.minusDays(STREAK_LOOKBACK_DAYS)

                val stepsByDate = healthRepository
                    .getStatsForDateRange(rangeStart, today)
                    .first()
                    .associate { it.date to it.steps }

                var streak = 0
                var date = today
                while (date >= rangeStart) {
                    val steps = stepsByDate[date] ?: break
                    if (steps < profile.dailyStepGoal) break
                    streak++
                    date = date.minusDays(1)
                }

                if (profile.currentStreak != streak) {
                    userProfileRepository.updateProfile(
                        profile.copy(
                            currentStreak = streak,
                            longestStreak = maxOf(profile.longestStreak, streak)
                        )
                    )
                }
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) {
                    android.util.Log.e("MainViewModel", "Streak calculation failed", e)
                }
            }
        }
    }

    companion object {
        const val START_ONBOARDING = "onboarding"
        const val START_MAIN = "main"
        private const val STREAK_LOOKBACK_DAYS = 365L
    }
}
