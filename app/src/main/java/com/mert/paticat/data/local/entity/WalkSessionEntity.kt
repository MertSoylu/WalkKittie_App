package com.mert.paticat.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One finished walk. [date] is stored as yyyy-MM-dd.
 */
@Entity(tableName = "walk_sessions")
data class WalkSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val date: String,
    val startTime: Long,
    val endTime: Long,
    val durationSec: Int,
    val targetDurationMin: Int,
    val steps: Int,
    val distanceKm: Double,
    val calories: Int,
    val avgCadence: Int,
    val briskSeconds: Int,
    val coinsEarned: Int,
    val tokensEarned: Int
)
