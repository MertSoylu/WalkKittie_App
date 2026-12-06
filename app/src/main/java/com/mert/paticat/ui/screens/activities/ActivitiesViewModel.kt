package com.mert.paticat.ui.screens.activities

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.model.FishCatalog
import com.mert.paticat.domain.model.FishSpecies
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.FishLogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Shared by the four activity screens. Tokens are spent per fishing cast; rewards go to coins and mood.
 */
@HiltViewModel
class ActivitiesViewModel @Inject constructor(
    private val catRepository: CatRepository,
    private val fishLogRepository: FishLogRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    /**
     * Eagerly collected so [spendToken] can read the current token count synchronously
     * even before any screen subscribes.
     */
    val uiState: StateFlow<ActivitiesUiState> = combine(
        catRepository.getCat(),
        fishLogRepository.observeFishLog(),
        userPreferencesRepository.trailSolvedDate,
        userPreferencesRepository.fireflyBest
    ) { cat, fishLog, solvedDate, fireflyBest ->
        val today = LocalDate.now()
        ActivitiesUiState(
            tokens = cat.playTokens,
            coins = cat.coins,
            catName = cat.name,
            catState = cat.state,
            hunger = cat.hunger,
            fishLog = fishLog,
            puzzleDay = today,
            puzzleSolvedToday = solvedDate == today.toString(),
            fireflyBest = fireflyBest
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ActivitiesUiState())

    /** Casts launched by [spendToken] whose token write may not yet be visible in [uiState]. */
    private var pendingCasts = 0

    /**
     * Spends one play token for a fishing cast. Returns false when no token is left.
     * The check counts casts still in flight, so rapid taps cannot cast without a token.
     */
    fun spendToken(): Boolean {
        if (uiState.value.tokens - pendingCasts <= 0) return false
        pendingCasts++
        viewModelScope.launch {
            try {
                catRepository.spendPlayToken()
            } finally {
                pendingCasts--
            }
        }
        return true
    }

    /** Draws a fish by rarity weight. Nothing is stored until the player keeps, sells or feeds it. */
    fun rollFish(): FishSpecies = FishCatalog.roll()

    /** Adds one caught fish of species [id] to the log and to the held count. */
    fun keepFish(id: String) {
        viewModelScope.launch { fishLogRepository.keepFish(id) }
    }

    /** Sells one held fish of species [id] for its coin value. */
    fun sellFish(id: String) {
        viewModelScope.launch { fishLogRepository.sellFish(id) }
    }

    /** Feeds one held fish of species [id] to the cat. Refused by the repository when the cat is full. */
    fun feedFish(id: String) {
        val species = FishCatalog.byId(id) ?: return
        viewModelScope.launch {
            // Apply pending decay before hunger changes so earlier hours are not charged to the fed amount.
            catRepository.markUserInteraction()
            fishLogRepository.feedFish(species)
        }
    }

    /** Seed for today's trail puzzle. Same value all day, different each day. */
    fun puzzleSeed(): Long = LocalDate.now().toEpochDay() * PUZZLE_SEED_MULTIPLIER + PUZZLE_SEED_SALT

    /** Pays the trail reward once per day. [moves] is recorded in the economy note only. */
    fun puzzleSolved(moves: Int) {
        viewModelScope.launch {
            if (userPreferencesRepository.claimTrailReward(LocalDate.now())) {
                catRepository.addCoins(TRAIL_REWARD, EconomySource.ACTIVITY_REWARD, "trail_daily:$moves")
            }
        }
    }

    /** Coins are score / 5, capped per run. The best score is kept. */
    fun fireflyFinished(score: Int) {
        viewModelScope.launch {
            userPreferencesRepository.updateFireflyBest(score)
            val coins = (score / 5).coerceIn(0, FIREFLY_MAX_REWARD)
            if (coins > 0) catRepository.addCoins(coins, EconomySource.ACTIVITY_REWARD, "firefly")
        }
    }

    /** Raises mood by [minutes], capped at [PURR_MOOD_CAP]. Coins are 2 per full 5 minutes. */
    fun purrFinished(minutes: Int) {
        if (minutes <= 0) return
        viewModelScope.launch {
            // Apply pending decay before mood changes so earlier hours are not charged to the gain.
            catRepository.markUserInteraction()
            catRepository.updateMood(minOf(minutes, PURR_MOOD_CAP))
            val coins = minutes / 5 * 2
            if (coins > 0) catRepository.addCoins(coins, EconomySource.ACTIVITY_REWARD, "purr")
        }
    }

    private companion object {
        const val TRAIL_REWARD = 15
        const val FIREFLY_MAX_REWARD = 20
        const val PURR_MOOD_CAP = 25
        const val PUZZLE_SEED_MULTIPLIER = 1_000_003L
        const val PUZZLE_SEED_SALT = 0x5EEDL
    }
}
