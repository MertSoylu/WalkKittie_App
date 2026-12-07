package com.mert.paticat.demo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mert.paticat.WalkSessionManager
import com.mert.paticat.data.local.dao.CatDao
import com.mert.paticat.data.local.dao.DailyStatsDao
import com.mert.paticat.data.local.dao.InventoryDao
import com.mert.paticat.data.local.dao.UnlockedItemDao
import com.mert.paticat.data.local.dao.UserProfileDao
import com.mert.paticat.data.local.dao.WalkSessionDao
import com.mert.paticat.data.local.entity.CatEntity
import com.mert.paticat.data.local.entity.DailyStatsEntity
import com.mert.paticat.data.local.entity.InventoryEntity
import com.mert.paticat.data.local.entity.UnlockedItemEntity
import com.mert.paticat.data.local.entity.UserProfileEntity
import com.mert.paticat.data.local.entity.WalkSessionEntity
import com.mert.paticat.data.local.preferences.dataStore
import com.mert.paticat.domain.model.StickerCatalog
import com.mert.paticat.domain.repository.DataResetRepository
import com.mert.paticat.widget.WidgetUpdater
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Debug-only: fills the app with a believable six-week player for store screenshots.
 *
 *   adb shell am broadcast -n com.mert.paticat/.demo.DemoDataReceiver -a com.mert.paticat.demo.SEED --es lang tr
 *   adb shell am broadcast -n com.mert.paticat/.demo.DemoDataReceiver -a com.mert.paticat.demo.WALK
 *   (force-stop and reopen the app: the walk comes back paused)
 *   adb shell am broadcast -n com.mert.paticat/.demo.DemoDataReceiver -a com.mert.paticat.demo.WALK_FEED
 *
 * SEED wipes all data first. WALK stores a walk that started 19 minutes ago. WALK_FEED resumes it
 * and feeds brisk steps for two minutes so cadence and tempo show live values.
 */
class DemoDataReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun dataReset(): DataResetRepository
        fun catDao(): CatDao
        fun statsDao(): DailyStatsDao
        fun profileDao(): UserProfileDao
        fun walkDao(): WalkSessionDao
        fun unlockedDao(): UnlockedItemDao
        fun inventoryDao(): InventoryDao
        fun walkSessionManager(): WalkSessionManager
    }

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val deps = EntryPointAccessors.fromApplication(app, Deps::class.java)
        val pending = goAsync()
        scope.launch {
            try {
                when (intent.action) {
                    ACTION_SEED -> seed(app, deps, intent.getStringExtra("lang") ?: "tr", intent.getStringExtra("theme") ?: "light")
                    ACTION_WALK -> storeWalk(app)
                    ACTION_WALK_FEED -> scope.launch { feedWalk(deps.walkSessionManager()) }
                }
                Log.i(TAG, "done: ${intent.action}")
            } catch (e: Exception) {
                Log.e(TAG, "failed: ${intent.action}", e)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun seed(context: Context, deps: Deps, lang: String, theme: String) {
        deps.dataReset().resetAllData()
        DemoMode.set(context, true)

        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val isTr = lang == "tr"

        // Six weeks of steps: a 16-day streak running now, a 23-day best streak before one missed day.
        val stats = (0..44).map { daysAgo ->
            val date = today.minusDays(daysAgo.toLong())
            val steps = when {
                daysAgo == 0 -> 6_412
                daysAgo == 17 -> 4_870
                daysAgo > 40 -> 3_100 + (daysAgo * 733) % 2_600
                daysAgo == 9 -> 13_942
                else -> {
                    val weekend = date.dayOfWeek.value >= 6
                    8_150 + (daysAgo * 1_237) % 3_400 + if (weekend) 1_600 else 0
                }
            }
            DailyStatsEntity(
                date = date.toString(),
                steps = steps,
                caloriesBurned = (steps * 0.04).toInt(),
                distanceKm = steps * 0.75 / 1000.0,
                activeMinutes = steps / 110,
                lastSyncTime = System.currentTimeMillis(),
                stepGoal = GOAL
            )
        }
        // Fourteen walks over the last month, newest first.
        val walks = listOf(
            1 to 3_420, 3 to 2_860, 4 to 4_810, 6 to 2_150, 8 to 3_980, 10 to 3_310, 12 to 2_640,
            15 to 4_220, 17 to 2_310, 19 to 3_760, 22 to 2_980, 24 to 4_450, 27 to 3_120, 29 to 2_540
        )
        val fish = mapOf(
            "fish_minnow" to 2, "fish_perch" to 0, "fish_carp" to 1, "fish_trout" to 0,
            "fish_pike" to 1, "fish_salmon" to 0, "fish_koi" to 1, "fish_golden_carp" to 1
        )
        val now = System.currentTimeMillis()

        // Unlocks go in before any stats, so the app's milestone watcher finds nothing new to pay.
        val unlocked = deps.unlockedDao()
        StickerCatalog.evaluateEligible(
            totalSteps = stats.sumOf { it.steps.toLong() },
            bestDaySteps = stats.maxOf { it.steps },
            longestStreak = 23,
            walkCount = walks.size,
            discoveredFishCount = fish.size
        ).forEach { id -> unlocked.insertIfAbsent(UnlockedItemEntity(id, StickerCatalog.CATEGORY_STICKER, now, 1)) }
        fish.forEach { (id, count) -> unlocked.insertIfAbsent(UnlockedItemEntity(id, "FISH", now, count)) }
        listOf("hat_beanie" to "HAT", "hat_straw" to "HAT", "scene_rainy_window" to "SCENE", "scene_forest_camp" to "SCENE")
            .forEach { (id, category) -> unlocked.insertIfAbsent(UnlockedItemEntity(id, category, now, 1)) }

        stats.forEach { deps.statsDao().insertDailyStats(it) }
        val profile = UserProfileEntity(name = if (isTr) "Elif" else "Emma", dailyStepGoal = GOAL, currentStreak = 16, longestStreak = 23)
        deps.profileDao().insertProfile(profile)
        walks.forEachIndexed { i, (daysAgo, steps) ->
            val date = today.minusDays(daysAgo.toLong())
            val cadence = 104 + (i * 7) % 26
            val durationSec = steps * 60 / cadence
            val start = date.atTime(18, 10 + i % 40).atZone(zone).toInstant().toEpochMilli()
            deps.walkDao().insert(
                WalkSessionEntity(
                    date = date.toString(),
                    startTime = start,
                    endTime = start + durationSec * 1000L,
                    durationSec = durationSec,
                    targetDurationMin = if (i % 3 == 0) 0 else 30,
                    steps = steps,
                    distanceKm = steps * 0.75 / 1000.0,
                    calories = (steps * 0.04).toInt(),
                    avgCadence = cadence,
                    briskSeconds = durationSec * 2 / 3,
                    coinsEarned = steps * 3 / (2 * 150),
                    tokensEarned = if (cadence >= 125) 2 else 1
                )
            )
        }
        listOf("dry_food" to 2, "canned_food" to 1, "tuna" to 1)
            .forEach { (id, qty) -> deps.inventoryDao().upsert(InventoryEntity(foodItemId = id, quantity = qty)) }

        deps.catDao().insertCat(
            CatEntity(
                name = "Mochi", hunger = 84, mood = 88, coins = COINS,
                lastUpdated = now, lastInteractionTime = now, playTokens = 4,
                equippedHatId = "hat_straw", equippedSceneId = "scene_forest_camp"
            )
        )

        val wf = WeekFields.ISO
        val weekKey = "${today.get(wf.weekBasedYear())}-W${today.get(wf.weekOfWeekBasedYear())}"
        context.dataStore.edit { p ->
            p[bool("onboarding_completed_v2")] = true
            p[bool("is_language_selected_v2")] = true
            p[str("locale_language")] = lang
            p[str("theme_mode")] = theme
            p[str("user_name")] = if (isTr) "Elif" else "Emma"
            p[bool("step_counting_enabled_v2")] = true
            p[bool("welcome_fed")] = true
            p[bool("welcome_walked")] = true
            p[bool("welcome_widget")] = true
            p[bool("welcome_claimed")] = true
            p[bool("widget_prompt_dismissed")] = true
            p[bool("review_prompted")] = true
            p[str("first_install_date")] = today.minusDays(44).toString()
            p[int("streak_freeze_count")] = 2
            p[str("last_weekly_freeze_week")] = weekKey
            p[int("firefly_best")] = 64
            p[str("cat_coat")] = "orange"
            p[long("last_app_open_ms")] = now
        }
        // Anything the app paid while the rows were going in is undone.
        delay(1_500)
        deps.catDao().updateCoins(COINS)
        deps.profileDao().insertProfile(profile)
        WidgetUpdater.refreshFromStorage(context)
    }

    /** Stores a walk that started 19 minutes ago; the app restores it (paused) on its next start. */
    private suspend fun storeWalk(context: Context) {
        val now = System.currentTimeMillis()
        val activeMs = 18 * 60_000L + 40_000L
        val snapshot = listOf("v2", now - 19 * 60_000L, 30, activeMs, 13 * 60_000L, 4 * 60_000L, 2_184, 19, 0)
            .joinToString(",")
        context.dataStore.edit { it[str("walk_session_snapshot")] = snapshot }
    }

    /** Resumes the restored walk and feeds about 132 steps per minute for two minutes. */
    private suspend fun feedWalk(manager: WalkSessionManager) {
        manager.resume()
        repeat(240) { i ->
            delay(500)
            val steps = if (i % 4 == 0) 2 else 1
            manager.consumeSteps(0L, steps.toLong())
        }
    }

    private fun bool(name: String): Preferences.Key<Boolean> = booleanPreferencesKey(name)
    private fun str(name: String): Preferences.Key<String> = stringPreferencesKey(name)
    private fun int(name: String): Preferences.Key<Int> = intPreferencesKey(name)
    private fun long(name: String): Preferences.Key<Long> = longPreferencesKey(name)

    private companion object {
        const val TAG = "DemoData"
        const val ACTION_SEED = "com.mert.paticat.demo.SEED"
        const val ACTION_WALK = "com.mert.paticat.demo.WALK"
        const val ACTION_WALK_FEED = "com.mert.paticat.demo.WALK_FEED"
        const val GOAL = 8_000
        const val COINS = 640
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
