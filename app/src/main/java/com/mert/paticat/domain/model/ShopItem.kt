package com.mert.paticat.domain.model

import com.mert.paticat.R

/**
 * A food item sold in the shop. Feeding restores hunger and boosts mood.
 */
data class ShopItem(
    val id: String,
    val nameResId: Int,
    val price: Int,          // Gold cost
    val hungerRestore: Int,  // +hunger when fed
    val moodBoost: Int,      // +mood when fed
    val emoji: String,
    val iconRes: Int = 0     // sticker illustration (R.drawable.food_*)
) {
    companion object {
        val DRY_FOOD = ShopItem(
            id = "dry_food",
            nameResId = R.string.shop_item_dry_food,
            price = EconomyConfig.ShopPrices.DRY_FOOD,
            hungerRestore = 12,
            moodBoost = 2,
            emoji = "🥣",
            iconRes = R.drawable.food_dry_food
        )

        val CANNED_FOOD = ShopItem(
            id = "canned_food",
            nameResId = R.string.shop_item_canned_food,
            price = EconomyConfig.ShopPrices.CANNED_FOOD,
            hungerRestore = 26,
            moodBoost = 4,
            emoji = "🥫",
            iconRes = R.drawable.food_canned_food
        )

        val TUNA = ShopItem(
            id = "tuna",
            nameResId = R.string.shop_item_tuna,
            price = EconomyConfig.ShopPrices.TUNA,
            hungerRestore = 45,
            moodBoost = 8,
            emoji = "🐟",
            iconRes = R.drawable.food_tuna
        )

        val PREMIUM_FEAST = ShopItem(
            id = "premium_feast",
            nameResId = R.string.shop_item_premium_feast,
            price = EconomyConfig.ShopPrices.PREMIUM_FEAST,
            hungerRestore = 70,
            moodBoost = 15,
            emoji = "🍗",
            iconRes = R.drawable.food_premium_feast
        )

        /** All shop items, ordered by price. */
        val ALL = listOf(DRY_FOOD, CANNED_FOOD, TUNA, PREMIUM_FEAST)

        fun getById(id: String): ShopItem? = ALL.find { it.id == id }
    }
}
