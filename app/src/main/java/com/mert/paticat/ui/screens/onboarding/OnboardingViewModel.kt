package com.mert.paticat.ui.screens.onboarding

import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mert.paticat.StepCounterManager
import com.mert.paticat.data.local.dao.InventoryDao
import com.mert.paticat.data.local.entity.InventoryEntity
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.Cat
import com.mert.paticat.domain.model.CatCoat
import com.mert.paticat.domain.model.ShopItem
import com.mert.paticat.domain.model.UserProfile
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import com.mert.paticat.utils.SoundEffect
import com.mert.paticat.utils.SoundManager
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
    private val catRepository: CatRepository,
    private val inventoryDao: InventoryDao,
    private val stepCounterManager: StepCounterManager,
    private val soundManager: SoundManager
) : ViewModel() {

    private val initialLanguage = userPreferencesRepository.resolveDefaultLanguage()
    private val progress = MutableStateFlow(OnboardingUiState(language = initialLanguage))

    val uiState: StateFlow<OnboardingUiState> = combine(
        progress,
        userPreferencesRepository.localeLanguage,
        userPreferencesRepository.catCoat
    ) { state, language, coatId ->
        state.copy(language = language, coat = CatCoat.fromId(coatId))
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        OnboardingUiState(language = initialLanguage)
    )

    fun setLanguage(code: String) {
        viewModelScope.launch {
            userPreferencesRepository.updateLocale(code)
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
        }
    }

    fun setCoat(coat: CatCoat) {
        soundManager.play(SoundEffect.POP)
        viewModelScope.launch {
            userPreferencesRepository.setCatCoat(coat.id)
        }
    }

    fun playWelcomePurr() {
        soundManager.playPurr()
    }

    /**
     * Creates the cat, profile, and welcome starter pantry (2 Dry Food + 1 Canned Food),
     * starts step tracking if permission was granted, and marks onboarding completed.
     */
    fun complete(userName: String, catName: String, stepGoal: Int) {
        val current = progress.value
        if (current.isSaving || current.completed) return
        progress.update { it.copy(isSaving = true, saveFailed = false) }

        viewModelScope.launch {
            try {
                val name = userName.trim()
                val cat = catName.trim().ifEmpty { Cat().name }
                val safeGoal = stepGoal.coerceIn(MIN_STEP_GOAL, MAX_STEP_GOAL)

                userProfileRepository.initializeProfileIfNeeded()
                val profile = userProfileRepository.getUserProfileOnce() ?: UserProfile()
                userProfileRepository.upsertProfile(profile.copy(name = name, dailyStepGoal = safeGoal))

                catRepository.initializeCat()
                catRepository.updateCatName(cat)

                // Welcome Starter Pack: seed pantry so brand-new users can feed their cat immediately!
                if (inventoryDao.getItem(ShopItem.DRY_FOOD.id) == null) {
                    inventoryDao.upsert(InventoryEntity(ShopItem.DRY_FOOD.id, STARTER_DRY_FOOD))
                }
                if (inventoryDao.getItem(ShopItem.CANNED_FOOD.id) == null) {
                    inventoryDao.upsert(InventoryEntity(ShopItem.CANNED_FOOD.id, STARTER_CANNED_FOOD))
                }

                userPreferencesRepository.setUserName(name)
                userPreferencesRepository.setOnboardingCompleted(true)

                if (stepCounterManager.hasPermission()) {
                    stepCounterManager.startStepCounting()
                }
                soundManager.play(SoundEffect.CELEBRATE)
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
        const val STARTER_DRY_FOOD = 2
        const val STARTER_CANNED_FOOD = 1
        const val MIN_STEP_GOAL = 2_000
        const val MAX_STEP_GOAL = 30_000
    }
}
