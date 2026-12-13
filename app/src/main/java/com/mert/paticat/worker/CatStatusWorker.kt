package com.mert.paticat.worker

import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mert.paticat.MainViewModel
import com.mert.paticat.R
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.Cat
import com.mert.paticat.domain.model.StreakCalculator
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.HealthRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import com.mert.paticat.utils.CatLook
import com.mert.paticat.utils.KittieNotifications
import com.mert.paticat.utils.NotificationChannels
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime

/**
 * Periodic cat maintenance:
 *  - Persists hunger & mood decay.
 *  - Sends personalized, quiet-hours-aware hunger reminders with fatigue backoff (deep-linked to Cat).
 *  - Sends a gentle evening streak-at-risk nudge once per day when a streak is close to completion.
 */
@HiltWorker
class CatStatusWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val catRepository: CatRepository,
    private val healthRepository: HealthRepository,
    private val userProfileRepository: UserProfileRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        // Persist decay accumulated since last run even when notifications are off
        catRepository.decreaseHungerOverTime()

        if (!userPreferencesRepository.isOnboardingCompleted.first()) {
            return Result.success()
        }
        if (!userPreferencesRepository.notificationsEnabled.first()) {
            return Result.success()
        }
        if (!NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) {
            return Result.success()
        }

        // Respect quiet hours (22:00 - 08:30) so we never wake the user at 3 AM
        val quietEnabled = userPreferencesRepository.quietHoursEnabled.first()
        val nowTime = LocalTime.now()
        if (quietEnabled && isQuietHour(nowTime)) {
            return Result.success()
        }

        val cat = catRepository.getCatOnce()

        // 1. Evening Streak-at-Risk nudge (19:00 - 21:30)
        if (nowTime.hour in 19..21) {
            maybeSendStreakRiskNudge(cat.name)
        }

        // 2. Gentle Hunger reminder with fatigue backoff
        if (cat.hunger < Cat.HUNGRY_THRESHOLD) {
            notifyHungerIfDue(cat.name)
        }

        return Result.success()
    }

    private suspend fun maybeSendStreakRiskNudge(catName: String) {
        val profile = userProfileRepository.getUserProfileOnce() ?: return
        val today = LocalDate.now()
        val rangeStart = today.minusDays(STREAK_LOOKBACK_DAYS)
        val stats = healthRepository.getStatsForDateRange(rangeStart, today).first()
        val byDate = stats.associateBy { it.date }
        val todayStats = byDate[today]
        val todaySteps = todayStats?.steps ?: 0
        val goal = (todayStats?.effectiveGoal(profile.dailyStepGoal) ?: profile.dailyStepGoal).coerceAtLeast(1)
        if (todaySteps >= goal) return

        val frozenDates = userPreferencesRepository.frozenDates.first()
        val availableFreezes = userPreferencesRepository.streakFreezeCount.first()
        val candidate = StreakCalculator.autoFreezeCandidate(
            today = today,
            statsByDate = byDate,
            defaultGoal = profile.dailyStepGoal,
            frozenDates = frozenDates,
            availableFreezes = availableFreezes
        )
        val effectiveFrozen = if (candidate != null) frozenDates + candidate else frozenDates
        val liveStreak = StreakCalculator.calculate(
            today = today,
            statsByDate = byDate,
            defaultGoal = profile.dailyStepGoal,
            frozenDates = effectiveFrozen
        )
        if (liveStreak < 1) return

        // Nudge if they already started walking (>= 30%) or have a strong 3+ day streak to protect
        if (todaySteps < goal * 0.3 && liveStreak < 3) return
        if (!userPreferencesRepository.markStreakNudgeSent(today)) return

        val remaining = NumberFormat.getIntegerInstance().format((goal - todaySteps).coerceAtLeast(1))
        val ctx = applicationContext
        val look = runCatching { CatLook.load(catRepository, userPreferencesRepository) }.getOrNull()
        val text = ctx.getString(R.string.notif_streak_risk_text, catName, remaining)
        val builder = NotificationCompat.Builder(ctx, NotificationChannels.GOALS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_flame)
            .setColor(KittieNotifications.ACCENT)
            .setContentTitle(ctx.getString(R.string.notif_streak_risk_title, liveStreak))
            .setContentText(text)
            .setLargeIcon(KittieNotifications.catIcon(ctx, look, R.drawable.cat_walk))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(KittieNotifications.deepLink(ctx, MainViewModel.DEEP_LINK_TODAY, STREAK_NOTIFICATION_ID))
            .addAction(
                R.drawable.ic_stat_walk,
                ctx.getString(R.string.walk_cta),
                KittieNotifications.deepLink(ctx, MainViewModel.DEEP_LINK_WALK, STREAK_NOTIFICATION_ID + 10)
            )
            .setAutoCancel(true)
        KittieNotifications.applyGoalProgress(ctx, builder, todaySteps, goal)
        val notification = builder.build()

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(STREAK_NOTIFICATION_ID, notification)
    }

    private suspend fun notifyHungerIfDue(catName: String) {
        val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastNotified = prefs.getLong(KEY_LAST_HUNGER_NOTIF, 0L)
        val ignoredCount = prefs.getInt(KEY_IGNORED_COUNT, 0)

        // Fatigue backoff: 6h -> 24h -> 72h -> pause gently until user opens the app again
        val cooldownMs = when (ignoredCount) {
            0 -> 6L * HOUR_MS
            1 -> 24L * HOUR_MS
            2 -> 72L * HOUR_MS
            else -> return
        }
        if (now - lastNotified < cooldownMs) return

        sendHungerNotification(catName)
        prefs.edit()
            .putLong(KEY_LAST_HUNGER_NOTIF, now)
            .putInt(KEY_IGNORED_COUNT, ignoredCount + 1)
            .apply()
    }

    private suspend fun sendHungerNotification(catName: String) {
        val ctx = applicationContext
        val look = runCatching { CatLook.load(catRepository, userPreferencesRepository) }.getOrNull()
        val openCat = KittieNotifications.deepLink(ctx, MainViewModel.DEEP_LINK_CAT, NOTIFICATION_ID)
        val text = ctx.getString(R.string.notif_cat_hungry_text, catName)
        val notification = NotificationCompat.Builder(ctx, NotificationChannels.CAT_STATUS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bowl)
            .setColor(KittieNotifications.ACCENT)
            .setContentTitle(ctx.getString(R.string.notif_cat_hungry_title, catName))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setLargeIcon(KittieNotifications.catIcon(ctx, look, R.drawable.cat_hungry))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openCat)
            .addAction(R.drawable.ic_stat_bowl, ctx.getString(R.string.widget_feed), openCat)
            .addAction(
                R.drawable.ic_stat_walk,
                ctx.getString(R.string.walk_cta),
                KittieNotifications.deepLink(ctx, MainViewModel.DEEP_LINK_WALK, NOTIFICATION_ID + 10)
            )
            .setAutoCancel(true)
            .build()

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val PREFS_NAME = "cat_status_prefs"
        private const val KEY_LAST_HUNGER_NOTIF = "last_hunger_notif_time"
        private const val KEY_IGNORED_COUNT = "ignored_notif_count"
        private const val NOTIFICATION_ID = 1001
        private const val STREAK_NOTIFICATION_ID = 1002
        private const val STREAK_LOOKBACK_DAYS = 365L
        private const val HOUR_MS = 60L * 60L * 1000L

        internal fun isQuietHour(time: LocalTime): Boolean =
            time >= LocalTime.of(22, 0) || time < LocalTime.of(8, 30)
    }
}
