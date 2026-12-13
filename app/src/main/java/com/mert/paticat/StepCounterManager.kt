package com.mert.paticat

import android.Manifest
import android.content.Context
import android.os.Build
import android.util.Log
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.worker.StepWatchdogWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Live step total tagged with the local date (yyyy-MM-dd) it belongs to. */
data class LiveStepReading(val date: String, val steps: Int)

/**
 * Control plane for step counting: the persisted on/off switch, starting and stopping
 * [StepCounterService], the watchdog schedule, permissions, and the live counter for the UI.
 */
@Singleton
class StepCounterManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userPreferencesRepository: UserPreferencesRepository
) {
    companion object {
        private const val TAG = "StepCounterManager"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val controlMutex = Mutex()

    /** Whether the user has step counting switched on. */
    val enabled: Flow<Boolean> = userPreferencesRepository.stepCountingEnabled

    private val _liveStepReading = MutableStateFlow<LiveStepReading?>(null)
    /** Live steps with the date they belong to, so screens ignore yesterday's value after midnight. */
    val liveStepReading: StateFlow<LiveStepReading?> = _liveStepReading.asStateFlow()

    private val _liveSteps = MutableStateFlow(0)
    val liveSteps: StateFlow<Int> = _liveSteps.asStateFlow()

    private val _appVisible = MutableStateFlow(false)
    /** True while the app is on screen; the service then reports steps live instead of in batches. */
    val appVisible: StateFlow<Boolean> = _appVisible.asStateFlow()

    fun setAppVisible(visible: Boolean) {
        _appVisible.value = visible
    }

    suspend fun isEnabled(): Boolean = enabled.first()

    fun updateLiveSteps(steps: Int) {
        updateLiveSteps(LocalDate.now().toString(), steps)
    }

    fun updateLiveSteps(date: String, steps: Int) {
        val clamped = steps.coerceAtLeast(0)
        _liveStepReading.value = LiveStepReading(date, clamped)
        _liveSteps.value = clamped
    }

    /** Clears the live reading if it belongs to an earlier day (e.g. midnight rollover before first step). */
    fun clearLiveStepsIfStale(today: String) {
        val current = _liveStepReading.value
        if (current != null && current.date != today) {
            _liveStepReading.value = LiveStepReading(today, 0)
            _liveSteps.value = 0
        }
    }

    fun hasStepSensor(): Boolean = StepCounterService.hasStepSensor(context)

    fun hasPermission(): Boolean = StepCounterService.hasActivityRecognition(context)

    /** Flips the switch. Returns the new enabled state. Must be called from a coroutine. */
    suspend fun toggleStepCounting(): Boolean = controlMutex.withLock {
        if (isEnabled()) {
            stopStepCountingLocked()
            false
        } else {
            startStepCountingLocked()
            true
        }
    }

    /** Persists "on", then starts the service when the sensor and permission allow it. */
    fun startStepCounting() {
        scope.launch {
            controlMutex.withLock { startStepCountingLocked() }
        }
    }

    /** Persists "off", then stops the service and the watchdog. */
    fun stopStepCounting() {
        scope.launch {
            controlMutex.withLock { stopStepCountingLocked() }
        }
    }

    private suspend fun startStepCountingLocked() {
        userPreferencesRepository.updateStepCountingEnabled(true)
        startTracking()
    }

    private suspend fun stopStepCountingLocked() {
        userPreferencesRepository.updateStepCountingEnabled(false)
        StepCounterService.stopService(context)
        StepWatchdogWorker.cancel(context)
        _liveStepReading.value = null
        _liveSteps.value = 0
    }

    /** Stops the service and zeroes live steps without touching persisted defaults (used on full reset). */
    fun resetForDataWipe() {
        StepCounterService.stopService(context)
        StepWatchdogWorker.cancel(context)
        _liveStepReading.value = null
        _liveSteps.value = 0
    }

    /** Re-arms tracking on app start or when permission is newly granted, if the user left it enabled. */
    fun startServiceIfEnabled() {
        scope.launch {
            controlMutex.withLock {
                try {
                    if (isEnabled()) startTracking()
                } catch (e: Exception) {
                    Log.e(TAG, "Error checking/starting step counter", e)
                }
            }
        }
    }

    private fun startTracking() {
        if (hasStepSensor() && hasPermission()) {
            StepCounterService.startService(context)
        }
        StepWatchdogWorker.schedule(context)
    }

    /** Permissions the app asks for at launch. Per SDK: ACTIVITY_RECOGNITION from API 29, notifications from API 33. */
    fun getRequiredPermissions(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(Manifest.permission.ACTIVITY_RECOGNITION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** Called from MainActivity once permissions are confirmed. */
    fun initStepCounting() {
        startServiceIfEnabled()
    }
}
