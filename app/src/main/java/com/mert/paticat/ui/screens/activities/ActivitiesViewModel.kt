package com.mert.paticat.ui.screens.activities

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.model.FishCatalog
import com.mert.paticat.domain.model.FishSpecies
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.FishLogRepository
import com.mert.paticat.domain.repository.ShopRepository
import com.mert.paticat.domain.repository.TokenPurchaseResult
import com.mert.paticat.utils.SoundEffect
import com.mert.paticat.utils.SoundManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import javax.inject.Inject

/**
 * Shared by the four activity screens. Tokens are spent per fishing cast; rewards go to coins and mood.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ActivitiesViewModel @Inject constructor(
    private val catRepository: CatRepository,
    private val fishLogRepository: FishLogRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val shopRepository: ShopRepository,
    private val soundManager: SoundManager
) : ViewModel() {

    private val currentDate = MutableStateFlow(LocalDate.now())
    private val castMutex = Mutex()
    private val fishMutex = Mutex()

    val uiState: StateFlow<ActivitiesUiState> = currentDate.flatMapLatest { today ->
        val dailyCounters = combine(
            userPreferencesRepository.fireflyGoldForDate(today),
            shopRepository.tokensBoughtForDate(today)
        ) { fireflyEarned, tokensBought -> fireflyEarned to tokensBought }

        combine(
            catRepository.getCat(),
            fishLogRepository.observeFishLog(),
            userPreferencesRepository.trailSolvedDate,
            userPreferencesRepository.fireflyBest,
            dailyCounters
        ) { cat, fishLog, solvedDate, fireflyBest, (fireflyEarned, tokensBought) ->
            ActivitiesUiState(
                tokens = cat.playTokens,
                coins = cat.coins,
                catName = cat.name,
                catState = cat.state,
                hunger = cat.hunger,
                equippedHatId = cat.equippedHatId,
                fishLog = fishLog,
                puzzleDay = today,
                puzzleSolvedToday = solvedDate == today.toString(),
                fireflyBest = fireflyBest,
                fireflyGoldRemaining = (EconomyConfig.FIREFLY_DAILY_GOLD_CAP - fireflyEarned).coerceAtLeast(0),
                tokensBoughtToday = tokensBought
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ActivitiesUiState())

    fun refreshOnResume() {
        val now = LocalDate.now()
        if (currentDate.value != now) currentDate.value = now
    }

    /** Atomically spends one play token in storage before starting a fishing cast. */
    fun spendTokenForCast(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val spent = castMutex.withLock { catRepository.spendPlayToken() }
            if (spent) {
                soundManager.play(SoundEffect.SPLASH)
            } else {
                soundManager.play(SoundEffect.SOFT_REJECT)
            }
            onResult(spent)
        }
    }

    /** Buys one play token with gold from the fishing screen. */
    fun buyToken(onResult: (TokenPurchaseResult) -> Unit = {}) {
        viewModelScope.launch {
            val result = shopRepository.buyPlayToken()
            soundManager.play(if (result == TokenPurchaseResult.BOUGHT) SoundEffect.COIN else SoundEffect.SOFT_REJECT)
            onResult(result)
        }
    }

    fun rollFish(): FishSpecies = FishCatalog.roll()

    /**
     * Immediately persists a newly reeled fish into the Lake Log (count += 1) so it is never lost
     * if the user sells, feeds, or exits the screen. Serialized with sell/feed so immediate
     * actions on CatchCard never race ahead of the insert.
     */
    fun recordCatch(id: String) {
        soundManager.play(SoundEffect.CELEBRATE)
        viewModelScope.launch {
            fishMutex.withLock { fishLogRepository.keepFish(id) }
        }
    }

    /** Sells one held fish of species [id] for its coin value. */
    fun sellFish(id: String) {
        viewModelScope.launch {
            val sold = fishMutex.withLock { fishLogRepository.sellFish(id) }
            soundManager.play(if (sold) SoundEffect.COIN else SoundEffect.SOFT_REJECT)
        }
    }

    /** Feeds one held fish of species [id] to the cat. Refused when the cat is already full. */
    fun feedFish(id: String) {
        val species = FishCatalog.byId(id) ?: return
        viewModelScope.launch {
            val fed = fishMutex.withLock {
                catRepository.markUserInteraction()
                fishLogRepository.feedFish(species)
            }
            if (fed) {
                userPreferencesRepository.markWelcomeFed()
                soundManager.play(SoundEffect.FEED)
                soundManager.playPurr()
            } else {
                soundManager.play(SoundEffect.SOFT_REJECT)
            }
        }
    }

    fun puzzleSeed(offset: Long = 0L, day: LocalDate = currentDate.value): Long =
        (day.toEpochDay() + offset) * PUZZLE_SEED_MULTIPLIER + PUZZLE_SEED_SALT

    /** Pays the trail reward once per day and reports whether gold was actually claimed. */
    fun puzzleSolved(moves: Int, practice: Boolean = false, onClaimed: (Boolean) -> Unit = {}) {
        soundManager.play(SoundEffect.CELEBRATE)
        if (practice) {
            onClaimed(false)
            return
        }
        viewModelScope.launch {
            val today = LocalDate.now()
            val claimed = userPreferencesRepository.claimTrailReward(today)
            if (claimed) {
                catRepository.addCoins(EconomyConfig.TRAIL_DAILY_GOLD, EconomySource.ACTIVITY_REWARD, "trail_daily:$moves")
            }
            onClaimed(claimed)
        }
    }

    /**
     * Finalizes a Firefly run. Enforces [EconomyConfig.FIREFLY_DAILY_GOLD_CAP] so Firefly
     * complements walking instead of breaking the economy.
     */
    fun fireflyFinished(score: Int, onResult: (coinsGranted: Int, isNewBest: Boolean) -> Unit) {
        viewModelScope.launch {
            val isNewBest = userPreferencesRepository.updateFireflyBest(score)
            val rawCoins = (score / 5).coerceIn(0, FIREFLY_MAX_PER_RUN)
            val granted = userPreferencesRepository.claimFireflyCoins(
                today = LocalDate.now(),
                requested = rawCoins,
                dailyCap = EconomyConfig.FIREFLY_DAILY_GOLD_CAP
            )
            if (granted > 0) {
                catRepository.addCoins(granted, EconomySource.ACTIVITY_REWARD, "firefly")
                soundManager.play(SoundEffect.COIN)
            }
            if (isNewBest) soundManager.play(SoundEffect.CELEBRATE)
            onResult(granted, isNewBest)
        }
    }

    fun playPop() = soundManager.play(SoundEffect.POP)
    fun playSoftReject() = soundManager.play(SoundEffect.SOFT_REJECT)
    fun startPurrLoop() = soundManager.startPurrLoop()
    fun stopPurrLoop() = soundManager.stopPurrLoop()

    /** Computes Purr Break mood and coin rewards before the daily gold cap (fair credit for 3-minute breaks). */
    fun purrRewardFor(minutes: Int): Pair<Int, Int> {
        if (minutes <= 0) return 0 to 0
        val mood = minOf(minutes * 2, PURR_MOOD_CAP)
        val coins = when {
            minutes >= 10 -> 8
            minutes >= 5 -> 4
            minutes >= 3 -> 2
            else -> 1
        }
        return mood to coins
    }

    /**
     * Pays a finished Purr Break. Mood is always given; gold stops at
     * [EconomyConfig.PURR_DAILY_GOLD_CAP] per day so the timer cannot be left running to farm gold.
     */
    fun purrFinished(minutes: Int, onCoinsGranted: (Int) -> Unit = {}) {
        val (mood, coins) = purrRewardFor(minutes)
        if (mood <= 0 && coins <= 0) return
        soundManager.play(SoundEffect.CELEBRATE)
        viewModelScope.launch {
            catRepository.markUserInteraction()
            if (mood > 0) catRepository.updateMood(mood)
            val granted = userPreferencesRepository.claimPurrCoins(
                today = LocalDate.now(),
                requested = coins,
                dailyCap = EconomyConfig.PURR_DAILY_GOLD_CAP
            )
            if (granted > 0) catRepository.addCoins(granted, EconomySource.ACTIVITY_REWARD, "purr")
            onCoinsGranted(granted)
        }
    }

    override fun onCleared() {
        stopPurrLoop()
        super.onCleared()
    }

    companion object {
        const val FIREFLY_MAX_PER_RUN = 15
        const val PURR_MOOD_CAP = 25
        private const val PUZZLE_SEED_MULTIPLIER = 1_000_003L
        private const val PUZZLE_SEED_SALT = 0x5EEDL
    }
}
