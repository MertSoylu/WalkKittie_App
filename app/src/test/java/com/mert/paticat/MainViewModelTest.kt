package com.mert.paticat

import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.DailyStats
import com.mert.paticat.domain.model.UserProfile
import com.mert.paticat.domain.repository.HealthRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var preferencesRepository: UserPreferencesRepository
    private lateinit var userProfileRepository: UserProfileRepository
    private lateinit var healthRepository: HealthRepository

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)

        preferencesRepository = mock()
        userProfileRepository = mock()
        healthRepository = mock()

        // Defaults: no profile and no stats. Streak tests override these before creating the ViewModel.
        kotlinx.coroutines.runBlocking { whenever(userProfileRepository.getUserProfileOnce()).thenReturn(null) }
        whenever(healthRepository.getStatsForDateRange(any(), any())).thenReturn(flowOf(emptyList()))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(onboardingCompleted: Boolean, darkMode: Boolean = false): MainViewModel {
        whenever(preferencesRepository.isOnboardingCompleted).thenReturn(flowOf(onboardingCompleted))
        whenever(preferencesRepository.isDarkMode).thenReturn(flowOf(darkMode))

        return MainViewModel(
            preferencesRepository = preferencesRepository,
            userProfileRepository = userProfileRepository,
            healthRepository = healthRepository
        )
    }

    @Test
    fun `start destination is main once onboarding is completed`() = runTest {
        val viewModel = createViewModel(onboardingCompleted = true)
        advanceUntilIdle()

        assertEquals("main", viewModel.startDestination.value)
    }

    @Test
    fun `start destination is onboarding before onboarding is completed`() = runTest {
        val viewModel = createViewModel(onboardingCompleted = false)
        advanceUntilIdle()

        assertEquals("onboarding", viewModel.startDestination.value)
    }

    @Test
    fun `dark mode follows the stored preference`() = runTest {
        val viewModel = createViewModel(onboardingCompleted = true, darkMode = true)
        advanceUntilIdle()

        assertEquals(true, viewModel.isDarkMode.value)
    }

    @Test
    fun `streak counts consecutive goal days ending today and stores it`() = runTest {
        val today = LocalDate.now()
        val profile = UserProfile(dailyStepGoal = 1000, currentStreak = 0, longestStreak = 1)
        whenever(userProfileRepository.getUserProfileOnce()).thenReturn(profile)
        whenever(healthRepository.getStatsForDateRange(any(), any())).thenReturn(
            flowOf(
                listOf(
                    DailyStats(date = today.minusDays(3), steps = 200),
                    DailyStats(date = today.minusDays(2), steps = 1500),
                    DailyStats(date = today.minusDays(1), steps = 1200),
                    DailyStats(date = today, steps = 1000)
                )
            )
        )

        createViewModel(onboardingCompleted = true)
        advanceUntilIdle()

        verify(userProfileRepository).updateProfile(
            profile.copy(currentStreak = 3, longestStreak = 3)
        )
    }

    @Test
    fun `a missed goal today ends the streak at zero`() = runTest {
        val today = LocalDate.now()
        val profile = UserProfile(dailyStepGoal = 1000, currentStreak = 2, longestStreak = 2)
        whenever(userProfileRepository.getUserProfileOnce()).thenReturn(profile)
        whenever(healthRepository.getStatsForDateRange(any(), any())).thenReturn(
            flowOf(listOf(DailyStats(date = today.minusDays(1), steps = 5000)))
        )

        createViewModel(onboardingCompleted = true)
        advanceUntilIdle()

        verify(userProfileRepository).updateProfile(
            profile.copy(currentStreak = 0, longestStreak = 2)
        )
    }
}
