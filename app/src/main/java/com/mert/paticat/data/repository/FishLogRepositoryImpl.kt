package com.mert.paticat.data.repository

import com.mert.paticat.data.local.dao.UnlockedItemDao
import com.mert.paticat.data.local.entity.UnlockedItemEntity
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.model.FishCatalog
import com.mert.paticat.domain.model.FishSpecies
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.FishLogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fish log stored as unlocked_items rows (category FISH, count = fish held).
 */
@Singleton
class FishLogRepositoryImpl @Inject constructor(
    private val unlockedItemDao: UnlockedItemDao,
    private val catRepository: CatRepository
) : FishLogRepository {

    /** Serializes count changes so sell/feed cannot both spend the last fish. */
    private val mutex = Mutex()

    override fun observeFishLog(): Flow<Map<String, Int>> =
        unlockedItemDao.observeByCategory(CATEGORY_FISH).map { rows ->
            rows
                .filter { FishCatalog.byId(it.itemId) != null }
                .associate { it.itemId to it.count }
        }

    override suspend fun keepFish(id: String) {
        if (FishCatalog.byId(id) == null) return
        mutex.withLock {
            val inserted = unlockedItemDao.insertIfAbsent(
                UnlockedItemEntity(
                    itemId = id,
                    category = CATEGORY_FISH,
                    unlockedAt = System.currentTimeMillis(),
                    count = 1
                )
            )
            if (inserted == -1L) unlockedItemDao.addCount(id, 1)
        }
    }

    override suspend fun sellFish(id: String): Boolean = mutex.withLock {
        val species = FishCatalog.byId(id) ?: return@withLock false
        if (unlockedItemDao.decrementCount(id) == 0) return@withLock false
        catRepository.addCoins(species.coinValue, EconomySource.FISH_SALE, id)
        true
    }

    override suspend fun feedFish(fish: FishSpecies): Boolean = mutex.withLock {
        val species = FishCatalog.byId(fish.id) ?: return@withLock false
        if (catRepository.getCatOnce().hunger >= MAX_HUNGER) return@withLock false
        if (unlockedItemDao.decrementCount(species.id) == 0) return@withLock false
        catRepository.addHungerAndMood(species.hunger, FEED_MOOD_BOOST)
        true
    }

    companion object {
        private const val CATEGORY_FISH = "FISH"
        private const val MAX_HUNGER = 100
        private const val FEED_MOOD_BOOST = 3
    }
}
