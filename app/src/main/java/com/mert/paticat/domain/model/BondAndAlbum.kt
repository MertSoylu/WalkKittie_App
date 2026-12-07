package com.mert.paticat.domain.model

import androidx.annotation.StringRes
import com.mert.paticat.R
import java.time.LocalDate

/**
 * Warm companion bond stages based on lifetime steps & active days (no grindy XP bar).
 */
enum class BondTier(
    val minSteps: Long,
    val minActiveDays: Int,
    @StringRes val titleRes: Int
) {
    NEW_FRIEND(0L, 0, R.string.bond_tier_1),
    WALK_BUDDY(15_000L, 3, R.string.bond_tier_2),
    CLOSE_COMPANION(75_000L, 14, R.string.bond_tier_3),
    SOUL_MATE(250_000L, 45, R.string.bond_tier_4);

    companion object {
        fun forProgress(totalSteps: Long, activeDays: Int): BondTier =
            entries.lastOrNull { totalSteps >= it.minSteps || activeDays >= it.minActiveDays } ?: NEW_FRIEND

        fun nextAfter(tier: BondTier): BondTier? =
            entries.getOrNull(tier.ordinal + 1)
    }
}

/**
 * Cozy milestone stickers collected in the Hatıra Defteri (Sticker Album).
 * Stored in `unlocked_items` under category "STICKER".
 */
data class MilestoneSticker(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
    val coinReward: Int,
    val tokenReward: Int = 0
)

object StickerCatalog {
    const val CATEGORY_STICKER = "STICKER"

    val FIRST_STEPS = MilestoneSticker("sticker_first_steps", R.string.sticker_first_steps, R.string.sticker_first_steps_desc, 15)
    val FIRST_WALK = MilestoneSticker("sticker_first_walk", R.string.sticker_first_walk, R.string.sticker_first_walk_desc, 15)
    val TEN_K_DAY = MilestoneSticker("sticker_10k_day", R.string.sticker_10k_day, R.string.sticker_10k_day_desc, 25)
    val STREAK_7 = MilestoneSticker("sticker_streak_7", R.string.sticker_streak_7, R.string.sticker_streak_7_desc, 35, tokenReward = 1)
    val STREAK_30 = MilestoneSticker("sticker_streak_30", R.string.sticker_streak_30, R.string.sticker_streak_30_desc, 75, tokenReward = 2)
    val KM_50 = MilestoneSticker("sticker_50km", R.string.sticker_50km, R.string.sticker_50km_desc, 40)
    val FISH_6 = MilestoneSticker("sticker_fish_6", R.string.sticker_fish_6, R.string.sticker_fish_6_desc, 30)
    val FISH_12 = MilestoneSticker("sticker_fish_12", R.string.sticker_fish_12, R.string.sticker_fish_12_desc, 80, tokenReward = 2)

    // Long-run milestones (2.1): goals for the second and third month, all earned by walking.
    val WALKS_25 = MilestoneSticker("sticker_walks_25", R.string.sticker_walks_25, R.string.sticker_walks_25_desc, 50, tokenReward = 1)
    val TWENTY_K_DAY = MilestoneSticker("sticker_20k_day", R.string.sticker_20k_day, R.string.sticker_20k_day_desc, 60, tokenReward = 1)
    val KM_200 = MilestoneSticker("sticker_200km", R.string.sticker_200km, R.string.sticker_200km_desc, 100, tokenReward = 1)
    val WALKS_100 = MilestoneSticker("sticker_walks_100", R.string.sticker_walks_100, R.string.sticker_walks_100_desc, 120, tokenReward = 2)
    val STREAK_100 = MilestoneSticker("sticker_streak_100", R.string.sticker_streak_100, R.string.sticker_streak_100_desc, 150, tokenReward = 3)
    val KM_500 = MilestoneSticker("sticker_500km", R.string.sticker_500km, R.string.sticker_500km_desc, 200, tokenReward = 3)

    val ALL: List<MilestoneSticker> = listOf(
        FIRST_STEPS, FIRST_WALK, TEN_K_DAY, STREAK_7, STREAK_30, KM_50, FISH_6, FISH_12,
        WALKS_25, TWENTY_K_DAY, KM_200, WALKS_100, STREAK_100, KM_500
    )

    private const val KM_PER_STEP = 0.75 / 1000.0

    fun evaluateEligible(
        totalSteps: Long,
        bestDaySteps: Int,
        longestStreak: Int,
        walkCount: Int,
        discoveredFishCount: Int
    ): Set<String> = buildSet {
        val km = totalSteps * KM_PER_STEP
        if (totalSteps >= 1_000L) add(FIRST_STEPS.id)
        if (walkCount >= 1) add(FIRST_WALK.id)
        if (bestDaySteps >= 10_000) add(TEN_K_DAY.id)
        if (longestStreak >= 7) add(STREAK_7.id)
        if (longestStreak >= 30) add(STREAK_30.id)
        if (km >= 50.0) add(KM_50.id)
        if (discoveredFishCount >= 6) add(FISH_6.id)
        if (discoveredFishCount >= 12) add(FISH_12.id)
        if (walkCount >= 25) add(WALKS_25.id)
        if (bestDaySteps >= 20_000) add(TWENTY_K_DAY.id)
        if (km >= 200.0) add(KM_200.id)
        if (walkCount >= 100) add(WALKS_100.id)
        if (longestStreak >= 100) add(STREAK_100.id)
        if (km >= 500.0) add(KM_500.id)
    }
}

/**
 * One gentle rotating mini-goal per calendar day to give a light daily rhythm without overwhelm.
 */
enum class DailyMiniGoalType(
    @StringRes val titleRes: Int,
    val coinReward: Int,
    val tokenReward: Int = 0
) {
    STEPS_3K(R.string.mini_goal_steps_3k, 15),
    COMPLETE_WALK(R.string.mini_goal_walk, 15, tokenReward = 1),
    SOLVE_TRAIL(R.string.mini_goal_trail, 15),
    HALF_GOAL(R.string.mini_goal_half_goal, 15);

    companion object {
        fun forDate(date: LocalDate): DailyMiniGoalType {
            val idx = ((date.toEpochDay() % entries.size) + entries.size).toInt() % entries.size
            return entries[idx]
        }
    }
}
