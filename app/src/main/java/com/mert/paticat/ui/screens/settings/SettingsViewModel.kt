package com.mert.paticat.ui.screens.settings

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mert.paticat.StepCounterManager
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.UserProfile
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.DataResetRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val userProfileRepository: UserProfileRepository,
    private val catRepository: CatRepository,
    private val stepCounterManager: StepCounterManager,
    private val dataResetRepository: DataResetRepository
) : ViewModel() {

    private val appVersion: String = readAppVersion()

    private val prefsFlow = combine(
        userPreferencesRepository.userName,
        userPreferencesRepository.isDarkMode,
        userPreferencesRepository.localeLanguage,
        userPreferencesRepository.stepCountingEnabled,
        userPreferencesRepository.notificationsEnabled
    ) { name, darkMode, language, stepTracking, notifications ->
        SettingsPrefs(name, darkMode, language, stepTracking, notifications)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        prefsFlow,
        catRepository.getCat(),
        userProfileRepository.getUserProfile()
    ) { prefs, cat, profile ->
        SettingsUiState(
            userName = prefs.userName,
            catName = cat.name,
            stepGoal = profile?.dailyStepGoal ?: UserProfile().dailyStepGoal,
            weightKg = profile?.weight ?: UserProfile().weight,
            isDarkMode = prefs.isDarkMode,
            language = prefs.language,
            stepTrackingEnabled = prefs.stepTracking,
            notificationsEnabled = prefs.notifications,
            appVersion = appVersion
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    /** Stored in both DataStore (greeting) and the profile row, so the two stay in sync. */
    fun setUserName(v: String) {
        val name = v.trim()
        viewModelScope.launch {
            userPreferencesRepository.setUserName(name)
            updateProfile { it.copy(name = name) }
        }
    }

    fun setCatName(v: String) {
        val name = v.trim()
        if (name.isEmpty()) return
        viewModelScope.launch {
            catRepository.initializeCat()
            val cat = catRepository.getCatOnce()
            catRepository.updateCat(cat.copy(name = name))
        }
    }

    fun setStepGoal(v: Int) {
        viewModelScope.launch {
            userProfileRepository.initializeProfileIfNeeded()
            userProfileRepository.updateStepGoal(v)
        }
    }

    fun setWeight(v: Float) {
        viewModelScope.launch {
            updateProfile { it.copy(weight = v) }
        }
    }

    fun setDarkMode(v: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.updateDarkMode(v)
        }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch {
            userPreferencesRepository.updateLocale(code)
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
        }
    }

    fun setStepTracking(v: Boolean) {
        if (v) stepCounterManager.startStepCounting() else stepCounterManager.stopStepCounting()
    }

    fun setNotifications(v: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.updateNotificationsEnabled(v)
        }
    }

    /** Clears all data except the language, re-creates the cat and profile, then calls [onDone]. */
    fun resetAllData(onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                dataResetRepository.resetAllData()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Data reset failed", e)
                return@launch
            }
            onDone()
        }
    }

    private suspend fun updateProfile(transform: (UserProfile) -> UserProfile) {
        userProfileRepository.initializeProfileIfNeeded()
        val current = userProfileRepository.getUserProfileOnce() ?: return
        userProfileRepository.updateProfile(transform(current))
    }

    @Suppress("DEPRECATION")
    private fun readAppVersion(): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    } catch (e: PackageManager.NameNotFoundException) {
        ""
    }

    private data class SettingsPrefs(
        val userName: String,
        val isDarkMode: Boolean,
        val language: String,
        val stepTracking: Boolean,
        val notifications: Boolean
    )

    private companion object {
        const val TAG = "SettingsViewModel"
    }
}
