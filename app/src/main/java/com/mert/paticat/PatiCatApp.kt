package com.mert.paticat

import android.app.Application
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Constraints
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.mert.paticat.utils.NotificationChannels
import com.mert.paticat.worker.CatStatusWorker
import com.mert.paticat.worker.StepWatchdogWorker
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class PatiCatApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()

        try {
            NotificationChannels.createAll(this)
        } catch (e: Exception) {
            Log.e(TAG, "Notification channel setup failed", e)
        }

        try {
            scheduleCatStatusWorker()
        } catch (e: Exception) {
            Log.e(TAG, "Worker setup failed", e)
        }

        try {
            // KEEP: re-enqueueing on every launch never resets the 15 minute cycle
            StepWatchdogWorker.schedule(this)
        } catch (e: Exception) {
            Log.e(TAG, "Step watchdog setup failed", e)
        }
    }

    /** Hunger and mood decay plus the gentle hunger reminder, every 30 minutes. */
    private fun scheduleCatStatusWorker() {
        val request = PeriodicWorkRequestBuilder<CatStatusWorker>(30, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            CAT_STATUS_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    companion object {
        private const val TAG = "PatiCatApp"
        private const val CAT_STATUS_WORK_NAME = "cat_status_check"
    }
}
