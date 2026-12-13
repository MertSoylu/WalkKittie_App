package com.mert.paticat.ui.screens.cat

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.BondTier
import com.mert.paticat.domain.model.CatCoat
import com.mert.paticat.domain.model.CosmeticCatalog
import com.mert.paticat.domain.model.CosmeticCategory
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.ShopItem
import com.mert.paticat.domain.repository.BuyAndFeedResult
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.CosmeticRepository
import com.mert.paticat.domain.repository.HealthRepository
import com.mert.paticat.domain.repository.ShopRepository
import com.mert.paticat.domain.repository.StreakFreezePurchaseResult
import com.mert.paticat.domain.repository.TokenPurchaseResult
import com.mert.paticat.utils.SoundEffect
import com.mert.paticat.utils.SoundManager
import com.mert.paticat.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CatViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val catRepository: CatRepository,
    private val shopRepository: ShopRepository,
    private val healthRepository: HealthRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val cosmeticRepository: CosmeticRepository,
    private val soundManager: SoundManager
) : ViewModel() {

    private val currentDate = MutableStateFlow(LocalDate.now())
    private val reactionState = MutableStateFlow(ReactionState())

    private val metaFlow = combine(
        userPreferencesRepository.userName,
        userPreferencesRepository.streakFreezeCount,
        healthRepository.getTotalSteps(),
        healthRepository.getActiveDayCount(),
        currentDate.flatMapLatest { shopRepository.tokensBoughtForDate(it) }
    ) { userName, freezes, totalSteps, activeDays, tokensBought ->
        MetaData(userName, freezes, BondTier.forProgress(totalSteps, activeDays), tokensBought)
    }

    fun refreshOnResume() {
        val now = LocalDate.now()
        if (currentDate.value != now) currentDate.value = now
    }

    val uiState: StateFlow<CatUiState> = combine(
        catRepository.getCat(),
        shopRepository.getInventory(),
        combine(reactionState, metaFlow) { r, m -> r to m },
        cosmeticRepository.observeOwned()
    ) { cat, inventory, (reaction, meta), ownedCosmetics ->
        CatUiState(
            isLoading = false,
            userName = meta.userName,
            catName = cat.name,
            catState = cat.state,
            bondTier = meta.bondTier,
            hunger = cat.hunger,
            mood = cat.mood,
            coins = cat.coins,
            pantry = ShopItem.ALL.mapNotNull { item ->
                inventory[item]?.takeIf { it > 0 }?.let { PantryItem(item, it) }
            },
            shop = ShopItem.ALL.map { item ->
                val owned = inventory[item] ?: 0
                ShopEntry(
                    item = item,
                    owned = owned,
                    canAfford = cat.coins >= item.price,
                    isFull = owned >= EconomyConfig.MAX_INVENTORY_PER_ITEM
                )
            },
            streakFreezes = meta.freezes,
            reaction = reaction.reaction,
            reactionId = reaction.reactionId,
            lastFedItemId = reaction.lastFedItemId,
            playTokens = cat.playTokens,
            tokensBoughtToday = meta.tokensBought,
            equippedHatId = cat.equippedHatId,
            sceneId = cat.equippedSceneId,
            owned = ownedCosmetics,
            cosmeticShop = CosmeticCatalog.ALL.map { cosmetic ->
                CosmeticEntry(
                    cosmetic = cosmetic,
                    owned = cosmetic.id in ownedCosmetics,
                    equipped = when (cosmetic.category) {
                        CosmeticCategory.HAT -> cat.equippedHatId == cosmetic.id
                        CosmeticCategory.SCENE -> cat.equippedSceneId == cosmetic.id
                    },
                    canAfford = cat.coins >= cosmetic.price
                )
            }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatUiState())

    val coat: StateFlow<CatCoat> = userPreferencesRepository.catCoat
        .map { CatCoat.fromId(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatCoat.ORANGE)

    fun setCoat(coat: CatCoat) {
        soundManager.play(SoundEffect.POP)
        viewModelScope.launch {
            userPreferencesRepository.setCatCoat(coat.id)
            WidgetUpdater.refreshFromStorage(context)
            emitReaction(CatReaction.EQUIPPED)
        }
    }

    fun pet() {
        viewModelScope.launch {
            catRepository.markUserInteraction()
            if (catRepository.petCat()) {
                soundManager.playPurr()
                emitReaction(CatReaction.PURR)
            } else {
                soundManager.play(SoundEffect.SOFT_REJECT)
                emitReaction(CatReaction.PET_LIMIT)
            }
        }
    }

    fun feed(itemId: String) {
        val item = ShopItem.getById(itemId) ?: return
        viewModelScope.launch {
            catRepository.markUserInteraction()
            if (catRepository.getCatOnce().hunger >= MAX_HUNGER) {
                soundManager.play(SoundEffect.SOFT_REJECT)
                emitReaction(CatReaction.ALREADY_FULL)
                return@launch
            }
            if (shopRepository.feedCatWithItem(item)) {
                userPreferencesRepository.markWelcomeFed()
                soundManager.play(SoundEffect.FEED)
                soundManager.playPurr()
                emitReaction(CatReaction.YUM, lastFedItemId = itemId)
            }
        }
    }

    fun buy(itemId: String) {
        val item = ShopItem.getById(itemId) ?: return
        viewModelScope.launch {
            val coinsBefore = catRepository.getCatOnce().coins
            if (shopRepository.buyFood(item)) {
                soundManager.play(SoundEffect.COIN)
                emitReaction(CatReaction.BOUGHT)
            } else {
                soundManager.play(SoundEffect.SOFT_REJECT)
                emitReaction(
                    if (coinsBefore < item.price) CatReaction.NOT_ENOUGH_GOLD else CatReaction.PANTRY_FULL
                )
            }
        }
    }

    /** Convenience shortcut when cat is hungry: buys 1 item and feeds immediately. */
    fun buyAndFeed(itemId: String) {
        val item = ShopItem.getById(itemId) ?: return
        viewModelScope.launch {
            catRepository.markUserInteraction()
            when (shopRepository.buyAndFeed(item)) {
                BuyAndFeedResult.FED -> {
                    userPreferencesRepository.markWelcomeFed()
                    soundManager.play(SoundEffect.FEED)
                    soundManager.playPurr()
                    emitReaction(CatReaction.YUM, lastFedItemId = itemId)
                }
                BuyAndFeedResult.ALREADY_FULL -> {
                    soundManager.play(SoundEffect.SOFT_REJECT)
                    emitReaction(CatReaction.ALREADY_FULL)
                }
                BuyAndFeedResult.NOT_ENOUGH_GOLD -> {
                    soundManager.play(SoundEffect.SOFT_REJECT)
                    emitReaction(CatReaction.NOT_ENOUGH_GOLD)
                }
                BuyAndFeedResult.PANTRY_FULL -> {
                    soundManager.play(SoundEffect.SOFT_REJECT)
                    emitReaction(CatReaction.PANTRY_FULL)
                }
            }
        }
    }

    /** Buys a Streak Freeze (Pati Kalkanı) from the shop if below cap. */
    fun buyStreakFreeze() {
        viewModelScope.launch {
            when (shopRepository.buyStreakFreeze()) {
                StreakFreezePurchaseResult.BOUGHT -> {
                    soundManager.play(SoundEffect.CELEBRATE)
                    emitReaction(CatReaction.FREEZE_BOUGHT)
                }
                StreakFreezePurchaseResult.NOT_ENOUGH_GOLD -> {
                    soundManager.play(SoundEffect.SOFT_REJECT)
                    emitReaction(CatReaction.NOT_ENOUGH_GOLD)
                }
                StreakFreezePurchaseResult.MAX_REACHED -> {
                    soundManager.play(SoundEffect.SOFT_REJECT)
                }
            }
        }
    }

    /** Buys one play token with gold (daily limited). */
    fun buyPlayToken() {
        viewModelScope.launch {
            when (shopRepository.buyPlayToken()) {
                TokenPurchaseResult.BOUGHT -> {
                    soundManager.play(SoundEffect.COIN)
                    emitReaction(CatReaction.TOKEN_BOUGHT)
                }
                TokenPurchaseResult.NOT_ENOUGH_GOLD -> {
                    soundManager.play(SoundEffect.SOFT_REJECT)
                    emitReaction(CatReaction.NOT_ENOUGH_GOLD)
                }
                TokenPurchaseResult.DAILY_LIMIT -> {
                    soundManager.play(SoundEffect.SOFT_REJECT)
                    emitReaction(CatReaction.TOKEN_LIMIT)
                }
            }
        }
    }

    /** Buys a cosmetic and automatically puts it on the cat right away! */
    fun buyCosmetic(id: String) {
        val cosmetic = CosmeticCatalog.byId(id) ?: return
        viewModelScope.launch {
            val coinsBefore = catRepository.getCatOnce().coins
            if (cosmeticRepository.buy(id)) {
                cosmeticRepository.equip(id)
                soundManager.play(SoundEffect.CELEBRATE)
                emitReaction(CatReaction.COSMETIC_BOUGHT)
            } else if (coinsBefore < cosmetic.price) {
                soundManager.play(SoundEffect.SOFT_REJECT)
                emitReaction(CatReaction.NOT_ENOUGH_GOLD)
            }
        }
    }

    fun equip(id: String) {
        val cosmetic = CosmeticCatalog.byId(id) ?: return
        viewModelScope.launch {
            val cat = catRepository.getCatOnce()
            val wornNow = when (cosmetic.category) {
                CosmeticCategory.HAT -> cat.equippedHatId == id
                CosmeticCategory.SCENE -> cat.equippedSceneId == id
            }
            val changed = if (wornNow) {
                cosmeticRepository.unequip(cosmetic.category)
            } else {
                cosmeticRepository.equip(id)
            }
            if (changed) {
                soundManager.play(SoundEffect.POP)
                emitReaction(if (wornNow) CatReaction.UNEQUIPPED else CatReaction.EQUIPPED)
            }
        }
    }

    fun consumeReaction() {
        reactionState.update { it.copy(reaction = null) }
    }

    private fun emitReaction(reaction: CatReaction, lastFedItemId: String? = null) {
        reactionState.update {
            ReactionState(
                reaction = reaction,
                reactionId = it.reactionId + 1,
                lastFedItemId = lastFedItemId ?: it.lastFedItemId
            )
        }
    }

    private data class ReactionState(
        val reaction: CatReaction? = null,
        val reactionId: Long = 0L,
        val lastFedItemId: String? = null
    )

    private data class MetaData(
        val userName: String,
        val freezes: Int,
        val bondTier: BondTier,
        val tokensBought: Int
    )

    private companion object {
        const val MAX_HUNGER = 100
        const val REWARD_NOTE = "rewarded_ad_gold"
    }
}
