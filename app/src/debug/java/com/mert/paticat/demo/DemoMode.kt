package com.mert.paticat.demo

import android.content.Context

/**
 * Debug-only switch for store screenshots on the emulator, which has no step sensor.
 * Turned on by [DemoDataReceiver]; while on, the app behaves as if a step sensor exists.
 */
object DemoMode {
    private const val PREFS = "demo_mode"
    private const val KEY_ON = "on"

    fun forcesStepSensor(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ON, false)

    fun set(context: Context, on: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ON, on).commit()
    }
}
