package com.mert.paticat.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mert.paticat.data.local.entity.CatEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for CatEntity. Numeric changes are relative SQL updates with
 * clamping, so concurrent writers (steps, shop, decay) cannot overwrite each other.
 */
@Dao
interface CatDao {

    @Query("SELECT * FROM cat_state WHERE id = 1")
    fun getCat(): Flow<CatEntity?>

    @Query("SELECT * FROM cat_state WHERE id = 1")
    suspend fun getCatOnce(): CatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCat(cat: CatEntity)

    @Update
    suspend fun updateCat(cat: CatEntity)

    @Query("UPDATE cat_state SET coins = :coins WHERE id = 1")
    suspend fun updateCoins(coins: Int)

    @Query("UPDATE cat_state SET mood = MIN(100, MAX(0, mood + :delta)) WHERE id = 1")
    suspend fun addMood(delta: Int)

    @Query("UPDATE cat_state SET hunger = MIN(100, MAX(0, hunger + :hungerDelta)), mood = MIN(100, MAX(0, mood + :moodDelta)) WHERE id = 1")
    suspend fun addHungerAndMood(hungerDelta: Int, moodDelta: Int)

    /** Applies decay only if [expectedLastUpdated] still matches, so the same hours are never applied twice. */
    @Query(
        "UPDATE cat_state SET hunger = MIN(100, MAX(0, hunger - :hungerLoss)), " +
            "mood = MIN(100, MAX(0, mood - :moodLoss)), lastUpdated = :newLastUpdated " +
            "WHERE id = 1 AND lastUpdated = :expectedLastUpdated"
    )
    suspend fun applyDecay(hungerLoss: Int, moodLoss: Int, expectedLastUpdated: Long, newLastUpdated: Long): Int

    @Query("UPDATE cat_state SET lastInteractionTime = :time WHERE id = 1")
    suspend fun updateLastInteractionTime(time: Long)

    @Query("UPDATE cat_state SET playTokens = MAX(0, playTokens + :delta) WHERE id = 1")
    suspend fun addPlayTokens(delta: Int)

    /** Returns the number of rows changed: 1 if a token was spent, 0 if none was left. */
    @Query("UPDATE cat_state SET playTokens = playTokens - 1 WHERE id = 1 AND playTokens > 0")
    suspend fun spendPlayToken(): Int

    @Query("UPDATE cat_state SET equippedHatId = :cosmeticId WHERE id = 1")
    suspend fun setEquippedHat(cosmeticId: String?)

    @Query("UPDATE cat_state SET equippedCollarId = :cosmeticId WHERE id = 1")
    suspend fun setEquippedCollar(cosmeticId: String?)

    @Query("UPDATE cat_state SET equippedSceneId = :cosmeticId WHERE id = 1")
    suspend fun setEquippedScene(cosmeticId: String)
}
