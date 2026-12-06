package com.mert.paticat.ui.screens.activities

import com.mert.paticat.domain.model.CatState
import java.time.LocalDate

/**
 * Shared state for the four activities (fishing, trail, firefly, purr).
 * [fishLog] maps species id to the number currently held.
 */
data class ActivitiesUiState(
    val tokens: Int = 0,
    val coins: Int = 0,
    val catName: String = "Mochi",
    val catState: CatState = CatState.HAPPY,
    val hunger: Int = 60,
    val fishLog: Map<String, Int> = emptyMap(),
    val puzzleDay: LocalDate = LocalDate.now(),
    val puzzleSolvedToday: Boolean = false,
    val fireflyBest: Int = 0
)
