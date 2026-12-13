package com.mert.paticat

import android.content.Context
import com.mert.paticat.data.local.dao.DailyStatsDao
import com.mert.paticat.data.local.entity.DailyStatsEntity
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Today's totals after a reading was applied. */
data class StepSnapshot(
    val date: String,
    val steps: Int,
    val stepGoal: Int,
    val justReachedGoal: Boolean = false
)

/** Gold cursor written by the pre-baseline step service, used once to avoid paying twice. */
data class LegacyProgress(val date: String, val rewardedSteps: Long)

/**
 * SharedPreferences persistence for [StepBaseline]. Writes use commit() so the state is on disk
 * before gold is paid; a false return means nothing must be paid for that reading.
 */
@Singleton
class StepStateStore @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): StepBaseline? {
        val date = prefs.getString(KEY_DATE, null) ?: return null
        return StepBaseline(
            date = date,
            offset = prefs.getLong(KEY_OFFSET, 0L),
            lastReading = prefs.getLong(KEY_LAST_READING, 0L),
            elapsedAtReadingMs = prefs.getLong(KEY_ELAPSED, 0L),
            rewardedSteps = prefs.getLong(KEY_REWARDED, 0L)
        )
    }

    /** Legacy state from the previous implementation, present only right after an upgrade. */
    fun loadLegacyProgress(): LegacyProgress? {
        val date = prefs.getString(LEGACY_KEY_LAST_DATE, null) ?: return null
        return LegacyProgress(date, prefs.getInt(LEGACY_KEY_REWARD_CURSOR, 0).toLong())
    }

    fun save(state: StepBaseline): Boolean = prefs.edit()
        .putString(KEY_DATE, state.date)
        .putLong(KEY_OFFSET, state.offset)
        .putLong(KEY_LAST_READING, state.lastReading)
        .putLong(KEY_ELAPSED, state.elapsedAtReadingMs)
        .putLong(KEY_REWARDED, state.rewardedSteps)
        .remove(LEGACY_KEY_LAST_DATE)
        .remove(LEGACY_KEY_REWARD_CURSOR)
        .remove(LEGACY_KEY_INITIAL_SENSOR)
        .commit()

    /** Clears all persisted step baseline state (used on full data reset). */
    fun clear(): Boolean = prefs.edit().clear().commit()

    private companion object {
        // Shared file name with UserPreferencesRepository and BootReceiver
        const val PREFS_NAME = "walkkittie_step_prefs"
        const val KEY_DATE = "step_baseline_date"
        const val KEY_OFFSET = "step_baseline_offset"
        const val KEY_LAST_READING = "step_baseline_reading"
        const val KEY_ELAPSED = "step_baseline_elapsed"
        const val KEY_REWARDED = "step_baseline_rewarded"
        const val LEGACY_KEY_LAST_DATE = "last_date"
        const val LEGACY_KEY_REWARD_CURSOR = "reward_steps_cursor"
        const val LEGACY_KEY_INITIAL_SENSOR = "initial_sensor_val"
    }
}

/**
 * Turns sensor readings into persisted steps: baseline state, daily_stats rows, gold rewards
 * and the live counter. Calls are serialised so concurrent readings cannot pay the same steps twice.
 */
