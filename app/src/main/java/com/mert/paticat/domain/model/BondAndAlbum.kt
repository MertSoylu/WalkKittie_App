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

    val ALL: List<MilestoneSticker> = listOf(
        FIRST_STEPS, FIRST_WALK, TEN_K_DAY, STREAK_7, STREAK_30, KM_50, FISH_6, FISH_12
    )

    fun evaluateEligible(
        totalSteps: Long,
        bestDaySteps: Int,
        longestStreak: Int,
        walkCount: Int,
        discoveredFishCount: Int
    ): Set<String> = buildSet {
        if (totalSteps >= 1_000L) add(FIRST_STEPS.id)
        if (walkCount >= 1) add(FIRST_WALK.id)
        if (bestDaySteps >= 10_000) add(TEN_K_DAY.id)
        if (longestStreak >= 7) add(STREAK_7.id)
        if (longestStreak >= 30) add(STREAK_30.id)
        if ((totalSteps * 0.75) / 1000.0 >= 50.0) add(KM_50.id)
        if (discoveredFishCount >= 6) add(FISH_6.id)
        if (discoveredFishCount >= 12) add(FISH_12.id)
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
