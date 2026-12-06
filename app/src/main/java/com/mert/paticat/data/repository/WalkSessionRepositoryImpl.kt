package com.mert.paticat.data.repository

import com.mert.paticat.data.local.dao.WalkSessionDao
import com.mert.paticat.data.local.toDomain
import com.mert.paticat.data.local.toEntity
import com.mert.paticat.domain.model.WalkSession
import com.mert.paticat.domain.repository.WalkSessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WalkSessionRepositoryImpl @Inject constructor(
    private val walkSessionDao: WalkSessionDao
) : WalkSessionRepository {

    override suspend fun insert(session: WalkSession): Long =
        walkSessionDao.insert(session.toEntity())

    override suspend fun recent(limit: Int): List<WalkSession> =
        walkSessionDao.recent(limit).map { it.toDomain() }

    override fun observeRecent(limit: Int): Flow<List<WalkSession>> =
        walkSessionDao.observeRecent(limit).map { rows -> rows.map { it.toDomain() } }

    override fun observeCount(): Flow<Int> = walkSessionDao.observeCount()

    override suspend fun delete(id: Long) = walkSessionDao.deleteById(id)
}