@Singleton
class StepLedger @Inject constructor(
    private val dailyStatsDao: DailyStatsDao,
    private val catRepository: CatRepository,
    private val userProfileRepository: UserProfileRepository,
    private val stepCounterManager: StepCounterManager,
    private val stateStore: StepStateStore,
    private val walkSessionManager: WalkSessionManager,
    private val userPreferencesRepository: UserPreferencesRepository
) {

    private val mutex = Mutex()

    /** Applies a cumulative TYPE_STEP_COUNTER value. */
    suspend fun recordCounter(reading: Long, elapsedMs: Long, today: String): StepSnapshot =
        mutex.withLock {
            process(today, elapsedMs, counterResetsOnReboot = true, baselineReading = null) { reading }
        }

    /** Applies [count] new TYPE_STEP_DETECTOR events; the detector count never restarts. */
    suspend fun recordDetections(count: Long, elapsedMs: Long, today: String): StepSnapshot =
        mutex.withLock {
            process(today, elapsedMs, counterResetsOnReboot = false, baselineReading = 0L) { previous ->
                (previous?.lastReading ?: 0L) + count
            }
        }

    /** Clears persisted step baseline under the ledger lock (used on full data reset). */
    suspend fun reset() {
        mutex.withLock {
            stateStore.clear()
        }
    }

    private suspend fun process(
        today: String,
        elapsedMs: Long,
        counterResetsOnReboot: Boolean,
        baselineReading: Long?,
        readingFor: (StepBaseline?) -> Long
    ): StepSnapshot {
        val previous = stateStore.load()
        val reading = readingFor(previous)

        var seed = 0L
        var initialRewarded = 0L
        var legacyPayout = 0
        if (previous == null) {
            seed = dailyStatsDao.getStatsForDateOnce(today)?.steps?.toLong() ?: 0L
            val legacy = stateStore.loadLegacyProgress()
            if (legacy != null) {
                if (legacy.date == today) {
                    initialRewarded = legacy.rewardedSteps
                } else {
                    // Old day that was never paid out before the upgrade
                    val legacySteps = dailyStatsDao.getStatsForDateOnce(legacy.date)?.steps?.toLong() ?: 0L
                    legacyPayout = StepBaselineCalculator.rewardsFor(legacySteps, legacy.rewardedSteps).coins
                }
            } else if (seed > 0L) {
                // Restored from backup or cleared prefs while today's steps already exist in DB:
                // assume whole-coin steps were already rewarded so restore cannot double-pay gold.
                initialRewarded = (seed / EconomyConfig.STEPS_PER_COIN) * EconomyConfig.STEPS_PER_COIN
            }
        }

        val advance = StepBaselineCalculator.advance(
            previous = previous,
            today = today,
            reading = reading,
            elapsedMs = elapsedMs,
            seedSteps = seed,
            baselineReading = baselineReading ?: reading,
            initialRewardedSteps = initialRewarded,
            counterResetsOnReboot = counterResetsOnReboot
        )

        // Only steps newly counted on this reading belong to an active walk, not unpaid passive
        // steps taken before the walk started (or while paused). Move the passive cursor forward
        // by only those walk steps so passive remainders are neither lost nor paid twice.
        val previousDaySteps = if (advance.closedDay != null) 0L else (previous?.steps ?: seed)
        val newSteps = (advance.state.steps - previousDaySteps).coerceAtLeast(0L)
        val walkTookSteps = newSteps > 0L && walkSessionManager.consumeSteps(
            from = previousDaySteps,
            to = advance.state.steps
        )
        val todayGrant = if (walkTookSteps) {
            RewardGrant(
                coins = 0,
                rewardedSteps = (advance.state.rewardedSteps + newSteps).coerceAtMost(advance.state.steps)
            )
        } else {
            StepBaselineCalculator.rewardsFor(advance.state.steps, advance.state.rewardedSteps)
        }
        val todayState = advance.state.copy(rewardedSteps = todayGrant.rewardedSteps)
        val closed = advance.closedDay
        val closedGrant = closed?.let { StepBaselineCalculator.rewardsFor(it.steps, it.rewardedSteps) }

        val nowMs = System.currentTimeMillis()
        val profile = userProfileRepository.getUserProfileOnce()
        val stepGoal = profile?.dailyStepGoal ?: DEFAULT_STEP_GOAL

        // Absolute totals first (safe to repeat), then the cursor, then gold. If any step before
        // the cursor commit fails, nothing was paid and the next reading simply redoes this work.
        closed?.let { persistDay(it.date, it.steps, stepGoal, nowMs) }
        persistDay(todayState.date, todayState.steps, stepGoal, nowMs)
        check(stateStore.save(todayState)) { "Step state could not be written" }

        if (legacyPayout > 0) {
            catRepository.addCoins(amount = legacyPayout, source = EconomySource.STEP_RECONCILIATION)
        }
        if (closedGrant != null && closedGrant.coins > 0) {
            catRepository.addCoins(amount = closedGrant.coins, source = EconomySource.STEP_REWARD)
        }
        if (todayGrant.coins > 0) {
            catRepository.addCoins(amount = todayGrant.coins, source = EconomySource.STEP_REWARD)
        }

        val steps = todayState.steps.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        var justReachedGoal = false
        if (steps >= 100) {
            userPreferencesRepository.markWelcomeWalked()
        }
        if (steps >= stepGoal && stepGoal > 0) {
            val parsedDate = runCatching { LocalDate.parse(todayState.date) }.getOrElse { LocalDate.now() }
            if (userPreferencesRepository.claimDailyGoalReward(parsedDate)) {
                catRepository.addCoins(
                    amount = EconomyConfig.DAILY_GOAL_GOLD_REWARD,
                    source = EconomySource.DAILY_GOAL_REWARD,
                    note = todayState.date
                )
                catRepository.addPlayTokens(EconomyConfig.DAILY_GOAL_TOKEN_REWARD)
                justReachedGoal = true
            }
        }

        stepCounterManager.updateLiveSteps(todayState.date, steps)
        return StepSnapshot(
            date = todayState.date,
            steps = steps,
            stepGoal = stepGoal,
            justReachedGoal = justReachedGoal
        )
    }

    /** Writes absolute totals for [date]. Idempotent, so repeating it never changes the result. */
    private suspend fun persistDay(date: String, steps: Long, stepGoal: Int, nowMs: Long) {
        val total = steps.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        val calories = StepBaselineCalculator.caloriesFor(total)
        val distance = StepBaselineCalculator.distanceKmFor(total)
        val minutes = StepBaselineCalculator.activeMinutesFor(total)

        val existing = dailyStatsDao.getStatsForDateOnce(date)
        if (existing != null) {
            dailyStatsDao.updateStats(
                existing.copy(
                    steps = total,
                    caloriesBurned = calories,
                    distanceKm = distance,
                    activeMinutes = minutes,
                    lastSyncTime = nowMs,
                    stepGoal = if (existing.stepGoal > 0) existing.stepGoal else stepGoal
                )
            )
        } else {
            dailyStatsDao.insertDailyStats(
                DailyStatsEntity(
                    date = date,
                    steps = total,
                    caloriesBurned = calories,
                    distanceKm = distance,
                    activeMinutes = minutes,
                    lastSyncTime = nowMs,
                    stepGoal = stepGoal
                )
            )
        }
    }

    private companion object {
        const val DEFAULT_STEP_GOAL = 8000
    }
}
