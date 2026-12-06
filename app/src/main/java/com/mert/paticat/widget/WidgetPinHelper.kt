package com.mert.paticat.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build

/**
 * Triggers the system home-screen widget pin prompt when supported by the user's launcher.
 * Returns true if the pin request was dispatched, false if the launcher doesn't support pinning.
 */
object WidgetPinHelper {
    fun requestPin(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = AppWidgetManager.getInstance(context) ?: return false
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, CatWidgetReceiver::class.java)
        return try {
            manager.requestPinAppWidget(provider, null, null)
        } catch (_: Exception) {
            false
        }
    }
}
