package com.mert.paticat.domain.repository

import com.mert.paticat.domain.model.ShopItem
import kotlinx.coroutines.flow.Flow

/** Outcome of buying a play token with gold. */
enum class TokenPurchaseResult { BOUGHT, NOT_ENOUGH_GOLD, DAILY_LIMIT }

/**
 * Food shop and pantry (inventory).
 */
interface ShopRepository {
    /** Pantry contents: food item to quantity owned (quantity > 0 only). */
    fun getInventory(): Flow<Map<ShopItem, Int>>

    /** Buys one unit with gold. Returns false if gold is short or the pantry slot is full. */
    suspend fun buyFood(item: ShopItem): Boolean

    /**
     * Uses one unit from the pantry: hunger += hungerRestore, mood += moodBoost (both clamped to 100).
     * Returns false if the item is not owned or the cat is already full.
     */
    suspend fun feedCatWithItem(item: ShopItem): Boolean

    /** Gold-bought play tokens so far today. */
    fun tokensBoughtToday(): Flow<Int>

    /**
     * Buys one play token for [com.mert.paticat.domain.model.EconomyConfig.PLAY_TOKEN_PRICE] gold,
     * at most [com.mert.paticat.domain.model.EconomyConfig.PLAY_TOKEN_DAILY_LIMIT] times a day.
     */
    suspend fun buyPlayToken(): TokenPurchaseResult
}
