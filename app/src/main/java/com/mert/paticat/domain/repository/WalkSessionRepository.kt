package com.mert.paticat.domain.repository

import com.mert.paticat.domain.model.WalkSession
import kotlinx.coroutines.flow.Flow

/**
 * Persisted walk history.
 */
interface WalkSessionRepository {
    /** Stores a finished walk and returns its row id. */
    suspend fun insert(session: WalkSession): Long

    /** Most recent walks first, at most [limit]. */
    suspend fun recent(limit: Int): List<WalkSession>

    /** Live version of [recent]. */
    fun observeRecent(limit: Int): Flow<List<WalkSession>>

    /** Live total number of recorded walks. */
    fun observeCount(): Flow<Int>

    /** Deletes a recorded walk by row id. */
    suspend fun delete(id: Long)
}
