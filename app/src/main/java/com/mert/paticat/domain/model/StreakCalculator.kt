package com.mert.paticat.domain.model

import java.time.LocalDate

/**
 * Pure domain logic for computing daily step streaks with grace for the current day
 * and optional Streak Freeze (Pati Kalkanı) protection.
 */
object StreakCalculator {

    private const val MAX_LOOKBACK_DAYS = 365L

    /**
     * Counts consecutive goal-met (or frozen) days.
     *
     * If [today] has already met its goal, counting starts at [today].
     * Otherwise, counting starts at yesterday so an active streak is never zeroed out
     * every morning before the user starts walking.
     */
    fun calculate(
        today: LocalDate,
        statsByDate: Map<LocalDate, DailyStats>,
        defaultGoal: Int,
        frozenDates: Set<LocalDate> = emptySet()
    ): Int {
        val earliest = today.minusDays(MAX_LOOKBACK_DAYS)
        val todayMet = isDayMet(today, statsByDate[today], defaultGoal, frozenDates)
        var cursor = if (todayMet) today else today.minusDays(1)
        var streak = 0
        while (!cursor.isBefore(earliest)) {
            if (!isDayMet(cursor, statsByDate[cursor], defaultGoal, frozenDates)) break
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /**
     * Returns yesterday's date if yesterday was missed, the user had a streak going the day before,
     * and they have at least one Streak Freeze available to protect yesterday automatically.
     */
    fun autoFreezeCandidate(
        today: LocalDate,
        statsByDate: Map<LocalDate, DailyStats>,
        defaultGoal: Int,
        frozenDates: Set<LocalDate>,
        availableFreezes: Int
    ): LocalDate? {
        if (availableFreezes <= 0) return null
        val yesterday = today.minusDays(1)
        if (isDayMet(yesterday, statsByDate[yesterday], defaultGoal, frozenDates)) return null
        val twoDaysAgo = today.minusDays(2)
        if (!isDayMet(twoDaysAgo, statsByDate[twoDaysAgo], defaultGoal, frozenDates)) return null
        return yesterday
    }

    fun isDayMet(
        date: LocalDate,
        stats: DailyStats?,
        defaultGoal: Int,
        frozenDates: Set<LocalDate>
    ): Boolean {
        if (date in frozenDates) return true
        if (stats == null) return false
        val goal = stats.effectiveGoal(defaultGoal).coerceAtLeast(1)
        return stats.steps >= goal
    }
}
