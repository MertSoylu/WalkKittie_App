package com.mert.paticat.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BondAndAlbumTest {

    @Test
    fun `bond tiers progress with lifetime steps or active days`() {
        assertEquals(BondTier.NEW_FRIEND, BondTier.forProgress(0L, 0))
        assertEquals(BondTier.WALK_BUDDY, BondTier.forProgress(15_000L, 1))
        assertEquals(BondTier.WALK_BUDDY, BondTier.forProgress(2_000L, 3))
        assertEquals(BondTier.CLOSE_COMPANION, BondTier.forProgress(75_000L, 5))
        assertEquals(BondTier.SOUL_MATE, BondTier.forProgress(250_000L, 10))
    }

    @Test
    fun `sticker catalog unlocks milestones accurately`() {
        val unlocked = StickerCatalog.evaluateEligible(
            totalSteps = 70_000L, // ~52.5 km
            bestDaySteps = 10_500,
            longestStreak = 7,
            walkCount = 2,
            discoveredFishCount = 6
        )

        assertTrue(StickerCatalog.FIRST_STEPS.id in unlocked)
        assertTrue(StickerCatalog.FIRST_WALK.id in unlocked)
        assertTrue(StickerCatalog.TEN_K_DAY.id in unlocked)
        assertTrue(StickerCatalog.STREAK_7.id in unlocked)
        assertTrue(StickerCatalog.KM_50.id in unlocked)
        assertTrue(StickerCatalog.FISH_6.id in unlocked)
        assertTrue(StickerCatalog.STREAK_30.id !in unlocked)
        assertTrue(StickerCatalog.FISH_12.id !in unlocked)
        assertTrue(StickerCatalog.WALKS_25.id !in unlocked)
        assertTrue(StickerCatalog.KM_200.id !in unlocked)
    }

    @Test
    fun `long run milestones unlock at their thresholds`() {
        val below = StickerCatalog.evaluateEligible(
            totalSteps = 266_000L, // 199.5 km
            bestDaySteps = 19_999,
            longestStreak = 99,
            walkCount = 24,
            discoveredFishCount = 0
        )
        assertTrue(below.none { it in LONG_RUN_IDS })

        val reached = StickerCatalog.evaluateEligible(
            totalSteps = 667_000L, // 500.25 km
            bestDaySteps = 20_000,
            longestStreak = 100,
            walkCount = 100,
            discoveredFishCount = 0
        )
        assertTrue(reached.containsAll(LONG_RUN_IDS))
    }

    @Test
    fun `sticker ids are unique`() {
        val ids = StickerCatalog.ALL.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `daily mini goal rotates deterministically across consecutive days`() {
        val start = LocalDate.of(2026, 6, 1)
        val goals = (0L until 4L).map { DailyMiniGoalType.forDate(start.plusDays(it)) }.toSet()
        assertEquals(DailyMiniGoalType.entries.size, goals.size)
    }

    private companion object {
        val LONG_RUN_IDS = listOf(
            StickerCatalog.WALKS_25, StickerCatalog.TWENTY_K_DAY, StickerCatalog.KM_200,
            StickerCatalog.WALKS_100, StickerCatalog.STREAK_100, StickerCatalog.KM_500
        ).map { it.id }
    }
}
