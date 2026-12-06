package com.mert.paticat.ui.screens.settings

data class SettingsUiState(
    val userName: String = "",
    val catName: String = "Mochi",
    val stepGoal: Int = 8000,
    val weightKg: Float = 70f,
    val isDarkMode: Boolean = false,
    val language: String = "tr",          // "tr" | "en"
    val stepTrackingEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val appVersion: String = ""
)
