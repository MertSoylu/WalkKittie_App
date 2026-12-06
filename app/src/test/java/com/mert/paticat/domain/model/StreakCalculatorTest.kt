package com.mert.paticat.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class StreakCalculatorTest {

    private val today = LocalDate.of(2026, 6, 10)

    @Test
    fun `morning grace preserves active streak ending yesterday`() {
        val stats = mapOf(
            today.minusDays(2) to DailyStats(today.minusDays(2), steps = 8_500, stepGoal = 8_000),
            today.minusDays(1) to DailyStats(today.minusDays(1), steps = 9_000, stepGoal = 8_000),
            today to DailyStats(today, steps = 200, stepGoal = 8_000)
        )

        assertEquals(2, StreakCalculator.calculate(today, stats, defaultGoal = 8_000))
    }

    @Test
    fun `finishing today increments the streak immediately`() {
        val stats = mapOf(
            today.minusDays(2) to DailyStats(today.minusDays(2), steps = 8_500, stepGoal = 8_000),
            today.minusDays(1) to DailyStats(today.minusDays(1), steps = 9_000, stepGoal = 8_000),
            today to DailyStats(today, steps = 8_100, stepGoal = 8_000)
        )

        assertEquals(3, StreakCalculator.calculate(today, stats, defaultGoal = 8_000))
    }

    @Test
    fun `frozen date bridges a missed day`() {
        val yesterday = today.minusDays(1)
        val stats = mapOf(
            today.minusDays(2) to DailyStats(today.minusDays(2), steps = 8_500, stepGoal = 8_000),
            today to DailyStats(today, steps = 8_200, stepGoal = 8_000)
        )

        assertEquals(
            3,
            StreakCalculator.calculate(today, stats, defaultGoal = 8_000, frozenDates = setOf(yesterday))
        )
    }

    @Test
    fun `autoFreezeCandidate returns yesterday only when an active streak would break`() {
        val stats = mapOf(
            today.minusDays(2) to DailyStats(today.minusDays(2), steps = 8_500, stepGoal = 8_000)
        )

        assertEquals(
            today.minusDays(1),
            StreakCalculator.autoFreezeCandidate(today, stats, 8_000, emptySet(), availableFreezes = 1)
        )
        assertNull(
            StreakCalculator.autoFreezeCandidate(today, stats, 8_000, emptySet(), availableFreezes = 0)
        )
    }

    @Test
    fun `historical stepGoal snapshot protects past wins when user raises goal`() {
        val stats = mapOf(
            today.minusDays(1) to DailyStats(today.minusDays(1), steps = 5_200, stepGoal = 5_000),
            today to DailyStats(today, steps = 10_500, stepGoal = 10_000)
        )

        assertEquals(2, StreakCalculator.calculate(today, stats, defaultGoal = 10_000))
    }
}
