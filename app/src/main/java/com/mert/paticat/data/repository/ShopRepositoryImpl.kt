package com.mert.paticat.data.repository

import com.mert.paticat.data.local.dao.InventoryDao
import com.mert.paticat.data.local.entity.InventoryEntity
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.model.ShopItem
import com.mert.paticat.domain.repository.BuyAndFeedResult
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.ShopRepository
import com.mert.paticat.domain.repository.StreakFreezePurchaseResult
import com.mert.paticat.domain.repository.TokenPurchaseResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
        val currentQty = inventoryDao.getItem(item.id)?.quantity ?: 0
        if (currentQty >= EconomyConfig.MAX_INVENTORY_PER_ITEM) return@withLock false

        if (!catRepository.spendCoins(item.price, EconomySource.SHOP_PURCHASE, item.id)) {
            return@withLock false
        }
        try {
            inventoryDao.upsert(InventoryEntity(foodItemId = item.id, quantity = currentQty + 1))
        } catch (e: Throwable) {
            catRepository.addCoins(item.price, EconomySource.SHOP_PURCHASE, "refund:${item.id}")
            throw e
        }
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

    override suspend fun buyAndFeed(item: ShopItem): BuyAndFeedResult = shopMutex.withLock {
        val cat = catRepository.getCatOnce()
        if (cat.hunger >= 100) return@withLock BuyAndFeedResult.ALREADY_FULL

        if (!catRepository.spendCoins(item.price, EconomySource.SHOP_PURCHASE, item.id)) {
            return@withLock BuyAndFeedResult.NOT_ENOUGH_GOLD
        }
        try {
            catRepository.addHungerAndMood(item.hungerRestore, item.moodBoost)
        } catch (e: Throwable) {
            catRepository.addCoins(item.price, EconomySource.SHOP_PURCHASE, "refund:${item.id}")
            throw e
        }
        BuyAndFeedResult.FED
    }

    override fun tokensBoughtToday(): Flow<Int> = userPreferencesRepository.tokensBoughtToday

    override fun tokensBoughtForDate(date: LocalDate): Flow<Int> =
        userPreferencesRepository.tokensBoughtForDate(date)

    override suspend fun buyPlayToken(): TokenPurchaseResult = shopMutex.withLock {
        if (catRepository.getCatOnce().coins < EconomyConfig.PLAY_TOKEN_PRICE) {
            return@withLock TokenPurchaseResult.NOT_ENOUGH_GOLD
        }
        val today = LocalDate.now()
        if (!userPreferencesRepository.claimTokenPurchase(today, EconomyConfig.PLAY_TOKEN_DAILY_LIMIT)) {
            return@withLock TokenPurchaseResult.DAILY_LIMIT
        }
        if (!catRepository.spendCoins(EconomyConfig.PLAY_TOKEN_PRICE, EconomySource.TOKEN_PURCHASE, "play_token")) {
            userPreferencesRepository.releaseTokenPurchase(today)
            return@withLock TokenPurchaseResult.NOT_ENOUGH_GOLD
        }
        try {
            catRepository.addPlayTokens(1)
        } catch (e: Throwable) {
            catRepository.addCoins(EconomyConfig.PLAY_TOKEN_PRICE, EconomySource.TOKEN_PURCHASE, "refund:play_token")
            userPreferencesRepository.releaseTokenPurchase(today)
            throw e
        }
        TokenPurchaseResult.BOUGHT
    }

    override suspend fun buyStreakFreeze(): StreakFreezePurchaseResult = shopMutex.withLock {
        val currentFreezes = userPreferencesRepository.streakFreezeCount.first()
        if (currentFreezes >= UserPreferencesRepository.MAX_STREAK_FREEZES) {
            return@withLock StreakFreezePurchaseResult.MAX_REACHED
        }
        if (catRepository.getCatOnce().coins < EconomyConfig.STREAK_FREEZE_PRICE) {
            return@withLock StreakFreezePurchaseResult.NOT_ENOUGH_GOLD
        }
        if (!userPreferencesRepository.reserveStreakFreeze()) {
            return@withLock StreakFreezePurchaseResult.MAX_REACHED
        }
        if (!catRepository.spendCoins(EconomyConfig.STREAK_FREEZE_PRICE, EconomySource.STREAK_FREEZE_PURCHASE)) {
            userPreferencesRepository.releaseStreakFreeze()
            return@withLock StreakFreezePurchaseResult.NOT_ENOUGH_GOLD
        }
        StreakFreezePurchaseResult.BOUGHT
    }
}
