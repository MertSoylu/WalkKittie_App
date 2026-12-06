package com.mert.paticat

import com.mert.paticat.data.local.dao.UnlockedItemDao
import com.mert.paticat.data.local.preferences.DistanceUnit
import com.mert.paticat.data.local.preferences.ThemeMode
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.DailyStats
import com.mert.paticat.domain.model.UserProfile
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.FishLogRepository
import com.mert.paticat.domain.repository.HealthRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import com.mert.paticat.domain.repository.WalkSessionRepository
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
    private lateinit var catRepository: CatRepository
    private lateinit var walkSessionRepository: WalkSessionRepository
    private lateinit var fishLogRepository: FishLogRepository
    private lateinit var unlockedItemDao: UnlockedItemDao

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)

        preferencesRepository = mock()
        userProfileRepository = mock()
        healthRepository = mock()
        catRepository = mock()
        walkSessionRepository = mock()
        fishLogRepository = mock()
        unlockedItemDao = mock()

        whenever(preferencesRepository.themeMode).thenReturn(flowOf(ThemeMode.SYSTEM))
        whenever(preferencesRepository.hapticsEnabled).thenReturn(flowOf(true))
        whenever(preferencesRepository.distanceUnit).thenReturn(flowOf(DistanceUnit.KM))
        whenever(preferencesRepository.catCoat).thenReturn(flowOf("orange"))
        whenever(preferencesRepository.frozenDates).thenReturn(flowOf(emptySet()))
        whenever(preferencesRepository.streakFreezeCount).thenReturn(flowOf(0))

        whenever(userProfileRepository.getUserProfile()).thenReturn(flowOf(null))
        whenever(healthRepository.getStatsForDateRange(any(), any())).thenReturn(flowOf(emptyList()))
        whenever(healthRepository.getAllStats()).thenReturn(flowOf(emptyList()))
        whenever(walkSessionRepository.observeCount()).thenReturn(flowOf(0))
        whenever(fishLogRepository.observeFishLog()).thenReturn(flowOf(emptyMap()))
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
            healthRepository = healthRepository,
            catRepository = catRepository,
            walkSessionRepository = walkSessionRepository,
            fishLogRepository = fishLogRepository,
            unlockedItemDao = unlockedItemDao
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
        whenever(userProfileRepository.getUserProfile()).thenReturn(flowOf(profile))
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
    fun `active streak ending yesterday is preserved during the morning before today finishes`() = runTest {
        val today = LocalDate.now()
        val profile = UserProfile(dailyStepGoal = 1000, currentStreak = 0, longestStreak = 1)
        whenever(userProfileRepository.getUserProfile()).thenReturn(flowOf(profile))
        whenever(healthRepository.getStatsForDateRange(any(), any())).thenReturn(
            flowOf(
                listOf(
                    DailyStats(date = today.minusDays(2), steps = 2000),
                    DailyStats(date = today.minusDays(1), steps = 5000)
                )
            )
        )

        createViewModel(onboardingCompleted = true)
        advanceUntilIdle()

        verify(userProfileRepository).updateProfile(
            profile.copy(currentStreak = 2, longestStreak = 2)
        )
    }

    @Test
    fun `missing yesterday without a freeze resets the streak to zero`() = runTest {
        val today = LocalDate.now()
        val profile = UserProfile(dailyStepGoal = 1000, currentStreak = 2, longestStreak = 2)
        whenever(userProfileRepository.getUserProfile()).thenReturn(flowOf(profile))
        whenever(healthRepository.getStatsForDateRange(any(), any())).thenReturn(
            flowOf(listOf(DailyStats(date = today.minusDays(2), steps = 5000)))
        )

        createViewModel(onboardingCompleted = true)
        advanceUntilIdle()

        verify(userProfileRepository).updateProfile(
            profile.copy(currentStreak = 0, longestStreak = 2)
        )
    }
}
