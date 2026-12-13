package com.mert.paticat.data.repository

import com.mert.paticat.data.local.dao.InventoryDao
import com.mert.paticat.data.local.entity.InventoryEntity
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.Cat
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.model.ShopItem
import com.mert.paticat.domain.repository.BuyAndFeedResult
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.StreakFreezePurchaseResult
import com.mert.paticat.domain.repository.TokenPurchaseResult
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class ShopRepositoryImplTest {

    private lateinit var inventoryDao: InventoryDao
    private lateinit var catRepository: CatRepository
    private lateinit var preferencesRepository: UserPreferencesRepository
    private lateinit var repository: ShopRepositoryImpl

    @Before
    fun setup() {
        inventoryDao = mock()
        catRepository = mock()
        preferencesRepository = mock()
        repository = ShopRepositoryImpl(inventoryDao, catRepository, preferencesRepository)
    }

    @Test
    fun `buyFood does not spend coins when pantry slot is full`() = runTest {
        whenever(inventoryDao.getItem(ShopItem.DRY_FOOD.id))
            .thenReturn(InventoryEntity(ShopItem.DRY_FOOD.id, EconomyConfig.MAX_INVENTORY_PER_ITEM))

        assertFalse(repository.buyFood(ShopItem.DRY_FOOD))

        verify(catRepository, never()).spendCoins(any(), any(), anyOrNull())
    }

    @Test
    fun `buyFood refunds gold if inventory upsert throws`() = runTest {
        whenever(inventoryDao.getItem(ShopItem.DRY_FOOD.id)).thenReturn(null)
        whenever(catRepository.spendCoins(ShopItem.DRY_FOOD.price, EconomySource.SHOP_PURCHASE, ShopItem.DRY_FOOD.id))
            .thenReturn(true)
        whenever(inventoryDao.upsert(any())).thenThrow(RuntimeException("disk full"))

        val result = runCatching { repository.buyFood(ShopItem.DRY_FOOD) }

        assertTrue(result.isFailure)
        verify(catRepository).addCoins(ShopItem.DRY_FOOD.price, EconomySource.SHOP_PURCHASE, "refund:${ShopItem.DRY_FOOD.id}")
    }

    @Test
    fun `buyAndFeed refuses without spending when cat is already full`() = runTest {
        whenever(catRepository.getCatOnce()).thenReturn(Cat(hunger = 100, coins = 200))

        assertEquals(BuyAndFeedResult.ALREADY_FULL, repository.buyAndFeed(ShopItem.TUNA))

        verify(catRepository, never()).spendCoins(any(), any(), anyOrNull())
        verify(catRepository, never()).addHungerAndMood(any(), any())
    }

    @Test
    fun `buyAndFeed spends gold and feeds directly without consuming pantry slots`() = runTest {
        whenever(catRepository.getCatOnce()).thenReturn(Cat(hunger = 40, coins = 100))
        whenever(catRepository.spendCoins(ShopItem.TUNA.price, EconomySource.SHOP_PURCHASE, ShopItem.TUNA.id))
            .thenReturn(true)

        assertEquals(BuyAndFeedResult.FED, repository.buyAndFeed(ShopItem.TUNA))

        verify(catRepository).addHungerAndMood(ShopItem.TUNA.hungerRestore, ShopItem.TUNA.moodBoost)
        verify(inventoryDao, never()).upsert(any())
    }

    @Test
    fun `buyStreakFreeze rolls back reservation if atomic spend fails`() = runTest {
        whenever(preferencesRepository.streakFreezeCount).thenReturn(flowOf(1))
        whenever(catRepository.getCatOnce()).thenReturn(Cat(coins = EconomyConfig.STREAK_FREEZE_PRICE))
        whenever(preferencesRepository.reserveStreakFreeze(any())).thenReturn(true)
        whenever(catRepository.spendCoins(eq(EconomyConfig.STREAK_FREEZE_PRICE), eq(EconomySource.STREAK_FREEZE_PURCHASE), anyOrNull()))
            .thenReturn(false)

        assertEquals(StreakFreezePurchaseResult.NOT_ENOUGH_GOLD, repository.buyStreakFreeze())

        verify(preferencesRepository).releaseStreakFreeze()
    }

    @Test
    fun `buyStreakFreeze returns MAX_REACHED without spending coins when already at limit`() = runTest {
        whenever(preferencesRepository.streakFreezeCount)
            .thenReturn(flowOf(UserPreferencesRepository.MAX_STREAK_FREEZES))

        assertEquals(StreakFreezePurchaseResult.MAX_REACHED, repository.buyStreakFreeze())

        verify(catRepository, never()).spendCoins(any(), any(), anyOrNull())
        verify(preferencesRepository, never()).reserveStreakFreeze(any())
    }

    @Test
    fun `buyPlayToken releases daily reservation if atomic spend fails`() = runTest {
        whenever(catRepository.getCatOnce()).thenReturn(Cat(coins = EconomyConfig.PLAY_TOKEN_PRICE))
        whenever(preferencesRepository.claimTokenPurchase(any(), eq(EconomyConfig.PLAY_TOKEN_DAILY_LIMIT)))
            .thenReturn(true)
        whenever(catRepository.spendCoins(EconomyConfig.PLAY_TOKEN_PRICE, EconomySource.TOKEN_PURCHASE, "play_token"))
            .thenReturn(false)

        assertEquals(TokenPurchaseResult.NOT_ENOUGH_GOLD, repository.buyPlayToken())

        verify(preferencesRepository).releaseTokenPurchase(any())
        verify(catRepository, never()).addPlayTokens(any())
    }
}
