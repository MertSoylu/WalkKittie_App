package com.mert.paticat.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.temporal.WeekFields
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DataStore repository for user preferences, daily caps, streak freezes, and onboarding state.
 */
val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class DistanceUnit(val key: String) {
    KM("km"),
    MI("mi");

    companion object {
        fun fromKey(key: String?): DistanceUnit = entries.firstOrNull { it.key == key } ?: KM
    }
}

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed_v2")
    private val USER_NAME = stringPreferencesKey("user_name")
    private val LOCALE_LANGUAGE = stringPreferencesKey("locale_language")
    private val IS_LANGUAGE_SELECTED = booleanPreferencesKey("is_language_selected_v2")
    private val IS_DARK_MODE = booleanPreferencesKey("is_dark_mode")
    private val THEME_MODE = stringPreferencesKey("theme_mode")
    private val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
    private val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
    private val STEP_COUNTING_ENABLED = booleanPreferencesKey("step_counting_enabled_v2")
    private val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
    private val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    private val DISTANCE_UNIT = stringPreferencesKey("distance_unit")
    private val WALK_SESSION_SNAPSHOT = stringPreferencesKey("walk_session_snapshot")
    private val TRAIL_SOLVED_DATE = stringPreferencesKey("trail_solved_date")
    private val FIREFLY_BEST = intPreferencesKey("firefly_best")
    private val FIREFLY_GOLD_DATE = stringPreferencesKey("firefly_gold_date")
    private val FIREFLY_GOLD_TODAY = intPreferencesKey("firefly_gold_today")
    private val PURR_GOLD_DATE = stringPreferencesKey("purr_gold_date")
    private val PURR_GOLD_TODAY = intPreferencesKey("purr_gold_today")
    private val TOKENS_BOUGHT_DATE = stringPreferencesKey("tokens_bought_date")
    private val TOKENS_BOUGHT_TODAY = intPreferencesKey("tokens_bought_today")
    private val CAT_COAT = stringPreferencesKey("cat_coat")
    private val FIRST_INSTALL_DATE = stringPreferencesKey("first_install_date")
    private val GOAL_REWARDED_DATE = stringPreferencesKey("goal_rewarded_date")
    private val MINI_GOAL_CLAIMED_DATE = stringPreferencesKey("mini_goal_claimed_date")
    private val WELCOME_FED = booleanPreferencesKey("welcome_fed")
    private val WELCOME_WALKED = booleanPreferencesKey("welcome_walked")
    private val WELCOME_WIDGET = booleanPreferencesKey("welcome_widget")
    private val WELCOME_CLAIMED = booleanPreferencesKey("welcome_claimed")
    private val STREAK_FREEZE_COUNT = intPreferencesKey("streak_freeze_count")
    private val FROZEN_DATES = stringPreferencesKey("frozen_dates")
    private val LAST_WEEKLY_FREEZE_WEEK = stringPreferencesKey("last_weekly_freeze_week")
    private val WIDGET_PROMPT_DISMISSED = booleanPreferencesKey("widget_prompt_dismissed")
    private val REVIEW_PROMPTED = booleanPreferencesKey("review_prompted")
    private val LAST_APP_OPEN_MS = longPreferencesKey("last_app_open_ms")
    private val LAST_STREAK_NUDGE_DATE = stringPreferencesKey("last_streak_nudge_date")
    private val LAST_GOAL_NOTIF_DATE = stringPreferencesKey("last_goal_notif_date")

    val isOnboardingCompleted: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[ONBOARDING_COMPLETED] ?: false }

    val userName: Flow<String> = context.dataStore.data
        .map { preferences -> preferences[USER_NAME] ?: "" }

    val localeLanguage: Flow<String> = context.dataStore.data
        .map { preferences -> preferences[LOCALE_LANGUAGE] ?: resolveDefaultLanguage() }

    /**
     * Resolves the language Android is actively rendering before the user picks one in-app.
     * Checks AppCompat per-app locales first, then walks the system locale list in priority order
     * so the language toggle always matches the active string resources (`res/values` = tr,
     * `res/values-en` = en).
     */
    fun resolveDefaultLanguage(): String {
        val appLocales = runCatching {
            androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()
        }.getOrNull()
        if (appLocales != null && !appLocales.isEmpty) {
            val lang = appLocales.get(0)?.language
            if (lang == "en" || lang == "tr") return lang
        }
        val locales = runCatching { context.resources.configuration.locales }.getOrNull()
        if (locales != null) {
            for (i in 0 until locales.size()) {
                val lang = locales.get(i)?.language
                if (lang == "en" || lang == "tr") return lang
            }
        }
        return "tr"
    }

    val isLanguageSelected: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[IS_LANGUAGE_SELECTED] ?: false }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val explicit = prefs[THEME_MODE]
        when {
            explicit != null -> ThemeMode.fromKey(explicit)
            prefs[IS_DARK_MODE] == true -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }

    val isDarkMode: Flow<Boolean> = themeMode.map { it == ThemeMode.DARK }

    val notificationsEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[NOTIFICATIONS_ENABLED] ?: true }

    val quietHoursEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[QUIET_HOURS_ENABLED] ?: true }

    val stepCountingEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[STEP_COUNTING_ENABLED] ?: true }

    val soundEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[SOUND_ENABLED] ?: true }

    val hapticsEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[HAPTICS_ENABLED] ?: true }

    val distanceUnit: Flow<DistanceUnit> = context.dataStore.data
        .map { preferences -> DistanceUnit.fromKey(preferences[DISTANCE_UNIT]) }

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

    fun fireflyGoldForDate(date: LocalDate): Flow<Int> = context.dataStore.data
        .map { preferences ->
            if (preferences[FIREFLY_GOLD_DATE] == date.toString()) preferences[FIREFLY_GOLD_TODAY] ?: 0 else 0
        }

    val fireflyGoldEarnedToday: Flow<Int> = context.dataStore.data
        .map { preferences ->
            if (preferences[FIREFLY_GOLD_DATE] == LocalDate.now().toString()) preferences[FIREFLY_GOLD_TODAY] ?: 0 else 0
        }

    fun tokensBoughtForDate(date: LocalDate): Flow<Int> = context.dataStore.data
        .map { preferences ->
            if (preferences[TOKENS_BOUGHT_DATE] == date.toString()) preferences[TOKENS_BOUGHT_TODAY] ?: 0 else 0
        }

    /** Play tokens bought with gold today. */
    val tokensBoughtToday: Flow<Int> = context.dataStore.data
        .map { preferences ->
            if (preferences[TOKENS_BOUGHT_DATE] == LocalDate.now().toString()) preferences[TOKENS_BOUGHT_TODAY] ?: 0 else 0
        }

    val firstInstallDate: Flow<String> = context.dataStore.data
        .map { preferences -> preferences[FIRST_INSTALL_DATE].orEmpty() }

    val goalRewardedDate: Flow<String> = context.dataStore.data
        .map { preferences -> preferences[GOAL_REWARDED_DATE].orEmpty() }

    val miniGoalClaimedDate: Flow<String> = context.dataStore.data
        .map { preferences -> preferences[MINI_GOAL_CLAIMED_DATE].orEmpty() }

    val welcomeFed: Flow<Boolean> = context.dataStore.data.map { it[WELCOME_FED] ?: false }
    val welcomeWalked: Flow<Boolean> = context.dataStore.data.map { it[WELCOME_WALKED] ?: false }
    val welcomeWidget: Flow<Boolean> = context.dataStore.data.map { it[WELCOME_WIDGET] ?: false }
    val welcomeClaimed: Flow<Boolean> = context.dataStore.data.map { it[WELCOME_CLAIMED] ?: false }

    val streakFreezeCount: Flow<Int> = context.dataStore.data
        .map { it[STREAK_FREEZE_COUNT] ?: DEFAULT_STREAK_FREEZES }

    val frozenDates: Flow<Set<LocalDate>> = context.dataStore.data.map { prefs ->
        prefs[FROZEN_DATES].orEmpty()
            .split(',')
            .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            .toSet()
    }

    val widgetPromptDismissed: Flow<Boolean> = context.dataStore.data
        .map { it[WIDGET_PROMPT_DISMISSED] ?: false }

    val reviewPrompted: Flow<Boolean> = context.dataStore.data
        .map { it[REVIEW_PROMPTED] ?: false }

    val lastAppOpenMs: Flow<Long> = context.dataStore.data
        .map { it[LAST_APP_OPEN_MS] ?: 0L }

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

    /** Claims the daily step goal reward once per calendar day. */
    suspend fun claimDailyGoalReward(today: LocalDate): Boolean {
        var claimed = false
        context.dataStore.edit { prefs ->
            if (prefs[GOAL_REWARDED_DATE] != today.toString()) {
                prefs[GOAL_REWARDED_DATE] = today.toString()
                claimed = true
            }
        }
        return claimed
    }

    /** Claims the daily mini-goal reward once per calendar day. */
    suspend fun claimMiniGoalReward(today: LocalDate): Boolean {
        var claimed = false
        context.dataStore.edit { prefs ->
            if (prefs[MINI_GOAL_CLAIMED_DATE] != today.toString()) {
                prefs[MINI_GOAL_CLAIMED_DATE] = today.toString()
                claimed = true
            }
        }
        return claimed
    }

    /**
     * Atomically caps Firefly coins for [today] at [dailyCap]. Returns the actual coins allowed to be paid.
     */
    suspend fun claimFireflyCoins(today: LocalDate, requested: Int, dailyCap: Int): Int =
        claimDailyAllowance(FIREFLY_GOLD_DATE, FIREFLY_GOLD_TODAY, today, requested, dailyCap)

    /** Atomically caps Purr Break coins for [today] at [dailyCap]. Returns the coins allowed to be paid. */
    suspend fun claimPurrCoins(today: LocalDate, requested: Int, dailyCap: Int): Int =
        claimDailyAllowance(PURR_GOLD_DATE, PURR_GOLD_TODAY, today, requested, dailyCap)

    /** Reserves one gold-bought play token for [today]. Returns false once [dailyLimit] is reached. */
    suspend fun claimTokenPurchase(today: LocalDate, dailyLimit: Int): Boolean =
        claimDailyAllowance(TOKENS_BOUGHT_DATE, TOKENS_BOUGHT_TODAY, today, 1, dailyLimit) == 1

    /** Gives back a reservation made by [claimTokenPurchase] when the purchase did not go through. */
    suspend fun releaseTokenPurchase(today: LocalDate) {
        val dayKey = today.toString()
        context.dataStore.edit { prefs ->
            if (prefs[TOKENS_BOUGHT_DATE] == dayKey) {
                prefs[TOKENS_BOUGHT_TODAY] = ((prefs[TOKENS_BOUGHT_TODAY] ?: 0) - 1).coerceAtLeast(0)
            }
        }
    }

    /**
     * Adds up to [requested] to a per-day counter stored under [dateKey]/[countKey], never past [dailyCap].
     * The counter restarts when the stored date is not [today]. Returns the amount actually added.
     */
    private suspend fun claimDailyAllowance(
        dateKey: Preferences.Key<String>,
        countKey: Preferences.Key<Int>,
        today: LocalDate,
        requested: Int,
        dailyCap: Int
    ): Int {
        if (requested <= 0) return 0
        var granted = 0
        val dayKey = today.toString()
        context.dataStore.edit { prefs ->
            val current = if (prefs[dateKey] == dayKey) prefs[countKey] ?: 0 else 0
            val remaining = (dailyCap - current).coerceAtLeast(0)
            granted = requested.coerceAtMost(remaining)
            if (granted > 0) {
                prefs[dateKey] = dayKey
                prefs[countKey] = current + granted
            }
        }
        return granted
    }

    /** Stores [score] if it beats the recorded firefly best. Returns true if a new record was set. */
    suspend fun updateFireflyBest(score: Int): Boolean {
        var isNewBest = false
        context.dataStore.edit { preferences ->
            val prev = preferences[FIREFLY_BEST] ?: 0
            if (score > prev) {
                preferences[FIREFLY_BEST] = score
                isNewBest = prev > 0
            }
        }
        return isNewBest
    }

    suspend fun markWelcomeFed() {
        context.dataStore.edit { it[WELCOME_FED] = true }
    }

    suspend fun markWelcomeWalked() {
        context.dataStore.edit { it[WELCOME_WALKED] = true }
    }

    suspend fun markWelcomeWidget() {
        context.dataStore.edit { it[WELCOME_WIDGET] = true }
    }

    suspend fun claimWelcomeChecklist(): Boolean {
        var claimed = false
        context.dataStore.edit { prefs ->
            if (prefs[WELCOME_CLAIMED] != true) {
                prefs[WELCOME_CLAIMED] = true
                claimed = true
            }
        }
        return claimed
    }

    /** Consumes 1 streak freeze to protect [date]. Returns true if applied. */
    suspend fun consumeStreakFreeze(date: LocalDate): Boolean {
        var used = false
        context.dataStore.edit { prefs ->
            val count = prefs[STREAK_FREEZE_COUNT] ?: DEFAULT_STREAK_FREEZES
            val existing = prefs[FROZEN_DATES].orEmpty()
                .split(',')
                .filter { it.isNotBlank() }
                .toMutableSet()
            val key = date.toString()
            if (key in existing) return@edit
            if (count <= 0) return@edit
            existing.add(key)
            // Keep enough frozen dates to cover StreakCalculator's 365-day lookback
            val cutoff = date.minusDays(FROZEN_RETENTION_DAYS).toString()
            val trimmed = existing.filter { it >= cutoff }.sorted()
            prefs[STREAK_FREEZE_COUNT] = count - 1
            prefs[FROZEN_DATES] = trimmed.joinToString(",")
            used = true
        }
        return used
    }

    suspend fun addStreakFreeze(delta: Int, maxCount: Int = MAX_STREAK_FREEZES) {
        context.dataStore.edit { prefs ->
            val current = prefs[STREAK_FREEZE_COUNT] ?: DEFAULT_STREAK_FREEZES
            prefs[STREAK_FREEZE_COUNT] = (current + delta).coerceIn(0, maxCount)
        }
    }

    /** Atomically increments streak freeze count by 1 only if below [maxCount]. Returns true if reserved. */
    suspend fun reserveStreakFreeze(maxCount: Int = MAX_STREAK_FREEZES): Boolean {
        var reserved = false
        context.dataStore.edit { prefs ->
            val current = prefs[STREAK_FREEZE_COUNT] ?: DEFAULT_STREAK_FREEZES
            if (current < maxCount) {
                prefs[STREAK_FREEZE_COUNT] = current + 1
                reserved = true
            }
        }
        return reserved
    }

    /** Rolls back a reservation made by [reserveStreakFreeze] when payment did not go through. */
    suspend fun releaseStreakFreeze() {
        context.dataStore.edit { prefs ->
            val current = prefs[STREAK_FREEZE_COUNT] ?: DEFAULT_STREAK_FREEZES
            prefs[STREAK_FREEZE_COUNT] = (current - 1).coerceAtLeast(0)
        }
    }

    /** Grants 1 free weekly streak freeze (up to 2) when entering a new ISO week. */
    suspend fun grantWeeklyFreezeIfDue(today: LocalDate): Boolean {
        val wf = WeekFields.ISO
        val weekKey = "${today.get(wf.weekBasedYear())}-W${today.get(wf.weekOfWeekBasedYear())}"
        var granted = false
        context.dataStore.edit { prefs ->
            val last = prefs[LAST_WEEKLY_FREEZE_WEEK]
            if (last == null) {
                prefs[LAST_WEEKLY_FREEZE_WEEK] = weekKey
            } else if (last != weekKey) {
                prefs[LAST_WEEKLY_FREEZE_WEEK] = weekKey
                val current = prefs[STREAK_FREEZE_COUNT] ?: DEFAULT_STREAK_FREEZES
                if (current < WEEKLY_FREEZE_CAP) {
                    prefs[STREAK_FREEZE_COUNT] = current + 1
                    granted = true
                }
            }
        }
        return granted
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[ONBOARDING_COMPLETED] = completed
            if (completed && preferences[FIRST_INSTALL_DATE].isNullOrBlank()) {
                preferences[FIRST_INSTALL_DATE] = LocalDate.now().toString()
            }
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
        updateThemeMode(if (isDark) ThemeMode.DARK else ThemeMode.LIGHT)
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.dataStore.edit { preferences ->
            preferences[THEME_MODE] = mode.key
            preferences[IS_DARK_MODE] = mode == ThemeMode.DARK
        }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun updateQuietHoursEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[QUIET_HOURS_ENABLED] = enabled
        }
    }

    suspend fun updateSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[SOUND_ENABLED] = enabled
        }
    }

    suspend fun updateHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun updateDistanceUnit(unit: DistanceUnit) {
        context.dataStore.edit { preferences ->
            preferences[DISTANCE_UNIT] = unit.key
        }
    }

    suspend fun dismissWidgetPrompt() {
        context.dataStore.edit { it[WIDGET_PROMPT_DISMISSED] = true }
    }

    suspend fun markReviewPrompted() {
        context.dataStore.edit { it[REVIEW_PROMPTED] = true }
    }

    suspend fun recordAppOpened(nowMs: Long = System.currentTimeMillis()) {
        context.dataStore.edit { it[LAST_APP_OPEN_MS] = nowMs }
        // Reset notification fatigue counter when user returns to the app
        context.getSharedPreferences("cat_status_prefs", Context.MODE_PRIVATE)
            .edit()
            .putInt("ignored_notif_count", 0)
            .apply()
    }

    suspend fun markStreakNudgeSent(today: LocalDate): Boolean {
        var sent = false
        context.dataStore.edit { prefs ->
            if (prefs[LAST_STREAK_NUDGE_DATE] != today.toString()) {
                prefs[LAST_STREAK_NUDGE_DATE] = today.toString()
                sent = true
            }
        }
        return sent
    }

    suspend fun markGoalNotifSent(today: LocalDate): Boolean {
        var sent = false
        context.dataStore.edit { prefs ->
            if (prefs[LAST_GOAL_NOTIF_DATE] != today.toString()) {
                prefs[LAST_GOAL_NOTIF_DATE] = today.toString()
                sent = true
            }
        }
        return sent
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
        context.getSharedPreferences("cat_status_prefs", Context.MODE_PRIVATE).edit().clear().apply()
    }

    companion object {
        const val DEFAULT_STREAK_FREEZES = 1
        const val WEEKLY_FREEZE_CAP = 2
        const val MAX_STREAK_FREEZES = 3
        private const val FROZEN_RETENTION_DAYS = 400L
    }
}
