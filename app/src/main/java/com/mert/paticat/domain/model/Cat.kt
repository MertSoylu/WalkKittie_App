package com.mert.paticat.domain.model

/**
 * The virtual cat. Hunger and mood drift down over real time, see [decayedAt].
 */
data class Cat(
    val id: Long = 1L,
    val name: String = "Mochi",
    val hunger: Int = 60,   // 0..100, 100 = full
    val mood: Int = 60,     // 0..100
    val coins: Int = 0,
    val lastUpdated: Long = System.currentTimeMillis(),
    val lastInteractionTime: Long = System.currentTimeMillis(),
    val playTokens: Int = 3,                 // Activity tokens (fishing, puzzle, ...)
    val equippedHatId: String? = null,       // Cosmetic id in the hat slot
    val equippedSceneId: String = "scene_cushion"
) {
    val state: CatState
        get() = when {
            hunger < HUNGRY_THRESHOLD -> CatState.HUNGRY
            mood < SAD_THRESHOLD -> CatState.SAD
            mood >= EXCITED_THRESHOLD -> CatState.EXCITED
            else -> CatState.HAPPY
        }

    /**
     * Returns this cat with decay applied hour-by-hour for every whole hour elapsed since [lastUpdated].
     * Pure function: nothing is persisted. [lastUpdated] of the result advances only by the
     * whole hours consumed, so partial hours are not lost.
     */
    fun decayedAt(now: Long): Cat {
        val hours = wholeHoursBetween(lastUpdated, now)
        if (hours <= 0L) return this
        var h = hunger
        var m = mood
        val steps = hours.coerceAtMost(MAX_DECAY_SIM_HOURS).toInt()
        repeat(steps) {
            val moodLoss = if (h < HUNGRY_THRESHOLD) MOOD_LOSS_PER_HOUR_HUNGRY else MOOD_LOSS_PER_HOUR
            h = (h - HUNGER_LOSS_PER_HOUR).coerceAtLeast(0)
            m = (m - moodLoss).coerceAtLeast(0)
        }
        return copy(
            hunger = h,
            mood = m,
            lastUpdated = lastUpdated + hours * HOUR_MS
        )
    }

    companion object {
        const val HUNGRY_THRESHOLD = 25
        const val SAD_THRESHOLD = 35
        const val EXCITED_THRESHOLD = 80

        const val HUNGER_LOSS_PER_HOUR = 3
        const val MOOD_LOSS_PER_HOUR = 1
        const val MOOD_LOSS_PER_HOUR_HUNGRY = 3

        private const val HOUR_MS = 3_600_000L
        private const val MAX_DECAY_SIM_HOURS = 168L

        /** Number of complete hours between [from] and [to]; 0 if [to] is not after [from]. */
        fun wholeHoursBetween(from: Long, to: Long): Long =
            if (to <= from) 0L else (to - from) / HOUR_MS
    }
}

enum class CatState { HAPPY, EXCITED, HUNGRY, SAD }
