package com.mert.paticat.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DataStore repository for simple user preferences.
 */
val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed_v2")
    private val USER_NAME = stringPreferencesKey("user_name")
    private val LOCALE_LANGUAGE = stringPreferencesKey("locale_language")
    private val IS_LANGUAGE_SELECTED = booleanPreferencesKey("is_language_selected_v2")
    private val IS_DARK_MODE = booleanPreferencesKey("is_dark_mode")
    private val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
    private val STEP_COUNTING_ENABLED = booleanPreferencesKey("step_counting_enabled_v2")
    private val WALK_SESSION_SNAPSHOT = stringPreferencesKey("walk_session_snapshot")
    private val GOLD_ADS_DATE = stringPreferencesKey("gold_ads_date")
    private val GOLD_ADS_COUNT = intPreferencesKey("gold_ads_count")
    private val TRAIL_SOLVED_DATE = stringPreferencesKey("trail_solved_date")
    private val FIREFLY_BEST = intPreferencesKey("firefly_best")
    private val CAT_COAT = stringPreferencesKey("cat_coat")

    val isOnboardingCompleted: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[ONBOARDING_COMPLETED] ?: false }

    val userName: Flow<String> = context.dataStore.data
        .map { preferences -> preferences[USER_NAME] ?: "" }

    val localeLanguage: Flow<String> = context.dataStore.data
        .map { preferences -> preferences[LOCALE_LANGUAGE] ?: "tr" }

    val isLanguageSelected: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[IS_LANGUAGE_SELECTED] ?: false }

    val isDarkMode: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[IS_DARK_MODE] ?: false }

    val notificationsEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[NOTIFICATIONS_ENABLED] ?: true }

    val stepCountingEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[STEP_COUNTING_ENABLED] ?: true }

    /** Encoded active walk (see WalkEngine.encode), or null when no walk is running. */
    val walkSessionSnapshot: Flow<String?> = context.dataStore.data
        .map { preferences -> preferences[WALK_SESSION_SNAPSHOT] }

    suspend fun setWalkSessionSnapshot(value: String?) {
        context.dataStore.edit { preferences ->
            if (value == null) {
                preferences.remove(WALK_SESSION_SNAPSHOT)
            } else {
                preferences[WALK_SESSION_SNAPSHOT] = value
            }
        }
    }

    /** Gold ads watched today. Resets automatically when the date changes. */
    val goldAdsWatchedToday: Flow<Int> = context.dataStore.data
        .map { preferences ->
            if (preferences[GOLD_ADS_DATE] == LocalDate.now().toString()) preferences[GOLD_ADS_COUNT] ?: 0 else 0
        }

    /** ISO date (yyyy-MM-dd) of the last solved daily trail puzzle, empty if never solved. */
    val trailSolvedDate: Flow<String> = context.dataStore.data
        .map { preferences -> preferences[TRAIL_SOLVED_DATE].orEmpty() }

    /** Selected fur colour id (see CatCoat), "orange" by default. */
    val catCoat: Flow<String> = context.dataStore.data
        .map { preferences -> preferences[CAT_COAT] ?: "orange" }

    suspend fun setCatCoat(id: String) {
        context.dataStore.edit { preferences -> preferences[CAT_COAT] = id }
    }

    /** Best firefly score ever recorded. */
    val fireflyBest: Flow<Int> = context.dataStore.data
        .map { preferences -> preferences[FIREFLY_BEST] ?: 0 }

    /**
     * Marks the daily trail puzzle as solved for [today]. Returns true only for the first claim of the day,
     * so the reward is paid once.
     */
    suspend fun claimTrailReward(today: LocalDate): Boolean {
        var claimed = false
        context.dataStore.edit { preferences ->
            if (preferences[TRAIL_SOLVED_DATE] != today.toString()) {
                preferences[TRAIL_SOLVED_DATE] = today.toString()
                claimed = true
            }
        }
        return claimed
    }

    /** Stores [score] if it beats the recorded firefly best. */
    suspend fun updateFireflyBest(score: Int) {
        context.dataStore.edit { preferences ->
            if (score > (preferences[FIREFLY_BEST] ?: 0)) preferences[FIREFLY_BEST] = score
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setUserName(name: String) {
        context.dataStore.edit { preferences ->
            preferences[USER_NAME] = name
        }
    }

    /** Persists the language and marks it as selected. */
    suspend fun updateLocale(languageCode: String) {
        context.dataStore.edit { preferences ->
            preferences[LOCALE_LANGUAGE] = languageCode
            preferences[IS_LANGUAGE_SELECTED] = true
        }
    }

    suspend fun updateDarkMode(isDark: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[IS_DARK_MODE] = isDark
        }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun updateStepCountingEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[STEP_COUNTING_ENABLED] = enabled
        }
        context.getSharedPreferences("walkkittie_step_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("step_counting_enabled_sp_backup", enabled)
            .apply()
    }

    /** Counts one more rewarded gold ad for today. */
    suspend fun incrementGoldAdsWatched() {
        val today = LocalDate.now().toString()
        context.dataStore.edit { preferences ->
            val currentCount = if (preferences[GOLD_ADS_DATE] == today) preferences[GOLD_ADS_COUNT] ?: 0 else 0
            preferences[GOLD_ADS_DATE] = today
            preferences[GOLD_ADS_COUNT] = currentCount + 1
        }
    }

    /**
     * Clears every preference except the chosen language.
     * Single edit transaction: if it fails, DataStore rolls back so the locale is never lost.
     */
    suspend fun resetExceptLanguage() {
        context.dataStore.edit { prefs ->
            val savedLocale = prefs[LOCALE_LANGUAGE]
            prefs.clear()
            if (savedLocale != null) {
                prefs[LOCALE_LANGUAGE] = savedLocale
                prefs[IS_LANGUAGE_SELECTED] = true
            }
        }
        context.getSharedPreferences("paticat_prefs", Context.MODE_PRIVATE).edit().clear().apply()
    }
}
