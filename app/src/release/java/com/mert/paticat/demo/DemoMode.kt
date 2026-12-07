package com.mert.paticat.demo

import android.content.Context

/** Release builds never run in demo mode; the debug source set has the real switch. */
object DemoMode {
    @Suppress("UNUSED_PARAMETER")
    fun forcesStepSensor(context: Context): Boolean = false
}
