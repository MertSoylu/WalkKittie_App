package com.mert.paticat.domain.model

/**
 * Centralized gold economy parameters.
 */
object EconomyConfig {
    const val MAX_GOLD = 99_999
    const val MAX_INVENTORY_PER_ITEM = 9

    const val STEPS_PER_COIN = 150

    const val DAILY_GOLD_AD_LIMIT = 3
    const val GOLD_PER_AD = 8

    object ShopPrices {
        const val DRY_FOOD = 12
        const val CANNED_FOOD = 30
        const val TUNA = 48
        const val PREMIUM_FEAST = 70
    }
}

/**
 * Origin of a gold balance change, stored in the economy event log.
 */
enum class EconomySource {
    STEP_REWARD,
    STEP_RECONCILIATION,
    AD_REWARD,
    SHOP_PURCHASE,
    WALK_SESSION,
    ACTIVITY_REWARD,
    COSMETIC_PURCHASE,
    FISH_SALE,
    UNKNOWN;

    companion object {
        /** Maps a stored name back to a source; unknown or legacy names become [UNKNOWN]. */
        fun fromStored(name: String): EconomySource =
            entries.firstOrNull { it.name == name } ?: UNKNOWN
    }
}
