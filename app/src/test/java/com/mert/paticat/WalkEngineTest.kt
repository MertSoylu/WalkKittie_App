package com.mert.paticat

import com.mert.paticat.ui.screens.walk.TempoTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkEngineTest {

    @Test
    fun `tier bands follow the cadence thresholds`() {
        assertEquals(TempoTier.EASY, WalkTempo.tierFor(0))
        assertEquals(TempoTier.EASY, WalkTempo.tierFor(94))
        assertEquals(TempoTier.BRISK, WalkTempo.tierFor(95))
        assertEquals(TempoTier.BRISK, WalkTempo.tierFor(124))
        assertEquals(TempoTier.FAST, WalkTempo.tierFor(125))
        assertEquals(TempoTier.FAST, WalkTempo.tierFor(215))
        assertEquals(TempoTier.CAPPED, WalkTempo.tierFor(216))
    }

    @Test
    fun `cadence is the steps of the last 20 seconds times three`() {
        val window = CadenceWindow()
        window.add(atMs = 0L, steps = 10)
        window.add(atMs = 10_000L, steps = 5)

        assertEquals(45, window.cadence(nowMs = 10_000L))
        // The batch at t=0 is exactly 20 s old now, so it leaves the window
        assertEquals(15, window.cadence(nowMs = 20_000L))
    }

    @Test
    fun `coins accrue per step at the tier multiplier and carry the fraction`() {
        val partial = WalkTempo.accrue(remainder = 0L, steps = 149, tier = TempoTier.EASY)
        assertEquals(CoinStep(coins = 0, remainder = 1_490L), partial)

        val completed = WalkTempo.accrue(partial.remainder, steps = 1, tier = TempoTier.EASY)
        assertEquals(CoinStep(coins = 1, remainder = 0L), completed)

        assertEquals(1, WalkTempo.accrue(0L, steps = 75, tier = TempoTier.FAST).coins)
        assertEquals(1, WalkTempo.accrue(0L, steps = 100, tier = TempoTier.BRISK).coins)
        assertEquals(0, WalkTempo.accrue(0L, steps = 100, tier = TempoTier.CAPPED).coins)
    }

    @Test
    fun `tokens need 500 steps and a bonus after five fast minutes`() {
        assertEquals(0, WalkTempo.tokensFor(steps = 499, fastMs = 600_000L))
        assertEquals(1, WalkTempo.tokensFor(steps = 500, fastMs = 0L))
        assertEquals(1, WalkTempo.tokensFor(steps = 800, fastMs = 299_999L))
        assertEquals(2, WalkTempo.tokensFor(steps = 800, fastMs = 300_000L))
    }

    @Test
    fun `steps are ignored while paused`() {
        val walk = WalkEngine(startTimeMs = 0L, targetMin = null, nowMs = 0L)
        walk.pause(nowMs = 1_000L)

        assertFalse(walk.addSteps(50, nowMs = 2_000L))
        assertEquals(0, walk.counters.steps)
        assertEquals(0, walk.counters.coins)
    }

    @Test
    fun `paused time is not counted as walking time`() {
        val walk = WalkEngine(startTimeMs = 0L, targetMin = null, nowMs = 0L)
        walk.tick(nowMs = 5_000L)
        walk.tick(nowMs = 10_000L)
        walk.pause(nowMs = 10_000L)
        walk.tick(nowMs = 70_000L)
        walk.resume(nowMs = 70_000L)
        walk.tick(nowMs = 75_000L)

        assertEquals(15_000L, walk.counters.activeMs)
    }

    @Test
    fun `a delayed tick counts at most the maximum gap`() {
        val walk = WalkEngine(startTimeMs = 0L, targetMin = null, nowMs = 0L)
        walk.tick(nowMs = 60_000L)

        assertEquals(WalkTempo.MAX_TICK_GAP_MS, walk.counters.activeMs)
    }

    @Test
    fun `steady fast walking accumulates fast time and coins`() {
        val walk = WalkEngine(startTimeMs = 0L, targetMin = null, nowMs = 0L)
        // One step every 400 ms, which is 150 steps per minute, for 60 seconds
        for (i in 1..150) {
            walk.addSteps(1, nowMs = i * 400L)
        }

        assertEquals(150, walk.counters.steps)
        assertEquals(60_000L, walk.counters.activeMs)
        assertTrue("fast time was ${walk.counters.fastMs}", walk.counters.fastMs > 30_000L)
        assertTrue(walk.counters.coins >= 1)
    }

    @Test
    fun `goal is met only once the active time reaches the target`() {
        val short = WalkEngine(startTimeMs = 0L, targetMin = 1, nowMs = 0L)
        for (s in 1..30) short.tick(nowMs = s * 1_000L)
        assertFalse(short.summary(nowMs = 30_000L).goalMet)

        val full = WalkEngine(startTimeMs = 0L, targetMin = 1, nowMs = 0L)
        for (s in 1..60) full.tick(nowMs = s * 1_000L)
        assertTrue(full.summary(nowMs = 60_000L).goalMet)
    }

    @Test
    fun `summary pays tokens for a walk of at least 500 steps`() {
        val walk = WalkEngine(startTimeMs = 0L, targetMin = null, nowMs = 0L)
        walk.addSteps(500, nowMs = 1_000L)
        val summary = walk.summary(nowMs = 1_000L)

        assertEquals(500, summary.steps)
        assertEquals(1, summary.tokensEarned)
        assertTrue(summary.goalMet)
        assertFalse(summary.hadTarget)
    }

    @Test
    fun `summary marks hadTarget only for timed walks`() {
        val timed = WalkEngine(startTimeMs = 0L, targetMin = 15, nowMs = 0L)
        val free = WalkEngine(startTimeMs = 0L, targetMin = null, nowMs = 0L)

        assertTrue(timed.summary(nowMs = 10_000L).hadTarget)
        assertFalse(free.summary(nowMs = 90_000L).hadTarget)
    }

    @Test
    fun `encoded walk restores its counters and starts paused`() {
        val walk = WalkEngine(startTimeMs = 1_000L, targetMin = 20, nowMs = 1_000L)
        for (i in 1..30) {
            walk.addSteps(1, nowMs = 1_000L + i * 400L)
        }

        val restored = WalkEngine.decode(walk.encode(), nowMs = 99_000L)!!

        assertEquals(walk.counters, restored.counters)
        assertEquals(1_000L, restored.startTimeMs)
        assertEquals(20, restored.targetMin)
        assertTrue(restored.paused)
    }

    @Test
    fun `legacy v1 snapshot with body weight still restores`() {
        val restored = WalkEngine.decode("v1,1000,20,72.5,60000,30000,0,120,12,4", nowMs = 99_000L)!!

        assertEquals(1_000L, restored.startTimeMs)
        assertEquals(20, restored.targetMin)
        assertEquals(WalkCounters(activeMs = 60_000L, briskMs = 30_000L, fastMs = 0L, steps = 120, coins = 12, coinRemainder = 4L), restored.counters)
        assertTrue(restored.paused)
    }

    @Test
    fun `encoded free walk restores without a target`() {
        val walk = WalkEngine(startTimeMs = 5L, targetMin = null, nowMs = 5L)

        assertNull(WalkEngine.decode(walk.encode(), nowMs = 10L)!!.targetMin)
    }

    @Test
    fun `unreadable snapshots are rejected`() {
        assertNull(WalkEngine.decode("garbage", nowMs = 0L))
        assertNull(WalkEngine.decode("v2,1,-1,70.0,0,0,0,0,0,0", nowMs = 0L))
        assertNull(WalkEngine.decode("v1,1,-1,70.0,x,0,0,0,0,0", nowMs = 0L))
    }
}
