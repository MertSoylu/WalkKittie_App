package com.mert.paticat.domain.repository

import com.mert.paticat.domain.model.Cat
import com.mert.paticat.domain.model.CosmeticCategory
import com.mert.paticat.domain.model.EconomySource
import kotlinx.coroutines.flow.Flow

/**
 * Cat state, gold balance and care actions.
 */
interface CatRepository {
    fun getCat(): Flow<Cat>

    /** Current cat with pending decay applied (not persisted). */
    suspend fun getCatOnce(): Cat

    /** Creates the single cat row if it does not exist yet. */
    suspend fun initializeCat()

    suspend fun updateCat(cat: Cat)

    /** Updates only the cat's name without overwriting coins, hunger, mood, or tokens. */
    suspend fun updateCatName(name: String)

    /** Adds (or subtracts, for negative amounts) gold, clamped to 0..MAX_GOLD, and logs the change. */
    suspend fun addCoins(amount: Int, source: EconomySource, note: String? = null)

    /**
     * Atomically checks affordability and deducts [amount] gold inside the coins lock.
     * Returns false without modifying the balance if [amount] is negative or exceeds current gold.
     */
    suspend fun spendCoins(amount: Int, source: EconomySource, note: String? = null): Boolean

    /** Adds [delta] to mood (clamped 0..100). */
    suspend fun updateMood(delta: Int)

    /** Adds to hunger and mood in one atomic write (both clamped 0..100). Used when feeding. */
    suspend fun addHungerAndMood(hungerDelta: Int, moodDelta: Int)

    /** Persists hunger and mood decay for the whole hours elapsed since the last update. */
    suspend fun decreaseHungerOverTime()

    /** Applies pending decay and records the user's latest interaction. */
    suspend fun markUserInteraction()

    /**
     * Pets the cat (+3 mood). Returns false without changing anything when the limit of
     * 6 pets per rolling 3 hours is reached.
     */
    suspend fun petCat(): Boolean

    /** Adds (or removes, for negative amounts) play tokens, floored at 0. */
    suspend fun addPlayTokens(delta: Int)

    /** Spends one play token atomically. Returns false if none is left. */
    suspend fun spendPlayToken(): Boolean

    /**
     * Puts [cosmeticId] into the [category] slot, or clears the hat slot when [cosmeticId] is null.
     * A null scene is ignored because a scene is always set.
     */
    suspend fun setEquipped(category: CosmeticCategory, cosmeticId: String?)
}
