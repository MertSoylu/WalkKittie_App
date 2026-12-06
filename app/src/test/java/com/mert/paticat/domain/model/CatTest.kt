package com.mert.paticat.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CatTest {

    private val hour = 3_600_000L

    @Test
    fun `decayedAt applies whole hours and keeps the partial hour for later`() {
        val cat = Cat(hunger = 60, mood = 60, lastUpdated = 0L)

        val decayed = cat.decayedAt(2 * hour + hour / 2)

        assertEquals(54, decayed.hunger)           // 60 - 2 * 3
        assertEquals(58, decayed.mood)             // 60 - 2 * 1
        assertEquals(2 * hour, decayed.lastUpdated)
    }

    @Test
    fun `decayedAt drops mood faster once hunger crosses below threshold`() {
        // Hour 1: hunger 26 (>= 25) -> mood -1 (59), hunger -> 23
        // Hour 2: hunger 23 (< 25)  -> mood -3 (56), hunger -> 20
        val decayed = Cat(hunger = 26, mood = 60, lastUpdated = 0L).decayedAt(2 * hour)

        assertEquals(20, decayed.hunger)
        assertEquals(56, decayed.mood)
    }

    @Test
    fun `decayedAt drops mood faster while hungry and clamps at zero`() {
        val decayed = Cat(hunger = 2, mood = 60, lastUpdated = 0L).decayedAt(hour)

        assertEquals(0, decayed.hunger)            // max(0, 2 - 3)
        assertEquals(57, decayed.mood)             // 60 - 3
    }

    @Test
    fun `decayedAt is a no-op within the first hour`() {
        val cat = Cat(lastUpdated = 0L)

        assertSame(cat, cat.decayedAt(hour - 1))
    }

    @Test
    fun `state checks hunger first, then mood`() {
        assertEquals(CatState.HUNGRY, Cat(hunger = 10, mood = 90).state)
        assertEquals(CatState.SAD, Cat(hunger = 60, mood = 20).state)
        assertEquals(CatState.EXCITED, Cat(hunger = 60, mood = 85).state)
        assertEquals(CatState.HAPPY, Cat(hunger = 60, mood = 60).state)
    }
}
