package com.mert.paticat.update

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Wraps Play Flexible In-App Updates and exposes [updateDownloaded] so Compose can render a
 * themed sticker banner instead of a raw Material Snackbar over the floating tab bar.
 */
class InAppUpdateManager(
    activity: Activity,
    private val updateResultLauncher: ActivityResultLauncher<IntentSenderRequest>
) {

    companion object {
        private const val TAG = "InAppUpdate"
        private const val PREFS = "in_app_update"
        private const val KEY_DECLINED_AT = "declined_at_ms"
        private const val SNOOZE_MS = 3L * 24 * 60 * 60 * 1000
    }

    private val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The user closed the update prompt: don't ask again for a few days. */
    fun onDeclined() {
        prefs.edit().putLong(KEY_DECLINED_AT, System.currentTimeMillis()).apply()
    }

    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(activity)

    private val _updateDownloaded = MutableStateFlow(false)
    val updateDownloaded: StateFlow<Boolean> = _updateDownloaded.asStateFlow()

    private val installStateUpdatedListener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED) {
            _updateDownloaded.value = true
        }
    }

    init {
        appUpdateManager.registerListener(installStateUpdatedListener)
    }

    fun checkForUpdate() {
        val declinedAt = prefs.getLong(KEY_DECLINED_AT, 0L)
        if (System.currentTimeMillis() - declinedAt in 0 until SNOOZE_MS) return
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { appUpdateInfo: AppUpdateInfo ->
                if (appUpdateInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                    appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
                ) {
                    Log.i(TAG, "Flexible update available, starting update flow.")
                    appUpdateManager.startUpdateFlowForResult(
                        appUpdateInfo,
                        updateResultLauncher,
                        AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
                    )
                }
            }
            .addOnFailureListener { exception ->
                Log.d(TAG, "Update check skipped: ${exception.message}")
            }
    }

    fun onResume() {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { appUpdateInfo: AppUpdateInfo ->
                if (appUpdateInfo.installStatus() == InstallStatus.DOWNLOADED) {
                    _updateDownloaded.value = true
                }
            }
    }

    fun completeUpdate() {
        _updateDownloaded.value = false
        appUpdateManager.completeUpdate()
    }

    fun dismissBanner() {
        _updateDownloaded.value = false
    }

    fun onDestroy() {
        appUpdateManager.unregisterListener(installStateUpdatedListener)
    }
}
