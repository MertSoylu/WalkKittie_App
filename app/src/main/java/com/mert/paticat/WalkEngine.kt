package com.mert.paticat

import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.WalkSession
import com.mert.paticat.ui.screens.walk.TempoTier
import com.mert.paticat.ui.screens.walk.WalkSessionState
import com.mert.paticat.ui.screens.walk.WalkSummary
import java.time.Instant
import java.time.ZoneId

/** Sliding window of step batches. Cadence is the window's steps scaled to steps per minute. */
class CadenceWindow(private val windowMs: Long = WINDOW_MS) {

    private class Batch(val atMs: Long, val steps: Int)

    private val batches = ArrayDeque<Batch>()
    private var total = 0

    fun add(atMs: Long, steps: Int) {
        if (steps <= 0) return
        batches.addLast(Batch(atMs, steps))
        total += steps
    }

    /** Steps counted in the window that ends at [nowMs]. Batches at or before the cutoff are dropped. */
    fun stepsIn(nowMs: Long): Int {
        val cutoff = nowMs - windowMs
        while (batches.isNotEmpty() && batches.first().atMs <= cutoff) {
            total -= batches.removeFirst().steps
        }
        return total
    }

    /** Steps per minute measured over the window. */
    fun cadence(nowMs: Long): Int = (stepsIn(nowMs) * 60_000L / windowMs).toInt()

    fun clear() {
        batches.clear()
        total = 0
    }

    companion object {
        const val WINDOW_MS = 20_000L
    }
}

/** Result of one coin accrual step: coins paid now and the fractional remainder carried forward. */
data class CoinStep(val coins: Int, val remainder: Long)

/** Pure tempo and reward rules for walks. */
object WalkTempo {
    const val BRISK_FROM_CADENCE = 95
    const val FAST_FROM_CADENCE = 125
    /** Above this cadence the phone is assumed to be shaken, so the tier is capped. */
    const val CAPPED_ABOVE_CADENCE = 215

    const val MIN_TOKEN_STEPS = 500
    const val FAST_BONUS_MS = 5 * 60_000L

    /** Coins are tracked in units of 1/10 of a step-rate coin to keep the multipliers exact. */
    const val COIN_UNITS = EconomyConfig.STEPS_PER_COIN * 10L

    /** Longest gap a single tick may account for, surviving short Doze delays without inventing huge gaps. */
    const val MAX_TICK_GAP_MS = 30_000L

    fun tierFor(cadence: Int): TempoTier = when {
        cadence > CAPPED_ABOVE_CADENCE -> TempoTier.CAPPED
        cadence >= FAST_FROM_CADENCE -> TempoTier.FAST
        cadence >= BRISK_FROM_CADENCE -> TempoTier.BRISK
        else -> TempoTier.EASY
    }

    /** Coin units per step: the tier multiplier in tenths (EASY 10, BRISK 15, FAST 20, CAPPED 10). */
    fun coinWeight(tier: TempoTier): Int = Math.round(tier.multiplier * 10f)

    /** Adds [steps] at [tier] to the fractional [remainder] and returns the whole coins that became due. */
    fun accrue(remainder: Long, steps: Int, tier: TempoTier): CoinStep {
        val units = remainder + steps.toLong() * coinWeight(tier)
        return CoinStep(coins = (units / COIN_UNITS).toInt(), remainder = units % COIN_UNITS)
    }

    fun tokensFor(steps: Int, fastMs: Long): Int {
        if (steps < MIN_TOKEN_STEPS) return 0
        return 1 + if (fastMs >= FAST_BONUS_MS) 1 else 0
    }
}

/** Accumulated counters of a walk. All time values are milliseconds of walking, pauses excluded. */
data class WalkCounters(
    val activeMs: Long = 0L,
    val briskMs: Long = 0L,
    val fastMs: Long = 0L,
    val steps: Int = 0,
    val coins: Int = 0,
    val coinRemainder: Long = 0L
)

/**
 * State machine for one walk, free of Android and coroutine types so it can be unit-tested.
 * The caller serialises access (WalkSessionManager holds a mutex) and supplies the clock.
 */
