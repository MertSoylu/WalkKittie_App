package com.mert.paticat.ui.screens.walk

/** Walking tempo band derived from cadence. [multiplier] scales coins earned per step. */
enum class TempoTier(val multiplier: Float) {
    EASY(1f),
    BRISK(1.5f),
    FAST(2f),
    CAPPED(1f)
}

/** Live view of the walk in progress. Inactive when no walk is running. */
data class WalkSessionState(
    val active: Boolean = false,
    val paused: Boolean = false,
    val startTime: Long = 0L,
    val elapsedSec: Int = 0,
    val targetMin: Int? = null,
    val steps: Int = 0,
    val cadence: Int = 0,
    val tier: TempoTier = TempoTier.EASY,
    val briskSec: Int = 0,
    val coins: Int = 0,
    val distanceKm: Double = 0.0,
    val calories: Int = 0
)

/** Result shown after a walk is finished. */
data class WalkSummary(
    val durationSec: Int,
    val steps: Int,
    val distanceKm: Double,
    val calories: Int,
    val avgCadence: Int,
    val briskSec: Int,
    val coinsEarned: Int,
    val tokensEarned: Int,
    val goalMet: Boolean,
    val hadTarget: Boolean = false
)
