package com.mert.paticat.data.repository

import com.mert.paticat.data.local.dao.UnlockedItemDao
import com.mert.paticat.data.local.entity.UnlockedItemEntity
import com.mert.paticat.domain.model.CosmeticCatalog
import com.mert.paticat.domain.model.CosmeticCategory
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.CosmeticRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cosmetic ownership (unlocked_items) and equipping (cat_state slots).
 */
@Singleton
class CosmeticRepositoryImpl @Inject constructor(
    private val unlockedItemDao: UnlockedItemDao,
    private val catRepository: CatRepository
) : CosmeticRepository {

    /** Serializes buy so the ownership check and the gold deduction cannot interleave. */
    private val buyMutex = Mutex()

    override fun observeOwned(): Flow<Set<String>> = unlockedItemDao.observeAll().map { rows ->
        val unlocked = rows
            .map { it.itemId }
            .filter { CosmeticCatalog.byId(it) != null }
        (unlocked + CosmeticCatalog.DEFAULT_OWNED_IDS).toSet()
    }

    override suspend fun buy(id: String): Boolean = buyMutex.withLock {
        val cosmetic = CosmeticCatalog.byId(id) ?: return@withLock false
        if (isOwned(id)) return@withLock false
        if (!catRepository.spendCoins(cosmetic.price, EconomySource.COSMETIC_PURCHASE, id)) {
            return@withLock false
        }
        try {
            unlockedItemDao.insertIfAbsent(
                UnlockedItemEntity(
                    itemId = id,
                    category = cosmetic.category.name,
                    unlockedAt = System.currentTimeMillis(),
                    count = 1
                )
            )
        } catch (e: Throwable) {
            catRepository.addCoins(cosmetic.price, EconomySource.COSMETIC_PURCHASE, "refund:$id")
            throw e
        }
        true
    }

    override suspend fun equip(id: String): Boolean {
        val cosmetic = CosmeticCatalog.byId(id) ?: return false
        if (!isOwned(id)) return false
        catRepository.setEquipped(cosmetic.category, id)
        return true
    }

    override suspend fun unequip(category: CosmeticCategory): Boolean {
        if (category == CosmeticCategory.SCENE) return false
        catRepository.setEquipped(category, null)
        return true
    }

    private suspend fun isOwned(id: String): Boolean =
        id in CosmeticCatalog.DEFAULT_OWNED_IDS || unlockedItemDao.getItem(id) != null
}
