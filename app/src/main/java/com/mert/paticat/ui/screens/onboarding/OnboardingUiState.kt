package com.mert.paticat.ui.screens.onboarding

data class OnboardingUiState(
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    val completed: Boolean = false,
    val language: String = "tr"
)
