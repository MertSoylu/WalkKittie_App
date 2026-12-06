package com.mert.paticat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StepBaselineCalculatorTest {

    private val day1 = "2026-03-01"
    private val day2 = "2026-03-02"

    private fun state(
        date: String = day1,
        offset: Long = 0L,
        lastReading: Long,
        elapsedMs: Long = 1_000_000L,
        rewarded: Long = 0L
    ) = StepBaseline(date, offset, lastReading, elapsedMs, rewarded)

    // ---- Baseline: first run, same day ----

    @Test
    fun `first reading starts the day from the seeded database total`() {
        val result = StepBaselineCalculator.advance(
            previous = null, today = day1, reading = 5_000L, elapsedMs = 10_000L, seedSteps = 300L
        )

        assertEquals(300L, result.state.steps)
        assertNull(result.closedDay)
        assertFalse(result.rebooted)
    }

    @Test
    fun `later readings on the same boot add only the sensor delta`() {
        val first = StepBaselineCalculator.advance(null, day1, reading = 5_000L, elapsedMs = 10_000L, seedSteps = 300L)
        val second = StepBaselineCalculator.advance(first.state, day1, reading = 5_100L, elapsedMs = 20_000L)

        assertEquals(400L, second.state.steps)
        assertFalse(second.rebooted)
    }

    // ---- Reboot ----

    @Test
    fun `reboot detected by counter reset keeps the steps known before it`() {
        val previous = state(lastReading = 5_000L, elapsedMs = 1_000_000L)

        val result = StepBaselineCalculator.advance(previous, day1, reading = 200L, elapsedMs = 50_000L)

        assertTrue(result.rebooted)
        assertEquals(5_200L, result.state.steps)
    }

    @Test
    fun `reboot detected by elapsed time works even when the counter already passed the old value`() {
        // The counter climbed past 300 again after the reboot, so only the elapsed clock reveals it
        val previous = state(lastReading = 300L, elapsedMs = 2_000_000L)

        val result = StepBaselineCalculator.advance(previous, day1, reading = 400L, elapsedMs = 60_000L)

        assertTrue(result.rebooted)
        assertEquals(700L, result.state.steps)
    }

    @Test
    fun `a counter that kept counting through a reboot is continued, not added on top`() {
        // 45 s after boot the sensor reports 12_400: impossible to walk since boot, so the hub kept counting
        val previous = state(offset = -12_000L, lastReading = 12_000L, elapsedMs = 9_000_000L)

        val result = StepBaselineCalculator.advance(previous, day1, reading = 12_400L, elapsedMs = 45_000L)

        assertFalse(result.rebooted)
        assertEquals(400L, result.state.steps)
    }

    @Test
    fun `a second reboot keeps accumulating on top of the first offset`() {
        val previous = state(offset = 5_000L, lastReading = 200L, elapsedMs = 50_000L)

        val result = StepBaselineCalculator.advance(previous, day1, reading = 150L, elapsedMs = 10_000L)

        assertTrue(result.rebooted)
        assertEquals(5_350L, result.state.steps)
    }

    @Test
    fun `detector mode never treats a lower or earlier elapsed value as a reboot`() {
        val previous = state(lastReading = 300L, elapsedMs = 2_000_000L)

        val result = StepBaselineCalculator.advance(
            previous, day1, reading = 310L, elapsedMs = 60_000L, counterResetsOnReboot = false
        )

        assertFalse(result.rebooted)
        assertEquals(310L, result.state.steps)
    }

    @Test
    fun `detector first run starts from the seed with the detected steps added on top`() {
        val result = StepBaselineCalculator.advance(
            previous = null,
            today = day1,
            reading = 3L,
            elapsedMs = 0L,
            seedSteps = 1_000L,
            baselineReading = 0L,
            counterResetsOnReboot = false
        )

        assertEquals(1_003L, result.state.steps)
    }

    // ---- Midnight rollover ----

    @Test
    fun `midnight closes the previous day at its last known total and credits the delta to the new day`() {
        val previous = state(date = day1, lastReading = 1_000L, rewarded = 750L)

        val result = StepBaselineCalculator.advance(previous, day2, reading = 1_100L, elapsedMs = 1_100_000L)

        assertEquals(ClosedDay(day1, steps = 1_000L, rewardedSteps = 750L), result.closedDay)
        assertEquals(day2, result.state.date)
        assertEquals(100L, result.state.steps)
        assertEquals(0L, result.state.rewardedSteps)
        assertFalse(result.rebooted)
    }

    @Test
    fun `midnight combined with a reboot starts the new day from the counter`() {
        val previous = state(date = day1, lastReading = 1_000L)

        val result = StepBaselineCalculator.advance(previous, day2, reading = 50L, elapsedMs = 500L)

        assertTrue(result.rebooted)
        assertEquals(ClosedDay(day1, steps = 1_000L, rewardedSteps = 0L), result.closedDay)
        assertEquals(50L, result.state.steps)
    }

    @Test
    fun `clock set backwards keeps the active day instead of moving stats`() {
        val previous = state(date = day2, lastReading = 1_000L)

        val result = StepBaselineCalculator.advance(previous, day1, reading = 1_100L, elapsedMs = 1_100_000L)

        assertNull(result.closedDay)
        assertEquals(day2, result.state.date)
        assertEquals(1_100L, result.state.steps)
    }

    @Test
    fun `seeded gold cursor is capped at the seeded steps`() {
        val result = StepBaselineCalculator.advance(
            previous = null,
            today = day1,
            reading = 1_000L,
            elapsedMs = 0L,
            seedSteps = 1_000L,
            initialRewardedSteps = 600L
        )

        assertEquals(600L, result.state.rewardedSteps)
    }

    // ---- Full scenario: no step is counted twice and none is lost ----

    @Test
    fun `reboot and midnight across a day keep every known step exactly once`() {
        var s = StepBaselineCalculator.advance(null, day1, reading = 0L, elapsedMs = 0L).state
        s = StepBaselineCalculator.advance(s, day1, reading = 500L, elapsedMs = 1_000L).state
        s = StepBaselineCalculator.advance(s, day1, reading = 800L, elapsedMs = 2_000L).state
        // Reboot: counter restarts; the 100 steps after it are real
        val afterReboot = StepBaselineCalculator.advance(s, day1, reading = 100L, elapsedMs = 500L)
        assertTrue(afterReboot.rebooted)
        s = afterReboot.state
        s = StepBaselineCalculator.advance(s, day1, reading = 300L, elapsedMs = 1_500L).state
        assertEquals(1_100L, s.steps)

        // Midnight
        val nextDay = StepBaselineCalculator.advance(s, day2, reading = 350L, elapsedMs = 2_000_000L)

        assertEquals(ClosedDay(day1, steps = 1_100L, rewardedSteps = 0L), nextDay.closedDay)
        assertEquals(50L, nextDay.state.steps)
    }

    // ---- Gold ----

    @Test
    fun `one coin per 150 steps and the remainder carries over`() {
        val grant = StepBaselineCalculator.rewardsFor(steps = 250L, rewardedSteps = 0L)

        assertEquals(1, grant.coins)
        assertEquals(150L, grant.rewardedSteps)
    }

    @Test
    fun `no coin below the threshold leaves the cursor untouched`() {
        val grant = StepBaselineCalculator.rewardsFor(steps = 299L, rewardedSteps = 150L)

        assertEquals(0, grant.coins)
        assertEquals(150L, grant.rewardedSteps)
    }

    @Test
    fun `applying the same total twice never pays twice`() {
        val first = StepBaselineCalculator.rewardsFor(steps = 300L, rewardedSteps = 0L)
        val second = StepBaselineCalculator.rewardsFor(steps = 300L, rewardedSteps = first.rewardedSteps)

        assertEquals(2, first.coins)
        assertEquals(0, second.coins)
    }

    @Test
    fun `a cursor ahead of the total never pays and never moves backwards`() {
        val grant = StepBaselineCalculator.rewardsFor(steps = 100L, rewardedSteps = 150L)

        assertEquals(0, grant.coins)
        assertEquals(150L, grant.rewardedSteps)
    }

    // ---- Daily metrics ----

    @Test
    fun `calories use 0_04 kcal per step`() {
        assertEquals(40, StepBaselineCalculator.caloriesFor(steps = 1_000))
    }

    @Test
    fun `distance uses the 0_762 m stride`() {
        assertEquals(0.762, StepBaselineCalculator.distanceKmFor(steps = 1_000), 1e-9)
    }

    @Test
    fun `active minutes are estimated at 100 steps per minute`() {
        assertEquals(10, StepBaselineCalculator.activeMinutesFor(steps = 1_000))
        assertEquals(0, StepBaselineCalculator.activeMinutesFor(steps = 99))
    }
}
