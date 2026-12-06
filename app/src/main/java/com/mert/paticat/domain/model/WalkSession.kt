package com.mert.paticat.domain.model

import java.time.LocalDate

/**
 * A finished walk. [targetDurationMin] is 0 for a free walk without a target.
 * [briskSeconds] is the time spent at BRISK or faster tempo.
 */
data class WalkSession(
    val id: Long = 0L,
    val date: LocalDate,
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
