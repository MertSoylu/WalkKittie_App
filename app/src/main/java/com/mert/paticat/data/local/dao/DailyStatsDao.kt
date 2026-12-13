package com.mert.paticat.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mert.paticat.data.local.entity.DailyStatsEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for DailyStatsEntity operations.
 */
@Dao
interface DailyStatsDao {

    @Query("SELECT * FROM daily_stats WHERE date = :date")
    fun getStatsForDate(date: String): Flow<DailyStatsEntity?>

    @Query("SELECT * FROM daily_stats WHERE date = :date")
    suspend fun getStatsForDateOnce(date: String): DailyStatsEntity?

    @Query("SELECT * FROM daily_stats WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    fun getStatsInRange(startDate: String, endDate: String): Flow<List<DailyStatsEntity>>

    @Query("SELECT * FROM daily_stats ORDER BY date ASC")
    fun getAllStats(): Flow<List<DailyStatsEntity>>

    @Query("SELECT COALESCE(SUM(steps), 0) FROM daily_stats")
    fun getTotalSteps(): Flow<Long>

    @Query("SELECT COUNT(*) FROM daily_stats WHERE steps > 0")
    fun getActiveDayCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyStats(stats: DailyStatsEntity)

    @Update
    suspend fun updateStats(stats: DailyStatsEntity)

    @Query("UPDATE daily_stats SET steps = :steps WHERE date = :date")
    suspend fun updateSteps(date: String, steps: Int)

    @Query("UPDATE daily_stats SET caloriesBurned = :calories WHERE date = :date")
    suspend fun updateCalories(date: String, calories: Int)

    @Query("UPDATE daily_stats SET stepGoal = :stepGoal WHERE date = :date")
    suspend fun updateStepGoal(date: String, stepGoal: Int)
}
