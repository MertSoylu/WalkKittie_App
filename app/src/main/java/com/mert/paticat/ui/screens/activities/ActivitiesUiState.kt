package com.mert.paticat.ui.screens.activities

import com.mert.paticat.domain.model.CatState
import com.mert.paticat.domain.model.EconomyConfig
import java.time.LocalDate

/**
 * Shared state for the four activities (fishing, trail, firefly, purr).
 * [fishLog] maps discovered species id to the number currently held (0 = discovered & sold/fed).
 */
data class ActivitiesUiState(
    val tokens: Int = 0,
    val coins: Int = 0,
    val catName: String = "Mochi",
    val catState: CatState = CatState.HAPPY,
    val hunger: Int = 60,
    val equippedHatId: String? = null,
    val fishLog: Map<String, Int> = emptyMap(),
    val puzzleDay: LocalDate = LocalDate.now(),
    val puzzleSolvedToday: Boolean = false,
    val fireflyBest: Int = 0,
    val fireflyGoldRemaining: Int = EconomyConfig.FIREFLY_DAILY_GOLD_CAP,
    val tokensBoughtToday: Int = 0
) {
    val canBuyToken: Boolean
        get() = tokensBoughtToday < EconomyConfig.PLAY_TOKEN_DAILY_LIMIT
}
