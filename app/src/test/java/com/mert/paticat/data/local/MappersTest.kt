package com.mert.paticat.data.local

import com.mert.paticat.data.local.entity.DailyStatsEntity
import com.mert.paticat.domain.model.Cat
import org.junit.Assert.assertEquals
import org.junit.Test

class MappersTest {

    @Test
    fun `daily stats mapper preserves stored distance`() {
        val domain = DailyStatsEntity(
            date = "2026-04-29",
            steps = 1234,
            distanceKm = 1.23
        ).toDomain()

        assertEquals(1.23, domain.distanceKm, 0.001)
    }

    @Test
    fun `cat round trip keeps every field`() {
        val cat = Cat(
            id = 1L,
            name = "Pamuk",
            hunger = 42,
            mood = 77,
            coins = 1234,
            lastUpdated = 111L,
            lastInteractionTime = 222L
        )

        assertEquals(cat, cat.toEntity().toDomain())
    }
}
