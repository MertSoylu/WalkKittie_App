package com.mert.paticat.ui.screens.settings

import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.NotificationManagerCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mert.paticat.StepCounterManager
import com.mert.paticat.StepCounterService
import com.mert.paticat.data.local.preferences.DistanceUnit
import com.mert.paticat.data.local.preferences.ThemeMode
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.model.UserProfile
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.DataResetRepository
import com.mert.paticat.domain.repository.HealthRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import com.mert.paticat.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val userProfileRepository: UserProfileRepository,
    private val catRepository: CatRepository,
    private val healthRepository: HealthRepository,
    private val stepCounterManager: StepCounterManager,
    private val dataResetRepository: DataResetRepository
) : ViewModel() {

    private val appVersion: String = readAppVersion()
    private val hasStepSensor: Boolean = stepCounterManager.hasStepSensor()
    private val systemStatus = MutableStateFlow(readSystemStatus())

    private val appearanceFlow = combine(
        userPreferencesRepository.userName,
        userPreferencesRepository.themeMode,
        userPreferencesRepository.localeLanguage,
        userPreferencesRepository.distanceUnit,
        combine(userPreferencesRepository.soundEnabled, userPreferencesRepository.hapticsEnabled) { s, h -> s to h }
    ) { name, theme, lang, unit, (sound, haptics) ->
        AppearancePrefs(name, theme, lang, unit, sound, haptics)
    }

    private val trackingFlow = combine(
        userPreferencesRepository.stepCountingEnabled,
        userPreferencesRepository.notificationsEnabled,
        userPreferencesRepository.quietHoursEnabled,
        systemStatus
    ) { steps, notif, quiet, sys ->
        TrackingPrefs(steps, notif, quiet, sys)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        appearanceFlow,
        trackingFlow,
        catRepository.getCat(),
        userProfileRepository.getUserProfile()
    ) { app, track, cat, profile ->
        SettingsUiState(
            userName = app.userName,
            catName = cat.name,
            stepGoal = profile?.dailyStepGoal ?: UserProfile().dailyStepGoal,
            themeMode = app.themeMode,
            language = app.language,
            distanceUnit = app.distanceUnit,
            soundEnabled = app.soundEnabled,
            hapticsEnabled = app.hapticsEnabled,
            stepTrackingEnabled = track.stepTracking,
            hasStepSensor = hasStepSensor,
            hasStepPermission = track.system.hasStepPermission,
            notificationsEnabled = track.notifications,
            hasNotificationPermission = track.system.hasNotifPermission,
            quietHoursEnabled = track.quietHours,
            batteryUnrestricted = track.system.batteryUnrestricted,
            appVersion = appVersion
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SettingsUiState(language = userPreferencesRepository.resolveDefaultLanguage())
    )

    fun refreshSystemStatus() {
        val status = readSystemStatus()
        systemStatus.value = status
        if (status.hasStepPermission && !StepCounterService.isRunning) {
            stepCounterManager.startServiceIfEnabled()
        }
    }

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
            catRepository.updateCatName(name)
        }
    }

    fun setStepGoal(v: Int) {
        val clamped = v.coerceIn(MIN_STEP_GOAL, MAX_STEP_GOAL)
        viewModelScope.launch {
            userProfileRepository.initializeProfileIfNeeded()
            userProfileRepository.updateStepGoal(clamped)
            // Keep today's daily_stats goal in sync so StreakCalculator matches the updated goal
            // while leaving past days' historical snapshots untouched.
            healthRepository.updateTodayStepGoal(clamped)
            val today = LocalDate.now()
            val todaySteps = healthRepository.getTodayStats().first().steps
            if (todaySteps >= clamped && userPreferencesRepository.claimDailyGoalReward(today)) {
                catRepository.addCoins(
                    amount = EconomyConfig.DAILY_GOAL_GOLD_REWARD,
                    source = EconomySource.DAILY_GOAL_REWARD,
                    note = today.toString()
                )
                catRepository.addPlayTokens(EconomyConfig.DAILY_GOAL_TOKEN_REWARD)
            }
            WidgetUpdater.refreshFromStorage(context)
        }
    }

    fun markWidgetAdded() {
        viewModelScope.launch {
            userPreferencesRepository.markWelcomeWidget()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            userPreferencesRepository.updateThemeMode(mode)
        }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch {
            userPreferencesRepository.updateLocale(code)
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
        }
    }

    fun setDistanceUnit(unit: DistanceUnit) {
        viewModelScope.launch {
            userPreferencesRepository.updateDistanceUnit(unit)
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.updateSoundEnabled(enabled)
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.updateHapticsEnabled(enabled)
        }
    }

    fun setStepTracking(v: Boolean) {
        refreshSystemStatus()
        if (v) {
            if (stepCounterManager.hasStepSensor() && stepCounterManager.hasPermission()) {
                stepCounterManager.startStepCounting()
            }
        } else {
            stepCounterManager.stopStepCounting()
        }
    }

    fun setNotifications(v: Boolean) {
        refreshSystemStatus()
        viewModelScope.launch {
            userPreferencesRepository.updateNotificationsEnabled(v)
        }
    }

    fun setQuietHours(v: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.updateQuietHoursEnabled(v)
        }
    }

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

    private fun readSystemStatus(): SystemStatus {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoring = try {
            pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
        } catch (_: Exception) {
            true
        }
        return SystemStatus(
            hasStepPermission = stepCounterManager.hasPermission(),
            hasNotifPermission = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            batteryUnrestricted = ignoring
        )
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

    private data class SystemStatus(
        val hasStepPermission: Boolean,
        val hasNotifPermission: Boolean,
        val batteryUnrestricted: Boolean
    )

    private data class AppearancePrefs(
        val userName: String,
        val themeMode: ThemeMode,
        val language: String,
        val distanceUnit: DistanceUnit,
        val soundEnabled: Boolean,
        val hapticsEnabled: Boolean
    )

    private data class TrackingPrefs(
        val stepTracking: Boolean,
        val notifications: Boolean,
        val quietHours: Boolean,
        val system: SystemStatus
    )

    private companion object {
        const val TAG = "SettingsViewModel"
        const val MIN_STEP_GOAL = 2_000
        const val MAX_STEP_GOAL = 30_000
    }
}
