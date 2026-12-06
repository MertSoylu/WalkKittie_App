package com.mert.paticat.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.mert.paticat.data.local.entity.WalkSessionEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for WalkSessionEntity.
 */
@Dao
interface WalkSessionDao {

    @Insert
    suspend fun insert(session: WalkSessionEntity): Long

    @Query("SELECT * FROM walk_sessions ORDER BY startTime DESC, id DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<WalkSessionEntity>

    @Query("SELECT * FROM walk_sessions ORDER BY startTime DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<WalkSessionEntity>>

    @Query("SELECT COUNT(*) FROM walk_sessions")
    fun observeCount(): Flow<Int>

    @Query("DELETE FROM walk_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)
}
