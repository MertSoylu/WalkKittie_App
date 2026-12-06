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
    }

    @Test
    fun `daily mini goal rotates deterministically across consecutive days`() {
        val start = LocalDate.of(2026, 6, 1)
        val goals = (0L until 4L).map { DailyMiniGoalType.forDate(start.plusDays(it)) }.toSet()
        assertEquals(DailyMiniGoalType.entries.size, goals.size)
    }
}
