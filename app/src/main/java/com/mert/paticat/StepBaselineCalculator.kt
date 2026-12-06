package com.mert.paticat

import com.mert.paticat.domain.model.EconomyConfig

/**
 * Persisted step state for the day currently being counted.
 *
 * Steps for the day are always `offset + lastReading`. The offset only changes when the
 * counter restarts (reboot) or a new day begins, so the total survives service restarts and
 * process death without re-reading the database.
 *
 * @property date               local date (yyyy-MM-dd) this state belongs to
 * @property offset             steps counted before [lastReading] in the current counter session
 * @property lastReading        last cumulative sensor value (or detector count) observed
 * @property elapsedAtReadingMs SystemClock.elapsedRealtime() when [lastReading] was stored;
 *                              elapsed time going backwards means the device rebooted since
 * @property rewardedSteps      steps of [date] that have already produced gold
 */
data class StepBaseline(
    val date: String,
    val offset: Long,
    val lastReading: Long,
    val elapsedAtReadingMs: Long,
    val rewardedSteps: Long = 0L
) {
    val steps: Long get() = offset + lastReading
}

/** A previous day whose final totals must be written before the new day takes over. */
data class ClosedDay(val date: String, val steps: Long, val rewardedSteps: Long)

/**
 * Result of feeding one reading into [StepBaselineCalculator.advance].
 * [state].rewardedSteps is only the carried value; the caller updates it after paying gold.
 */
data class BaselineAdvance(
    val state: StepBaseline,
    val closedDay: ClosedDay?,
    val rebooted: Boolean
)

/** Gold due for a step total, and the cursor to store once it has been paid. */
data class RewardGrant(val coins: Int, val rewardedSteps: Long)

/**
 * Pure step math: baseline handling across reboots, midnight rollover, process death,
 * gold cursor and the derived daily metrics. No Android types, so it is unit-testable.
 */
object StepBaselineCalculator {

    /** Walking cadence used to estimate active minutes from a step total. */
    const val STEPS_PER_ACTIVE_MINUTE = 100

    private const val DEFAULT_WEIGHT_KG = 70f

    /**
     * Folds one cumulative [reading] into the persisted state.
     *
     * @param previous           stored state, or null on first run / after the state was lost
     * @param today              local date of this reading
     * @param reading            cumulative counter value, or detector count since [baselineReading]
     * @param elapsedMs          SystemClock.elapsedRealtime() at processing time
     * @param seedSteps          steps already stored for [today] in the database (used only when [previous] is null)
     * @param baselineReading    reading that corresponds to [seedSteps] when [previous] is null
     * @param initialRewardedSteps gold cursor to adopt when [previous] is null (migration from older storage)
     * @param counterResetsOnReboot false for TYPE_STEP_DETECTOR, whose count never restarts
     */
    fun advance(
        previous: StepBaseline?,
        today: String,
        reading: Long,
        elapsedMs: Long,
        seedSteps: Long = 0L,
        baselineReading: Long = reading,
        initialRewardedSteps: Long = 0L,
        counterResetsOnReboot: Boolean = true
    ): BaselineAdvance {
        if (previous == null) {
            val seed = seedSteps.coerceAtLeast(0L)
            val state = StepBaseline(
                date = today,
                offset = seed - baselineReading,
                lastReading = reading,
                elapsedAtReadingMs = elapsedMs,
                rewardedSteps = initialRewardedSteps.coerceIn(0L, seed)
            )
            return BaselineAdvance(state, closedDay = null, rebooted = false)
        }

        val rebooted = counterResetsOnReboot &&
            (reading < previous.lastReading || elapsedMs < previous.elapsedAtReadingMs)

        // A clock set backwards must not move stats into an earlier day; keep the active day.
        val activeDate = if (today < previous.date) previous.date else today

        if (activeDate == previous.date) {
            // Reboot: the steps known so far become the new offset, the counter restarts at zero.
            val offset = if (rebooted) previous.steps else previous.offset
            val state = StepBaseline(previous.date, offset, reading, elapsedMs, previous.rewardedSteps)
            return BaselineAdvance(state, closedDay = null, rebooted = rebooted)
        }

        // Midnight passed. The previous day is closed at its last known total. Steps since that
        // reading (unknown day, but real) are credited to the new day so nothing is lost.
        val closed = ClosedDay(previous.date, previous.steps, previous.rewardedSteps)
        val offset = if (rebooted) 0L else -previous.lastReading
        val state = StepBaseline(activeDate, offset, reading, elapsedMs, rewardedSteps = 0L)
        return BaselineAdvance(state, closedDay = closed, rebooted = rebooted)
    }

    /**
     * Gold for [steps] not yet rewarded. Returns the new cursor; calling it again with that cursor
     * yields zero coins, which is what prevents double payment.
     */
    fun rewardsFor(
        steps: Long,
        rewardedSteps: Long,
        stepsPerCoin: Int = EconomyConfig.STEPS_PER_COIN
    ): RewardGrant {
        val due = steps - rewardedSteps
        if (due < stepsPerCoin) return RewardGrant(coins = 0, rewardedSteps = rewardedSteps)
        val coins = due / stepsPerCoin
        return RewardGrant(
            coins = coins.toInt(),
            rewardedSteps = rewardedSteps + coins * stepsPerCoin
        )
    }

    /** Same formula the app has always used: 0.04 kcal per step at 70 kg, scaled by weight. */
    fun caloriesFor(steps: Int, weightKg: Float = DEFAULT_WEIGHT_KG): Int {
        val caloriesPerStep = 0.04f * (weightKg / DEFAULT_WEIGHT_KG)
        return (steps * caloriesPerStep).toInt()
    }

    /** Average stride of 0.762 m, adjusted by weight as a rough proxy for height. */
    fun distanceKmFor(steps: Int, weightKg: Float = DEFAULT_WEIGHT_KG): Double {
        val strideMeters = 0.762 * (weightKg / DEFAULT_WEIGHT_KG.toDouble()).coerceIn(0.8, 1.3)
        return (steps * strideMeters) / 1000.0
    }

    fun activeMinutesFor(steps: Int): Int = steps / STEPS_PER_ACTIVE_MINUTE
}
