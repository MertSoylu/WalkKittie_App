package com.mert.paticat.ui.screens.settings

import com.mert.paticat.data.local.preferences.DistanceUnit
import com.mert.paticat.data.local.preferences.ThemeMode

data class SettingsUiState(
    val userName: String = "",
    val catName: String = "Mochi",
    val stepGoal: Int = 8000,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: String = "tr",
    val distanceUnit: DistanceUnit = DistanceUnit.KM,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val stepTrackingEnabled: Boolean = true,
    val hasStepSensor: Boolean = true,
    val hasStepPermission: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val hasNotificationPermission: Boolean = true,
    val quietHoursEnabled: Boolean = true,
    val batteryUnrestricted: Boolean = true,
    val appVersion: String = ""
) {
    /** Reflects true effective tracking status (pref ON + sensor + OS permission). */
    val effectiveStepTracking: Boolean get() = stepTrackingEnabled && hasStepSensor && hasStepPermission

    /** Reflects true effective notification status (pref ON + OS permission). */
    val effectiveNotifications: Boolean get() = notificationsEnabled && hasNotificationPermission
}