class WalkEngine(
    val startTimeMs: Long,
    val targetMin: Int?,
    nowMs: Long,
    counters: WalkCounters = WalkCounters(),
    paused: Boolean = false
) {
    var counters: WalkCounters = counters
        private set

    var paused: Boolean = paused
        private set

    private var lastTickMs: Long = nowMs
    private val window = CadenceWindow(windowMs = 12_000L)

    /** Accounts walking time since the previous tick. Paused time is not counted. */
    fun tick(nowMs: Long) {
        val gap = (nowMs - lastTickMs).coerceIn(0L, WalkTempo.MAX_TICK_GAP_MS)
        lastTickMs = nowMs
        if (paused || gap == 0L) return
        val tier = currentTier(nowMs)
        val brisk = tier == TempoTier.BRISK || tier == TempoTier.FAST
        counters = counters.copy(
            activeMs = counters.activeMs + gap,
            briskMs = counters.briskMs + if (brisk) gap else 0L,
            fastMs = counters.fastMs + if (tier == TempoTier.FAST) gap else 0L
        )
    }

    /** Applies [delta] steps seen at [nowMs]. Returns false (and changes nothing) while paused. */
    fun addSteps(delta: Int, nowMs: Long): Boolean {
        if (paused) return false
        tick(nowMs)
        if (delta <= 0) return true
        window.add(nowMs, delta)
        val step = WalkTempo.accrue(counters.coinRemainder, delta, currentTier(nowMs))
        counters = counters.copy(
            steps = counters.steps + delta,
            coins = counters.coins + step.coins,
            coinRemainder = step.remainder
        )
        return true
    }

    fun pause(nowMs: Long) {
        if (paused) return
        tick(nowMs)
        paused = true
        window.clear()
    }

    fun resume(nowMs: Long) {
        if (!paused) return
        paused = false
        lastTickMs = nowMs
    }

    fun cadence(nowMs: Long): Int = if (paused) 0 else window.cadence(nowMs)

    fun currentTier(nowMs: Long): TempoTier =
        if (paused) TempoTier.EASY else WalkTempo.tierFor(window.cadence(nowMs))

    fun toState(nowMs: Long): WalkSessionState = WalkSessionState(
        active = true,
        paused = paused,
        startTime = startTimeMs,
        elapsedSec = (counters.activeMs / 1000L).toInt(),
        targetMin = targetMin,
        steps = counters.steps,
        cadence = cadence(nowMs),
        tier = currentTier(nowMs),
        briskSec = (counters.briskMs / 1000L).toInt(),
        coins = counters.coins,
        distanceKm = StepBaselineCalculator.distanceKmFor(counters.steps),
        calories = StepBaselineCalculator.caloriesFor(counters.steps)
    )

    /** Final numbers for the summary screen. Flushes the time since the last tick first. */
    fun summary(nowMs: Long): WalkSummary {
        tick(nowMs)
        val c = counters
        val durationSec = (c.activeMs / 1000L).toInt()
        return WalkSummary(
            durationSec = durationSec,
            steps = c.steps,
            distanceKm = StepBaselineCalculator.distanceKmFor(c.steps),
            calories = StepBaselineCalculator.caloriesFor(c.steps),
            avgCadence = if (c.activeMs > 0L) (c.steps * 60_000L / c.activeMs).toInt() else 0,
            briskSec = (c.briskMs / 1000L).toInt(),
            coinsEarned = c.coins,
            tokensEarned = WalkTempo.tokensFor(c.steps, c.fastMs),
            goalMet = targetMin == null || durationSec >= targetMin * 60,
            hadTarget = targetMin != null
        )
    }

    /** Database row for a finished walk. [summary] must come from [summary] on this engine. */
    fun toRecord(summary: WalkSummary, endTimeMs: Long): WalkSession = WalkSession(
        date = Instant.ofEpochMilli(startTimeMs).atZone(ZoneId.systemDefault()).toLocalDate(),
        startTime = startTimeMs,
        endTime = endTimeMs,
        durationSec = summary.durationSec,
        targetDurationMin = targetMin ?: 0,
        steps = summary.steps,
        distanceKm = summary.distanceKm,
        calories = summary.calories,
        avgCadence = summary.avgCadence,
        briskSeconds = summary.briskSec,
        coinsEarned = summary.coinsEarned,
        tokensEarned = summary.tokensEarned
    )

    /** Compact text form for DataStore. Pause state is not stored; a restored walk starts paused. */
    fun encode(): String {
        val c = counters
        return listOf(
            FORMAT_VERSION,
            startTimeMs,
            targetMin ?: NO_TARGET,
            c.activeMs,
            c.briskMs,
            c.fastMs,
            c.steps,
            c.coins,
            c.coinRemainder
        ).joinToString(SEPARATOR)
    }

    companion object {
        private const val FORMAT_VERSION = "v2"
        private const val SEPARATOR = ","
        private const val NO_TARGET = -1
        private const val FIELD_COUNT = 9

        // v1 also stored body weight at index 3; it is skipped so a walk in progress survives the update.
        private const val LEGACY_FORMAT_VERSION = "v1"
        private const val LEGACY_FIELD_COUNT = 10

        /** Restores a walk from [encode] output. The restored walk is paused at [nowMs]. Null if unreadable. */
        fun decode(encoded: String, nowMs: Long): WalkEngine? {
            val raw = encoded.split(SEPARATOR)
            val parts = when {
                raw.size == FIELD_COUNT && raw[0] == FORMAT_VERSION -> raw
                raw.size == LEGACY_FIELD_COUNT && raw[0] == LEGACY_FORMAT_VERSION -> raw.filterIndexed { i, _ -> i != 3 }
                else -> return null
            }
            return try {
                val target = parts[2].toInt()
                WalkEngine(
                    startTimeMs = parts[1].toLong(),
                    targetMin = if (target == NO_TARGET) null else target,
                    nowMs = nowMs,
                    counters = WalkCounters(
                        activeMs = parts[3].toLong(),
                        briskMs = parts[4].toLong(),
                        fastMs = parts[5].toLong(),
                        steps = parts[6].toInt(),
                        coins = parts[7].toInt(),
                        coinRemainder = parts[8].toLong()
                    ),
                    paused = true
                )
            } catch (e: NumberFormatException) {
                null
            }
        }
    }
}
