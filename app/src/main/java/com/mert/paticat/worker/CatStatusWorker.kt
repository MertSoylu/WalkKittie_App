package com.mert.paticat.worker

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mert.paticat.MainActivity
import com.mert.paticat.R
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.Cat
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.utils.NotificationChannels
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

/**
 * Periodic cat maintenance: persists hunger and mood decay, then sends at most one
 * gentle hunger reminder every [NOTIFICATION_COOLDOWN_MS].
 */
@HiltWorker
class CatStatusWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val catRepository: CatRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        // Persist the decay accumulated since the last run, even when notifications are off
        catRepository.decreaseHungerOverTime()

        if (!userPreferencesRepository.notificationsEnabled.first()) {
            return Result.success()
        }
        if (!NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) {
            return Result.success()
        }

        val cat = catRepository.getCatOnce()
        if (cat.hunger < Cat.HUNGRY_THRESHOLD) {
            notifyHungerIfDue()
        }

        return Result.success()
    }

    private fun notifyHungerIfDue() {
        val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastNotified = prefs.getLong(KEY_LAST_HUNGER_NOTIF, 0L)
        if (now - lastNotified < NOTIFICATION_COOLDOWN_MS) return

        sendHungerNotification()
        prefs.edit().putLong(KEY_LAST_HUNGER_NOTIF, now).apply()
    }

    private fun sendHungerNotification() {
        val intent = Intent(applicationContext, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, NotificationChannels.CAT_STATUS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_paw_small)
            .setContentTitle(applicationContext.getString(R.string.notif_cat_hungry_title))
            .setContentText(applicationContext.getString(R.string.notif_cat_hungry_text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val PREFS_NAME = "cat_status_prefs"
        private const val KEY_LAST_HUNGER_NOTIF = "last_hunger_notif_time"
        private const val NOTIFICATION_ID = 1001
        private const val NOTIFICATION_COOLDOWN_MS = 6L * 60 * 60 * 1000
    }
}
