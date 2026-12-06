package com.mert.paticat

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.mert.paticat.worker.StepWatchdogWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Resumes step counting after a reboot or an app update, when the user left it enabled and the
 * permission and sensor are still available.
 *
 * LOCKED_BOOT_COMPLETED is intentionally not handled: the preference file lives in
 * credential-encrypted storage, which cannot be read until the user unlocks the device.
 */
class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootReceiver"
        private const val QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"

        /** Shared with UserPreferencesRepository, which mirrors the DataStore flag here. */
        private const val PREFS_NAME = "walkkittie_step_prefs"
        private const val KEY_STEP_COUNTING_ENABLED = "step_counting_enabled_sp_backup"

        private val RESUME_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            QUICKBOOT_POWERON,
            Intent.ACTION_MY_PACKAGE_REPLACED
        )
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in RESUME_ACTIONS) return

        // goAsync() keeps the receiver alive while the preference is read off the main thread
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (shouldResume(context)) {
                    Log.d(TAG, "Resuming step counting after $action")
                    StepCounterService.startService(context)
                    StepWatchdogWorker.schedule(context)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to resume step counting", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun shouldResume(context: Context): Boolean {
        // Default true matches the DataStore default, so a user who never toggled the setting still resumes
        val enabled = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_STEP_COUNTING_ENABLED, true)
        return enabled &&
            StepCounterService.hasActivityRecognition(context) &&
            StepCounterService.hasStepSensor(context)
    }
}
