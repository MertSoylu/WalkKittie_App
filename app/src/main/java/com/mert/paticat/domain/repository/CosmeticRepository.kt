package com.mert.paticat.domain.repository

import com.mert.paticat.domain.model.CosmeticCategory
import kotlinx.coroutines.flow.Flow

/**
 * Cosmetic purchases (coins) and equipping into the cat's hat, collar and scene slots.
 */
interface CosmeticRepository {
    /** Ids of owned cosmetics: unlocked ones plus the default-owned ones. */
    fun observeOwned(): Flow<Set<String>>

    /**
     * Buys a cosmetic with coins. Returns false if the id is unknown, already owned,
     * or the balance is short.
     */
    suspend fun buy(id: String): Boolean

    /**
     * Puts an owned cosmetic into its slot, replacing what was there. Returns false if it is not owned.
     */
    suspend fun equip(id: String): Boolean

    /**
     * Clears the hat or collar slot. Scenes cannot be unequipped; returns false for [CosmeticCategory.SCENE].
     */
    suspend fun unequip(category: CosmeticCategory): Boolean
}
