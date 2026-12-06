package com.mert.paticat.ui.screens.onboarding

import com.mert.paticat.domain.model.CatCoat

data class OnboardingUiState(
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    val completed: Boolean = false,
    val language: String = "tr",
    val coat: CatCoat = CatCoat.ORANGE
)
