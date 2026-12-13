package com.mert.paticat

import com.mert.paticat.data.local.dao.DailyStatsDao
import com.mert.paticat.data.local.entity.DailyStatsEntity
import com.mert.paticat.data.repository.HealthRepositoryImpl
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.LocalDate

class HealthRepositoryImplTest {

    private lateinit var dao: DailyStatsDao
    private lateinit var repository: HealthRepositoryImpl

    @Before
    fun setup() {
        dao = mock()
        repository = HealthRepositoryImpl(dao)
    }

    @Test
    fun `updateSteps inserts a new row when none exists for today`() = runTest {
        whenever(dao.getStatsForDateOnce(any())).thenReturn(null)

        repository.updateSteps(1200)

        val captor = argumentCaptor<DailyStatsEntity>()
        verify(dao).insertDailyStats(captor.capture())
        assertEquals(1200, captor.firstValue.steps)
        assertEquals(LocalDate.now().toString(), captor.firstValue.date)
    }

    @Test
    fun `updateSteps overwrites steps of today's existing row`() = runTest {
        val today = LocalDate.now().toString()
        whenever(dao.getStatsForDateOnce(any())).thenReturn(DailyStatsEntity(date = today, steps = 500))

        repository.updateSteps(900)

        verify(dao).updateSteps(any(), eq(900))
    }

    @Test
    fun `updateTodayStepGoal updates today's row when it exists and skips when absent`() = runTest {
        val today = LocalDate.now().toString()
        whenever(dao.getStatsForDateOnce(today)).thenReturn(DailyStatsEntity(date = today, steps = 500, stepGoal = 8000))

        repository.updateTodayStepGoal(5000)

        verify(dao).updateStepGoal(today, 5000)
    }

    @Test
    fun `updateTodayStepGoal does nothing when no row exists for today`() = runTest {
        val today = LocalDate.now().toString()
        whenever(dao.getStatsForDateOnce(today)).thenReturn(null)

        repository.updateTodayStepGoal(5000)

        verify(dao, never()).updateStepGoal(any(), any())
    }
}
