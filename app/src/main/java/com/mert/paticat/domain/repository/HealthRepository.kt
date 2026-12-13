package com.mert.paticat.domain.repository

import com.mert.paticat.domain.model.DailyStats
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Daily health statistics (steps, calories, distance, active minutes).
 */
interface HealthRepository {
    fun getTodayStats(): Flow<DailyStats>
    fun getStatsForDate(date: LocalDate): Flow<DailyStats?>
    fun getStatsForDateRange(start: LocalDate, end: LocalDate): Flow<List<DailyStats>>
    fun getAllStats(): Flow<List<DailyStats>>
    fun getTotalSteps(): Flow<Long>
    fun getActiveDayCount(): Flow<Int>

    suspend fun updateSteps(steps: Int)
    suspend fun updateCalories(calories: Int)
    suspend fun updateTodayStepGoal(stepGoal: Int)
}
