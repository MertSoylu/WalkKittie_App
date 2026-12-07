package com.mert.paticat.data.repository

import com.mert.paticat.data.local.dao.InventoryDao
import com.mert.paticat.data.local.entity.InventoryEntity
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.model.ShopItem
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.ShopRepository
import com.mert.paticat.domain.repository.TokenPurchaseResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of ShopRepository.
 * Buys food with gold and feeds the cat from the pantry.
 */
@Singleton
class ShopRepositoryImpl @Inject constructor(
    private val inventoryDao: InventoryDao,
    private val catRepository: CatRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ShopRepository {

    /** Serializes buy/feed so stock and gold checks cannot race each other. */
    private val shopMutex = Mutex()

    override fun getInventory(): Flow<Map<ShopItem, Int>> {
        return inventoryDao.getAll().map { entities ->
            entities.mapNotNull { entity ->
                val item = ShopItem.getById(entity.foodItemId)
                if (item != null && entity.quantity > 0) item to entity.quantity else null
            }.toMap()
        }
    }

    override suspend fun buyFood(item: ShopItem): Boolean = shopMutex.withLock {
        val cat = catRepository.getCatOnce()
        if (cat.coins < item.price) return@withLock false

        val currentQty = inventoryDao.getItem(item.id)?.quantity ?: 0
        if (currentQty >= EconomyConfig.MAX_INVENTORY_PER_ITEM) return@withLock false

        catRepository.addCoins(-item.price, EconomySource.SHOP_PURCHASE, item.id)
        inventoryDao.upsert(InventoryEntity(foodItemId = item.id, quantity = currentQty + 1))
        true
    }

    override suspend fun feedCatWithItem(item: ShopItem): Boolean = shopMutex.withLock {
        val owned = inventoryDao.getItem(item.id)?.quantity ?: 0
        if (owned <= 0) return@withLock false

        val cat = catRepository.getCatOnce()
        if (cat.hunger >= 100) return@withLock false

        inventoryDao.decreaseQuantity(item.id)
        catRepository.addHungerAndMood(item.hungerRestore, item.moodBoost)
        true
    }

    override fun tokensBoughtToday(): Flow<Int> = userPreferencesRepository.tokensBoughtToday

    override suspend fun buyPlayToken(): TokenPurchaseResult = shopMutex.withLock {
        if (catRepository.getCatOnce().coins < EconomyConfig.PLAY_TOKEN_PRICE) {
            return@withLock TokenPurchaseResult.NOT_ENOUGH_GOLD
        }
        val today = LocalDate.now()
        if (!userPreferencesRepository.claimTokenPurchase(today, EconomyConfig.PLAY_TOKEN_DAILY_LIMIT)) {
            return@withLock TokenPurchaseResult.DAILY_LIMIT
        }
        // Re-check after the reservation: gold may have been spent elsewhere in the meantime.
        if (catRepository.getCatOnce().coins < EconomyConfig.PLAY_TOKEN_PRICE) {
            userPreferencesRepository.releaseTokenPurchase(today)
            return@withLock TokenPurchaseResult.NOT_ENOUGH_GOLD
        }
        catRepository.addCoins(-EconomyConfig.PLAY_TOKEN_PRICE, EconomySource.TOKEN_PURCHASE, "play_token")
        catRepository.addPlayTokens(1)
        TokenPurchaseResult.BOUGHT
    }
}
