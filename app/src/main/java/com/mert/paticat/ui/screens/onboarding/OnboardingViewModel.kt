package com.mert.paticat.ui.screens.onboarding

import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.Cat
import com.mert.paticat.domain.model.UserProfile
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val userProfileRepository: UserProfileRepository,
    private val catRepository: CatRepository
) : ViewModel() {

    private val progress = MutableStateFlow(OnboardingUiState())

    val uiState: StateFlow<OnboardingUiState> = combine(
        progress,
        userPreferencesRepository.localeLanguage
    ) { state, language ->
        state.copy(language = language)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OnboardingUiState())

    /** Persists the language, applies it to the app and marks the language as selected. */
    fun setLanguage(code: String) {
        viewModelScope.launch {
            userPreferencesRepository.updateLocale(code)
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
        }
    }

    /** Creates the cat and profile, then marks onboarding as completed. Ignored while saving or after success. */
    fun complete(userName: String, catName: String, stepGoal: Int) {
        val current = progress.value
        if (current.isSaving || current.completed) return
        progress.update { it.copy(isSaving = true, saveFailed = false) }

        viewModelScope.launch {
            try {
                val name = userName.trim()
                val cat = catName.trim().ifEmpty { Cat().name }

                catRepository.initializeCat()
                catRepository.updateCat(catRepository.getCatOnce().copy(name = cat))

                userProfileRepository.initializeProfileIfNeeded()
                val profile = userProfileRepository.getUserProfileOnce() ?: UserProfile()
                userProfileRepository.upsertProfile(profile.copy(name = name, dailyStepGoal = stepGoal))

                userPreferencesRepository.setUserName(name)
                userPreferencesRepository.setOnboardingCompleted(true)

                progress.update { it.copy(isSaving = false, completed = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Onboarding save failed", e)
                progress.update { it.copy(isSaving = false, saveFailed = true) }
            }
        }
    }

    private companion object {
        const val TAG = "OnboardingViewModel"
    }
}
