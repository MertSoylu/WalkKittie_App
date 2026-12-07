package com.mert.paticat.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EconomyConfigTest {

    @Test
    fun `gold economy limits are sane`() {
        assertTrue(EconomyConfig.MAX_GOLD > 0)
        assertTrue(EconomyConfig.MAX_INVENTORY_PER_ITEM > 0)
    }

    @Test
    fun `shop foods are priced in ascending order`() {
        val prices = ShopItem.ALL.map { it.price }

        assertEquals(prices.sorted(), prices)
    }

    @Test
    fun `a bought token loses gold on average when the catch is sold`() {
        assertTrue(EconomyConfig.PLAY_TOKEN_PRICE > FishCatalog.expectedSaleValue())
    }

    @Test
    fun `no activity pays more per day than reaching the step goal`() {
        listOf(
            EconomyConfig.TRAIL_DAILY_GOLD,
            EconomyConfig.FIREFLY_DAILY_GOLD_CAP,
            EconomyConfig.PURR_DAILY_GOLD_CAP
        ).forEach { cap -> assertTrue(cap < EconomyConfig.DAILY_GOAL_GOLD_REWARD) }
    }

    @Test
    fun `cosmetics last weeks but the first hat comes within days`() {
        // Gold a default-goal walker earns from steps and the goal alone.
        val dailyWalkingGold = DEFAULT_GOAL / EconomyConfig.STEPS_PER_COIN + EconomyConfig.DAILY_GOAL_GOLD_REWARD
        val cheapestHat = CosmeticCatalog.ALL.filter { it.category == CosmeticCategory.HAT }.minOf { it.price }
        val everything = CosmeticCatalog.ALL.sumOf { it.price }

        assertTrue(cheapestHat <= dailyWalkingGold * 2)
        assertTrue(everything / dailyWalkingGold in 30..60)
    }

    @Test
    fun `unknown stored economy source maps to UNKNOWN`() {
        assertEquals(EconomySource.AD_REWARD, EconomySource.fromStored("AD_REWARD"))
        assertEquals(EconomySource.UNKNOWN, EconomySource.fromStored("MISSION_REWARD"))
    }

    private companion object {
        const val DEFAULT_GOAL = 8_000
    }
}
