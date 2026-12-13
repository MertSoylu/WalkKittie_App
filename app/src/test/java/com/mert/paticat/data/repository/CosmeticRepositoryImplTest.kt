package com.mert.paticat.data.repository

import com.mert.paticat.data.local.dao.UnlockedItemDao
import com.mert.paticat.data.local.entity.UnlockedItemEntity
import com.mert.paticat.domain.model.CosmeticCatalog
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.repository.CatRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class CosmeticRepositoryImplTest {

    private lateinit var unlockedItemDao: UnlockedItemDao
    private lateinit var catRepository: CatRepository
    private lateinit var repository: CosmeticRepositoryImpl

    @Before
    fun setup() {
        unlockedItemDao = mock()
        catRepository = mock()
        repository = CosmeticRepositoryImpl(unlockedItemDao, catRepository)
    }

    @Test
    fun `buy rejects already owned item without spending coins`() = runTest {
        val hat = CosmeticCatalog.HAT_BEANIE
        whenever(unlockedItemDao.getItem(hat.id))
            .thenReturn(UnlockedItemEntity(hat.id, hat.category.name, 0L, 1))

        assertFalse(repository.buy(hat.id))

        verify(catRepository, never()).spendCoins(any(), any(), anyOrNull())
    }

    @Test
    fun `buy returns false without unlocking when atomic spendCoins fails`() = runTest {
        val hat = CosmeticCatalog.HAT_BEANIE
        whenever(unlockedItemDao.getItem(hat.id)).thenReturn(null)
        whenever(catRepository.spendCoins(hat.price, EconomySource.COSMETIC_PURCHASE, hat.id))
            .thenReturn(false)

        assertFalse(repository.buy(hat.id))

        verify(unlockedItemDao, never()).insertIfAbsent(any())
    }

    @Test
    fun `buy refunds gold if unlocking insert fails`() = runTest {
        val hat = CosmeticCatalog.HAT_BEANIE
        whenever(unlockedItemDao.getItem(hat.id)).thenReturn(null)
        whenever(catRepository.spendCoins(hat.price, EconomySource.COSMETIC_PURCHASE, hat.id))
            .thenReturn(true)
        whenever(unlockedItemDao.insertIfAbsent(any())).thenThrow(RuntimeException("db error"))

        val result = runCatching { repository.buy(hat.id) }

        assertTrue(result.isFailure)
        verify(catRepository).addCoins(hat.price, EconomySource.COSMETIC_PURCHASE, "refund:${hat.id}")
    }
}
