package com.mert.paticat.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EconomyConfigTest {

    @Test
    fun `gold economy limits are sane`() {
        assertTrue(EconomyConfig.MAX_GOLD > 0)
        assertTrue(EconomyConfig.DAILY_GOLD_AD_LIMIT in 1..10)
        assertTrue(EconomyConfig.GOLD_PER_AD > 0)
        assertTrue(EconomyConfig.MAX_INVENTORY_PER_ITEM > 0)
    }

    @Test
    fun `shop foods are priced in ascending order`() {
        val prices = ShopItem.ALL.map { it.price }

        assertEquals(prices.sorted(), prices)
    }

    @Test
    fun `unknown stored economy source maps to UNKNOWN`() {
        assertEquals(EconomySource.AD_REWARD, EconomySource.fromStored("AD_REWARD"))
        assertEquals(EconomySource.UNKNOWN, EconomySource.fromStored("MISSION_REWARD"))
    }
}
