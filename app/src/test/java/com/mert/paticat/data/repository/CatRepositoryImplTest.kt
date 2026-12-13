package com.mert.paticat.data.repository

import com.mert.paticat.data.local.dao.CatDao
import com.mert.paticat.data.local.dao.EconomyEventDao
import com.mert.paticat.data.local.entity.CatEntity
import com.mert.paticat.data.local.entity.EconomyEventEntity
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.EconomySource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.concurrent.TimeUnit

class CatRepositoryImplTest {

    private lateinit var catDao: CatDao
    private lateinit var economyEventDao: EconomyEventDao
    private lateinit var repository: CatRepositoryImpl

    @Before
    fun setup() {
        catDao = mock()
        economyEventDao = mock()
        repository = CatRepositoryImpl(
            catDao = catDao,
            economyEventDao = economyEventDao,
            context = mock()
        )
    }

    @Test
    fun `decreaseHungerOverTime persists the whole hours elapsed`() = runTest {
        val lastUpdated = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(2) - TimeUnit.MINUTES.toMillis(30)
        whenever(catDao.getCatOnce()).thenReturn(CatEntity(hunger = 100, mood = 100, lastUpdated = lastUpdated))
        whenever(catDao.applyDecay(any(), any(), any(), any())).thenReturn(1)

        repository.decreaseHungerOverTime()

        verify(catDao).applyDecay(
            hungerLoss = 6,   // 2 whole hours * 3
            moodLoss = 2,     // 2 whole hours * 1 (cat is not hungry)
            expectedLastUpdated = lastUpdated,
            newLastUpdated = lastUpdated + TimeUnit.HOURS.toMillis(2)
        )
    }

    @Test
    fun `decreaseHungerOverTime writes nothing before a full hour has passed`() = runTest {
        val lastUpdated = System.currentTimeMillis() - TimeUnit.MINUTES.toMillis(30)
        whenever(catDao.getCatOnce()).thenReturn(CatEntity(lastUpdated = lastUpdated))

        repository.decreaseHungerOverTime()

        verify(catDao, never()).applyDecay(any(), any(), any(), any())
    }

    @Test
    fun `addCoins caps the balance at max gold and logs the applied delta`() = runTest {
        whenever(catDao.getCatOnce()).thenReturn(CatEntity(coins = EconomyConfig.MAX_GOLD - 5))

        repository.addCoins(100, EconomySource.STEP_REWARD, "steps")

        verify(catDao).updateCoins(EconomyConfig.MAX_GOLD)
        val captor = argumentCaptor<EconomyEventEntity>()
        verify(economyEventDao).insertEvent(captor.capture())
        assertEquals(5, captor.firstValue.delta)
        assertEquals("STEP_REWARD", captor.firstValue.source)
        assertEquals("steps", captor.firstValue.note)
    }

    @Test
    fun `addCoins never drops the balance below zero`() = runTest {
        whenever(catDao.getCatOnce()).thenReturn(CatEntity(coins = 10))

        repository.addCoins(-50, EconomySource.SHOP_PURCHASE)

        verify(catDao).updateCoins(0)
        val captor = argumentCaptor<EconomyEventEntity>()
        verify(economyEventDao).insertEvent(captor.capture())
        assertEquals(-10, captor.firstValue.delta)
    }

    @Test
    fun `addCoins writes nothing when the balance does not change`() = runTest {
        whenever(catDao.getCatOnce()).thenReturn(CatEntity(coins = 0))

        repository.addCoins(-20, EconomySource.SHOP_PURCHASE)

        verify(catDao, never()).updateCoins(any())
        verify(economyEventDao, never()).insertEvent(any())
    }

    @Test
    fun `spendCoins deducts atomically when affordable and logs negative delta`() = runTest {
        whenever(catDao.getCatOnce()).thenReturn(CatEntity(coins = 50))

        val ok = repository.spendCoins(40, EconomySource.STREAK_FREEZE_PURCHASE, "shield")

        assertTrue(ok)
        verify(catDao).updateCoins(10)
        val captor = argumentCaptor<EconomyEventEntity>()
        verify(economyEventDao).insertEvent(captor.capture())
        assertEquals(-40, captor.firstValue.delta)
        assertEquals(50, captor.firstValue.balanceBefore)
        assertEquals(10, captor.firstValue.balanceAfter)
    }

    @Test
    fun `spendCoins returns false and changes nothing when gold is insufficient or negative`() = runTest {
        whenever(catDao.getCatOnce()).thenReturn(CatEntity(coins = 30))

        assertFalse(repository.spendCoins(40, EconomySource.STREAK_FREEZE_PURCHASE))
        assertFalse(repository.spendCoins(-10, EconomySource.STREAK_FREEZE_PURCHASE))

        verify(catDao, never()).updateCoins(any())
        verify(economyEventDao, never()).insertEvent(any())
    }

    @Test
    fun `addHungerAndMood persists pending decay before adding delta`() = runTest {
        val lastUpdated = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(5)
        whenever(catDao.getCatOnce()).thenReturn(CatEntity(hunger = 100, mood = 100, lastUpdated = lastUpdated))
        whenever(catDao.applyDecay(any(), any(), any(), any())).thenReturn(1)

        repository.addHungerAndMood(hungerDelta = 45, moodDelta = 8)

        val order = inOrder(catDao)
        order.verify(catDao).applyDecay(
            hungerLoss = eq(15),
            moodLoss = eq(5),
            expectedLastUpdated = eq(lastUpdated),
            newLastUpdated = eq(lastUpdated + TimeUnit.HOURS.toMillis(5))
        )
        order.verify(catDao).addHungerAndMood(45, 8)
    }

    @Test
    fun `decreaseHungerOverTime re-anchors lastUpdated when device clock moves backwards`() = runTest {
        val futureUpdated = System.currentTimeMillis() + TimeUnit.HOURS.toMillis(4)
        whenever(catDao.getCatOnce()).thenReturn(CatEntity(hunger = 80, mood = 80, lastUpdated = futureUpdated))
        whenever(catDao.applyDecay(any(), any(), any(), any())).thenReturn(1)

        repository.decreaseHungerOverTime()

        verify(catDao).applyDecay(
            hungerLoss = eq(0),
            moodLoss = eq(0),
            expectedLastUpdated = eq(futureUpdated),
            newLastUpdated = any()
        )
    }

    @Test
    fun `updateCatName uses targeted name update without overwriting full row`() = runTest {
        repository.updateCatName("Tarçın")

        verify(catDao).updateName("Tarçın")
        verify(catDao, never()).updateCat(any())
    }
}
