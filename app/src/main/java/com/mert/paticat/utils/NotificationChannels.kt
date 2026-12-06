package com.mert.paticat.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.mert.paticat.R

/**
 * Creates every notification channel the app uses. Called once from [com.mert.paticat.PatiCatApp]
 * so channels exist before any service or worker posts a notification.
 */
object NotificationChannels {

    const val STEP_COUNTER_CHANNEL_ID = "step_counter_channel"
    const val CAT_STATUS_CHANNEL_ID = "cat_status_channel"
    const val GOALS_CHANNEL_ID = "goals_channel"

    fun createAll(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val stepChannel = NotificationChannel(
            STEP_COUNTER_CHANNEL_ID,
            context.getString(R.string.notif_channel_steps_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }

        val catChannel = NotificationChannel(
            CAT_STATUS_CHANNEL_ID,
            context.getString(R.string.notif_channel_cat_status_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_cat_status_desc)
        }

        val goalsChannel = NotificationChannel(
            GOALS_CHANNEL_ID,
            context.getString(R.string.notif_channel_goals_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_goals_desc)
        }

        context.getSystemService(NotificationManager::class.java)
            .createNotificationChannels(listOf(stepChannel, catChannel, goalsChannel))
    }
}
