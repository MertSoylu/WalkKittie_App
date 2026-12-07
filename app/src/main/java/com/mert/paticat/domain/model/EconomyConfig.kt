package com.mert.paticat.domain.model

/**
 * Centralized gold economy parameters.
 *
 * Balance rules (2.1):
 * - Walking is the main income: steps, the daily goal and walks earn most of a day's gold.
 * - Every activity that pays gold without a token has a daily cap, so nothing can be farmed idle.
 * - Cosmetics are priced so an 8k-step walker owns everything in about six weeks; the cheapest hat
 *   is reachable in the first days.
 * - Gold never becomes useless: food, Paw Shields and play tokens are bought again and again.
 */
object EconomyConfig {
    const val MAX_GOLD = 99_999
    const val MAX_INVENTORY_PER_ITEM = 9

    const val STEPS_PER_COIN = 150

    const val DAILY_GOAL_GOLD_REWARD = 25
    const val DAILY_GOAL_TOKEN_REWARD = 1

    const val WELCOME_CHECKLIST_GOLD_REWARD = 25
    const val STREAK_FREEZE_PRICE = 40

    /** Gold for the first solved trail puzzle of the day. */
    const val TRAIL_DAILY_GOLD = 10
    const val FIREFLY_DAILY_GOLD_CAP = 15
    const val PURR_DAILY_GOLD_CAP = 10

    /**
     * A play token bought with gold. Must stay above [FishCatalog.expectedSaleValue] so that
     * buying a token to fish and selling the catch always loses gold.
     */
    const val PLAY_TOKEN_PRICE = 30
    const val PLAY_TOKEN_DAILY_LIMIT = 3

    object ShopPrices {
        const val DRY_FOOD = 10
        const val CANNED_FOOD = 20
        const val TUNA = 32
        const val PREMIUM_FEAST = 45
    }
}

/**
 * Origin of a gold balance change, stored in the economy event log.
 */
enum class EconomySource {
    STEP_REWARD,
    STEP_RECONCILIATION,
    DAILY_GOAL_REWARD,
    /** Legacy: rewarded ads were removed; kept so old ledger rows still parse. */
    AD_REWARD,
    SHOP_PURCHASE,
    WALK_SESSION,
    ACTIVITY_REWARD,
    COSMETIC_PURCHASE,
    FISH_SALE,
    MILESTONE_REWARD,
    STREAK_FREEZE_PURCHASE,
    TOKEN_PURCHASE,
    UNKNOWN;

    companion object {
        /** Maps a stored name back to a source; unknown or legacy names become [UNKNOWN]. */
        fun fromStored(name: String): EconomySource =
            entries.firstOrNull { it.name == name } ?: UNKNOWN
    }
}
