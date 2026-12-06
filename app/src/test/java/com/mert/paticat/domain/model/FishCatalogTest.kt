package com.mert.paticat.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class FishCatalogTest {

    @Test
    fun `catalog has twelve unique species with valid rarities`() {
        assertEquals(12, FishCatalog.ALL.size)
        assertEquals(12, FishCatalog.ALL.map { it.id }.toSet().size)
        assertTrue(FishCatalog.ALL.all { it.rarity in 1..3 && it.coinValue > 0 && it.hunger > 0 })
    }

    @Test
    fun `byId finds known species and rejects unknown ids`() {
        assertNotNull(FishCatalog.byId("fish_koi"))
        assertNull(FishCatalog.byId("fish_unknown"))
    }

    @Test
    fun `roll distribution follows 60 30 10 rarity weights`() {
        val random = Random(1234L)
        val draws = 100_000
        val counts = IntArray(4)
        repeat(draws) { counts[FishCatalog.roll(random).rarity] += 1 }

        assertWithinPercent(counts[1], draws, 60.0)
        assertWithinPercent(counts[2], draws, 30.0)
        assertWithinPercent(counts[3], draws, 10.0)
    }

    private fun assertWithinPercent(count: Int, total: Int, expectedPercent: Double) {
        val actualPercent = count * 100.0 / total
        assertTrue(
            "expected about $expectedPercent%, was $actualPercent%",
            kotlin.math.abs(actualPercent - expectedPercent) < 1.0
        )
    }
}
