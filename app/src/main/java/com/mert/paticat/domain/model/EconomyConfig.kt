package com.mert.paticat.domain.model

/**
 * Centralized gold economy parameters.
 */
object EconomyConfig {
    const val MAX_GOLD = 99_999
    const val MAX_INVENTORY_PER_ITEM = 9

    const val STEPS_PER_COIN = 150


    const val DAILY_GOAL_GOLD_REWARD = 25
    const val DAILY_GOAL_TOKEN_REWARD = 1

    const val WELCOME_CHECKLIST_GOLD_REWARD = 25
    const val FIREFLY_DAILY_GOLD_CAP = 30
    const val STREAK_FREEZE_PRICE = 40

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
    UNKNOWN;

    companion object {
        /** Maps a stored name back to a source; unknown or legacy names become [UNKNOWN]. */
        fun fromStored(name: String): EconomySource =
            entries.firstOrNull { it.name == name } ?: UNKNOWN
    }
}
