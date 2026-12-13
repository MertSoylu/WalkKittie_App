package com.mert.paticat.data.repository

import com.mert.paticat.data.local.dao.DailyStatsDao
import com.mert.paticat.data.local.entity.DailyStatsEntity
import com.mert.paticat.data.local.toDbString
import com.mert.paticat.data.local.toDomain
import com.mert.paticat.domain.model.DailyStats
import com.mert.paticat.domain.repository.HealthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of HealthRepository.
 * Handles local storage for step and calorie data.
 */
@Singleton
class HealthRepositoryImpl @Inject constructor(
    private val dailyStatsDao: DailyStatsDao
) : HealthRepository {

    private val today: String get() = LocalDate.now().toDbString()

    override fun getTodayStats(): Flow<DailyStats> {
        return dailyStatsDao.getStatsForDate(today).map { entity ->
            entity?.toDomain() ?: DailyStats(date = LocalDate.now())
        }
    }

    override fun getStatsForDate(date: LocalDate): Flow<DailyStats?> {
        return dailyStatsDao.getStatsForDate(date.toDbString()).map { it?.toDomain() }
    }

    override fun getStatsForDateRange(start: LocalDate, end: LocalDate): Flow<List<DailyStats>> {
        return dailyStatsDao.getStatsInRange(
            start.toDbString(),
            end.toDbString()
        ).map { list -> list.map { it.toDomain() } }
    }

    override fun getAllStats(): Flow<List<DailyStats>> {
        return dailyStatsDao.getAllStats().map { list -> list.map { it.toDomain() } }
    }

    override fun getTotalSteps(): Flow<Long> = dailyStatsDao.getTotalSteps()

    override fun getActiveDayCount(): Flow<Int> = dailyStatsDao.getActiveDayCount()

    override suspend fun updateSteps(steps: Int) {
        val dateKey = today
        val existing = dailyStatsDao.getStatsForDateOnce(dateKey)
        if (existing != null) {
            dailyStatsDao.updateSteps(dateKey, steps)
        } else {
            dailyStatsDao.insertDailyStats(DailyStatsEntity(date = dateKey, steps = steps))
        }
    }

    override suspend fun updateCalories(calories: Int) {
        val dateKey = today
        val existing = dailyStatsDao.getStatsForDateOnce(dateKey)
        if (existing != null) {
            dailyStatsDao.updateCalories(dateKey, calories)
        } else {
            dailyStatsDao.insertDailyStats(DailyStatsEntity(date = dateKey, caloriesBurned = calories))
        }
    }

    override suspend fun updateTodayStepGoal(stepGoal: Int) {
        val dateKey = today
        if (dailyStatsDao.getStatsForDateOnce(dateKey) != null) {
            dailyStatsDao.updateStepGoal(dateKey, stepGoal)
        }
    }
}
