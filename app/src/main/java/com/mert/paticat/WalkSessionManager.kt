package com.mert.paticat

import android.util.Log
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.WalkSessionRepository
import com.mert.paticat.ui.screens.walk.WalkSessionState
import com.mert.paticat.ui.screens.walk.WalkSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Runs the walk session: timer, cadence and tier, session coins, persistence and the summary.
 *
 * Steps are not read here. [StepLedger] owns the sensor and hands each newly counted range to
 * [consumeSteps]. While a walk is running and not paused those steps are paid by the walk, and
 * the passive step cursor moves past them, so no step is rewarded twice. Walk coins are held in
 * memory and credited once, when the walk is finished or cancelled.
 */
@Singleton
class WalkSessionManager @Inject constructor(
    private val catRepository: CatRepository,
    private val walkSessionRepository: WalkSessionRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val stepCounterManager: StepCounterManager
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Guards [engine] and the ticker. Ledger calls take it briefly and never wait on anything else. */
    private val mutex = Mutex()
    private var engine: WalkEngine? = null
    private var tickerJob: Job? = null
    private var lastPersistMs = 0L

    private val _state = MutableStateFlow(WalkSessionState())
    val state: StateFlow<WalkSessionState> = _state.asStateFlow()

    private val restoreJob: Job = scope.launch { restore() }

    /** Starts a walk. [targetMin] null means a free walk. Does nothing if a walk is already running. */
    suspend fun start(targetMin: Int?) {
        restoreJob.join()
        mutex.withLock {
            if (engine != null) return@withLock
            val now = System.currentTimeMillis()
            val walk = WalkEngine(
                startTimeMs = now,
                targetMin = targetMin?.takeIf { it > 0 },
                nowMs = now
            )
            engine = walk
            publish(now)
            persist(now)
            startTicker()
        }
        // Step counting must run for steps to arrive; this also starts the foreground service.
        stepCounterManager.startStepCounting()
    }

    suspend fun pause() {
        restoreJob.join()
        mutex.withLock {
            val walk = engine ?: return@withLock
            if (walk.paused) return@withLock
            val now = System.currentTimeMillis()
            walk.pause(now)
            stopTicker()
            publish(now)
            persist(now)
        }
    }

    suspend fun resume() {
        restoreJob.join()
        mutex.withLock {
            val walk = engine ?: return@withLock
            if (!walk.paused) return@withLock
            val now = System.currentTimeMillis()
            walk.resume(now)
            publish(now)
            persist(now)
            startTicker()
        }
    }

    /**
     * Ends the walk, saves it and credits its coins and tokens. Returns null when no walk is running.
     * The walk is closed before any money moves, so a crash cannot pay the same walk twice.
     */
    suspend fun finish(): WalkSummary? {
        restoreJob.join()
        val ended: Triple<WalkEngine, WalkSummary, Long> = mutex.withLock {
            val walk = engine ?: return@withLock null
            val now = System.currentTimeMillis()
            val summary = walk.summary(now)
            closeSession()
            Triple(walk, summary, now)
        } ?: return null

        val (walk, summary, endMs) = ended
        if (summary.coinsEarned > 0) {
            catRepository.addCoins(summary.coinsEarned, EconomySource.WALK_SESSION)
        }
        if (summary.tokensEarned > 0) {
            catRepository.addPlayTokens(summary.tokensEarned)
        }
        if (summary.steps >= 50) {
            userPreferencesRepository.markWelcomeWalked()
        }
        // Only record meaningful walks so accidental 0-step taps don't pollute History
        if (summary.steps > 0 || summary.durationSec >= MIN_RECORD_SEC) {
            try {
                walkSessionRepository.insert(walk.toRecord(summary, endMs))
            } catch (e: Exception) {
                Log.e(TAG, "Could not save walk session", e)
            }
        }
        return summary
    }

    /** Abandons the walk without saving a row. Coins already earned from its steps are still credited. */
    suspend fun cancel() {
        restoreJob.join()
        val coins = mutex.withLock {
            val walk = engine ?: return@withLock 0
            walk.tick(System.currentTimeMillis())
            val earned = walk.counters.coins
            closeSession()
            earned
        }
        if (coins > 0) {
            catRepository.addCoins(coins, EconomySource.WALK_SESSION)
        }
    }

    /** Immediately clears any active walk without paying coins (used during full data reset). */
    suspend fun forceReset() {
        restoreJob.join()
        mutex.withLock {
            closeSession()
        }
    }

    /**
     * Ledger hook. Called with the passive cursor [from] and the day's counted total [to], both in
     * steps. Returns true when a running walk took these steps, meaning the caller must not pay
     * them passively. Returns false when no walk is running or it is paused.
     */
    suspend fun consumeSteps(from: Long, to: Long): Boolean = mutex.withLock {
        val walk = engine ?: return@withLock false
        if (walk.paused) return@withLock false
        val now = System.currentTimeMillis()
        val delta = (to - from).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        walk.addSteps(delta, now)
        publish(now)
        if (now - lastPersistMs >= PERSIST_INTERVAL_MS) persist(now)
        true
    }

    /** Re-opens a walk left running when the process died. It starts paused so the user decides. */
    private suspend fun restore() {
        mutex.withLock {
            if (engine != null) return@withLock
            val encoded = userPreferencesRepository.walkSessionSnapshot.first() ?: return@withLock
            val now = System.currentTimeMillis()
            val restored = WalkEngine.decode(encoded, now)
            if (restored == null) {
                userPreferencesRepository.setWalkSessionSnapshot(null)
                return@withLock
            }
            engine = restored
            publish(now)
            persist(now)
        }
    }

    /** Ends the in-memory session and clears its snapshot. Caller holds [mutex]. */
    private suspend fun closeSession() {
        stopTicker()
        engine = null
        publish(System.currentTimeMillis())
        userPreferencesRepository.setWalkSessionSnapshot(null)
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(TICK_MS)
                mutex.withLock {
                    val walk = engine ?: return@withLock
                    val now = System.currentTimeMillis()
                    walk.tick(now)
                    publish(now)
                    if (now - lastPersistMs >= PERSIST_INTERVAL_MS) persist(now)
                }
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    /** Pushes the current engine to observers. Caller holds [mutex]. */
    private fun publish(now: Long) {
        _state.value = engine?.toState(now) ?: WalkSessionState()
    }

    /** Writes the snapshot so a killed process can resume the walk. Caller holds [mutex]. */
    private suspend fun persist(now: Long) {
        val walk = engine ?: return
        lastPersistMs = now
        try {
            userPreferencesRepository.setWalkSessionSnapshot(walk.encode())
        } catch (e: Exception) {
            Log.w(TAG, "Could not persist walk snapshot", e)
        }
    }

    private companion object {
        const val TAG = "WalkSessionManager"
        const val TICK_MS = 1_000L
        const val PERSIST_INTERVAL_MS = 10_000L
        const val MIN_RECORD_SEC = 30
    }
}
