package com.mert.paticat.worker

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mert.paticat.StepCounterService
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Periodic safety net for step counting. Every [INTERVAL_MINUTES] it restarts the service if the
 * user left tracking enabled but the process lost it, and otherwise asks the running service to
 * re-apply its latest reading so the database row stays current.
 *
 * Background start limits (Android 12+) can refuse the restart; the failure is logged and the
 * next run, or the next app launch, tries again.
 */
@HiltWorker
class StepWatchdogWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val userPreferencesRepository: UserPreferencesRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        try {
            if (!userPreferencesRepository.stepCountingEnabled.first()) {
                // Disabled by the user: stop waking up. The next app start re-enqueues it.
                cancel(applicationContext)
                return Result.success()
            }
            if (!StepCounterService.hasActivityRecognition(applicationContext) ||
                !StepCounterService.hasStepSensor(applicationContext)
            ) {
                return Result.success()
            }

            if (StepCounterService.isRunning) {
                StepCounterService.requestSync(applicationContext)
            } else {
                Log.i(TAG, "Step service not running, restarting")
                StepCounterService.startService(applicationContext)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Watchdog run failed", e)
        }
        return Result.success()
    }

    companion object {
        private const val TAG = "StepWatchdogWorker"
        const val WORK_NAME = "step_counter_watchdog"
        private const val INTERVAL_MINUTES = 15L

        /** Idempotent: KEEP leaves an existing schedule untouched. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<StepWatchdogWorker>(INTERVAL_MINUTES, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
