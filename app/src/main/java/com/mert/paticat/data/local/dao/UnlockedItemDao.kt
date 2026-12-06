package com.mert.paticat.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mert.paticat.data.local.entity.UnlockedItemEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for UnlockedItemEntity (cosmetics and the fish log).
 */
@Dao
interface UnlockedItemDao {

    @Query("SELECT * FROM unlocked_items")
    fun observeAll(): Flow<List<UnlockedItemEntity>>

    @Query("SELECT * FROM unlocked_items WHERE itemId = :itemId")
    suspend fun getItem(itemId: String): UnlockedItemEntity?

    @Query("SELECT * FROM unlocked_items WHERE category = :category")
    fun observeByCategory(category: String): Flow<List<UnlockedItemEntity>>

    /** Returns the new row id, or -1 if the item already existed (row left unchanged). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(item: UnlockedItemEntity): Long

    /** Returns the number of rows changed (0 or 1). */
    @Query("UPDATE unlocked_items SET count = count + :delta WHERE itemId = :itemId")
    suspend fun addCount(itemId: String, delta: Int): Int

    /** Decrements only while the count is positive. Returns the number of rows changed (0 or 1). */
    @Query("UPDATE unlocked_items SET count = count - 1 WHERE itemId = :itemId AND count > 0")
    suspend fun decrementCount(itemId: String): Int
}
