package com.mert.paticat.domain.repository

import com.mert.paticat.domain.model.FishSpecies
import kotlinx.coroutines.flow.Flow

/**
 * Fish collection. Every species caught is kept in the log with the number currently held.
 */
interface FishLogRepository {
    /** Species caught so far mapped to how many are held. A species with 0 was caught before and since sold or fed. */
    fun observeFishLog(): Flow<Map<String, Int>>

    /** Keeps one caught fish of species [id]. The first catch of a species unlocks it in the log. */
    suspend fun keepFish(id: String)

    /** Sells one held fish of species [id] for its coin value. Returns false if none is held. */
    suspend fun sellFish(id: String): Boolean

    /**
     * Feeds one held fish: hunger += fish.hunger, mood += 3. Returns false if none is held
     * or the cat is already full.
     */
    suspend fun feedFish(fish: FishSpecies): Boolean
}
