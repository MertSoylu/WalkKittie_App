package com.mert.paticat.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity for daily health statistics.
 */
@Entity(tableName = "daily_stats")
data class DailyStatsEntity(
    @PrimaryKey
    val date: String,  // Format: yyyy-MM-dd
    val steps: Int = 0,
    val caloriesBurned: Int = 0,
    val distanceKm: Double = 0.0,
    val activeMinutes: Int = 0,
    val lastSyncTime: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0")
    val stepGoal: Int = 0
)
