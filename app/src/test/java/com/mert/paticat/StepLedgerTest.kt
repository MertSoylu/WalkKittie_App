package com.mert.paticat

import com.mert.paticat.data.local.dao.DailyStatsDao
import com.mert.paticat.data.local.entity.DailyStatsEntity
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.model.UserProfile
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class StepLedgerTest {

    private val day1 = "2026-03-01"
    private val day2 = "2026-03-02"

    private lateinit var dao: DailyStatsDao
    private lateinit var catRepository: CatRepository
    private lateinit var profileRepository: UserProfileRepository
    private lateinit var stepCounterManager: StepCounterManager
    private lateinit var stateStore: StepStateStore
    private lateinit var walkSessionManager: WalkSessionManager
    private lateinit var preferencesRepository: UserPreferencesRepository
    private lateinit var ledger: StepLedger

    private var stored: StepBaseline? = null

    @Before
    fun setup() {
        dao = mock()
        catRepository = mock()
        profileRepository = mock()
        stepCounterManager = mock()
        stateStore = mock()
        walkSessionManager = mock()
        preferencesRepository = mock()
        runBlocking {
            whenever(walkSessionManager.consumeSteps(any(), any())).thenReturn(false)
            whenever(preferencesRepository.claimDailyGoalReward(any())).thenReturn(false)
        }

        stored = null
        whenever(stateStore.load()).thenAnswer { stored }
        whenever(stateStore.save(any())).thenAnswer {
            stored = it.getArgument<StepBaseline>(0)
            true
        }
        whenever(stateStore.loadLegacyProgress()).thenReturn(null)
        runBlocking { whenever(profileRepository.getUserProfileOnce()).thenReturn(UserProfile()) }

        ledger = StepLedger(
            dao,
            catRepository,
            profileRepository,
            stepCounterManager,
            stateStore,
            walkSessionManager,
            preferencesRepository
        )
    }

    @Test
    fun `steps taken by a running walk are not paid passively`() = runTest {
        whenever(walkSessionManager.consumeSteps(any(), any())).thenReturn(true)

        ledger.recordCounter(reading = 5_000L, elapsedMs = 1_000L, today = day1)
        ledger.recordCounter(reading = 5_250L, elapsedMs = 2_000L, today = day1)

        verify(catRepository, never()).addCoins(any(), any(), anyOrNull())
        verify(walkSessionManager).consumeSteps(from = 0L, to = 250L)
        assertEquals(250L, stored!!.rewardedSteps)
    }

    @Test
    fun `250 counted steps pay one coin, store the cursor and publish the live count`() = runTest {
        ledger.recordCounter(reading = 5_000L, elapsedMs = 1_000L, today = day1)
        ledger.recordCounter(reading = 5_250L, elapsedMs = 2_000L, today = day1)

        verify(catRepository).addCoins(1, EconomySource.STEP_REWARD, null)
        assertEquals(150L, stored!!.rewardedSteps)
        verify(stepCounterManager).updateLiveSteps(day1, 250)
    }

    @Test
    fun `passive steps taken before a walk do not leak into the walk and still earn passive gold later`() = runTest {
        // 140 passive steps first (below 150 threshold -> 0 coins, rewardedSteps = 0)
        ledger.recordCounter(reading = 5_000L, elapsedMs = 1_000L, today = day1)
        ledger.recordCounter(reading = 5_140L, elapsedMs = 2_000L, today = day1)
        assertEquals(0L, stored!!.rewardedSteps)

        // Start a walk and take 10 steps -> only those 10 steps go to the walk!
        whenever(walkSessionManager.consumeSteps(any(), any())).thenReturn(true)
        ledger.recordCounter(reading = 5_150L, elapsedMs = 3_000L, today = day1)
        verify(walkSessionManager).consumeSteps(from = 140L, to = 150L)
        assertEquals(10L, stored!!.rewardedSteps)
        verify(catRepository, never()).addCoins(any(), any(), anyOrNull())

        // Walk ends; 10 more passive steps finish the 140 + 10 = 150 passive step coin
        whenever(walkSessionManager.consumeSteps(any(), any())).thenReturn(false)
        ledger.recordCounter(reading = 5_160L, elapsedMs = 4_000L, today = day1)
        verify(catRepository).addCoins(1, EconomySource.STEP_REWARD, null)
        assertEquals(160L, stored!!.rewardedSteps)
    }

    @Test
    fun `restoring without step prefs while today has seeded steps does not double-pay gold`() = runTest {
        whenever(dao.getStatsForDateOnce(day1)).thenReturn(DailyStatsEntity(date = day1, steps = 600))

        ledger.recordCounter(reading = 1_000L, elapsedMs = 5_000L, today = day1)

        verify(catRepository, never()).addCoins(any(), any(), anyOrNull())
        assertEquals(600L, stored!!.steps)
        assertEquals(600L, stored!!.rewardedSteps)
    }

    @Test
    fun `reset clears persisted step baseline`() = runTest {
        whenever(stateStore.clear()).thenReturn(true)

        ledger.reset()

        verify(stateStore).clear()
    }

    @Test
    fun `reaching daily step goal awards bonus coins and play token once`() = runTest {
        whenever(profileRepository.getUserProfileOnce()).thenReturn(UserProfile(dailyStepGoal = 1_000))
        whenever(preferencesRepository.claimDailyGoalReward(any())).thenReturn(true, false)

        ledger.recordCounter(reading = 0L, elapsedMs = 1_000L, today = day1)
        val first = ledger.recordCounter(reading = 1_000L, elapsedMs = 2_000L, today = day1)
        val second = ledger.recordCounter(reading = 1_100L, elapsedMs = 3_000L, today = day1)

        assertTrue(first.justReachedGoal)
        assertFalse(second.justReachedGoal)
        verify(catRepository).addCoins(EconomyConfig.DAILY_GOAL_GOLD_REWARD, EconomySource.DAILY_GOAL_REWARD, day1)
        verify(catRepository).addPlayTokens(EconomyConfig.DAILY_GOAL_TOKEN_REWARD)
    }

    @Test
    fun `reading the same total again never pays twice`() = runTest {
        ledger.recordCounter(5_000L, 1_000L, day1)
        ledger.recordCounter(5_250L, 2_000L, day1)
        ledger.recordCounter(5_250L, 3_000L, day1)

        verify(catRepository, times(1)).addCoins(any(), any(), anyOrNull())
    }

    @Test
    fun `reboot keeps the total and pays only for steps after the last payout`() = runTest {
        ledger.recordCounter(0L, 1_000L, day1)
        ledger.recordCounter(900L, 2_000L, day1)
        ledger.recordCounter(120L, 500L, day1)

        verify(catRepository, times(1)).addCoins(6, EconomySource.STEP_REWARD, null)
        assertEquals(1_020L, stored!!.steps)
    }

    @Test
    fun `midnight writes the closed day and pays its unrewarded remainder once`() = runTest {
        stored = StepBaseline(day1, offset = 0L, lastReading = 450L, elapsedAtReadingMs = 1_000L, rewardedSteps = 300L)

        ledger.recordCounter(reading = 460L, elapsedMs = 2_000L, today = day2)

        verify(catRepository).addCoins(1, EconomySource.STEP_REWARD, null)
        val captor = argumentCaptor<DailyStatsEntity>()
        verify(dao, atLeastOnce()).insertDailyStats(captor.capture())
        assertTrue(captor.allValues.any { it.date == day1 && it.steps == 450 })
        assertTrue(captor.allValues.any { it.date == day2 && it.steps == 10 })
    }

    @Test
    fun `when the state cannot be saved nothing is paid`() = runTest {
        ledger.recordCounter(0L, 1_000L, day1)
        whenever(stateStore.save(any())).thenReturn(false)

        val result = runCatching { ledger.recordCounter(300L, 2_000L, day1) }

        assertTrue(result.isFailure)
        verify(catRepository, never()).addCoins(any(), any(), anyOrNull())
    }
}
