package com.mert.paticat.ui.screens.cat

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.mert.paticat.data.ads.AdManager
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.model.CatCoat
import com.mert.paticat.domain.model.CosmeticCatalog
import com.mert.paticat.domain.model.CosmeticCategory
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.model.EconomySource
import com.mert.paticat.domain.model.ShopItem
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.CosmeticRepository
import com.mert.paticat.domain.repository.ShopRepository
import com.mert.paticat.utils.SoundManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CatViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val catRepository: CatRepository,
    private val shopRepository: ShopRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val adManager: AdManager,
    private val cosmeticRepository: CosmeticRepository
) : ViewModel() {

    private val soundManager = SoundManager(context)

    private val reactionState = MutableStateFlow(ReactionState())

    /** True while a rewarded ad is loading or showing. Only touched on the main thread. */
    private var adInProgress = false

    val uiState: StateFlow<CatUiState> = combine(
        catRepository.getCat(),
        shopRepository.getInventory(),
        userPreferencesRepository.goldAdsWatchedToday,
        reactionState,
        cosmeticRepository.observeOwned()
    ) { cat, inventory, adsWatched, reaction, ownedCosmetics ->
        CatUiState(
            isLoading = false,
            catName = cat.name,
            catState = cat.state,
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
            adsLeftToday = (EconomyConfig.DAILY_GOLD_AD_LIMIT - adsWatched).coerceAtLeast(0),
            reaction = reaction.reaction,
            reactionId = reaction.reactionId,
            playTokens = cat.playTokens,
            equippedHatId = cat.equippedHatId,
            equippedCollarId = cat.equippedCollarId,
            sceneId = cat.equippedSceneId,
            owned = ownedCosmetics,
            cosmeticShop = CosmeticCatalog.ALL.map { cosmetic ->
                CosmeticEntry(
                    cosmetic = cosmetic,
                    owned = cosmetic.id in ownedCosmetics,
                    equipped = when (cosmetic.category) {
                        CosmeticCategory.HAT -> cat.equippedHatId == cosmetic.id
                        CosmeticCategory.COLLAR -> cat.equippedCollarId == cosmetic.id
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
        viewModelScope.launch {
            userPreferencesRepository.setCatCoat(coat.id)
            com.mert.paticat.widget.WidgetUpdater.refreshFromStorage(context)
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
                emitReaction(CatReaction.PET_LIMIT)
            }
        }
    }

    fun feed(itemId: String) {
        val item = ShopItem.getById(itemId) ?: return
        viewModelScope.launch {
            catRepository.markUserInteraction()
            if (catRepository.getCatOnce().hunger >= MAX_HUNGER) {
                emitReaction(CatReaction.ALREADY_FULL)
                return@launch
            }
            if (shopRepository.feedCatWithItem(item)) {
                soundManager.playPurr()
                emitReaction(CatReaction.YUM)
            }
        }
    }

    fun buy(itemId: String) {
        val item = ShopItem.getById(itemId) ?: return
        viewModelScope.launch {
            val coinsBefore = catRepository.getCatOnce().coins
            if (shopRepository.buyFood(item)) {
                emitReaction(CatReaction.BOUGHT)
            } else {
                emitReaction(
                    if (coinsBefore < item.price) CatReaction.NOT_ENOUGH_GOLD else CatReaction.PANTRY_FULL
                )
            }
        }
    }

    fun buyCosmetic(id: String) {
        val cosmetic = CosmeticCatalog.byId(id) ?: return
        viewModelScope.launch {
            val coinsBefore = catRepository.getCatOnce().coins
            if (cosmeticRepository.buy(id)) {
                emitReaction(CatReaction.COSMETIC_BOUGHT)
            } else if (coinsBefore < cosmetic.price) {
                emitReaction(CatReaction.NOT_ENOUGH_GOLD)
            }
        }
    }

    /**
     * Puts an owned cosmetic on the cat. Equipping an item already worn takes it off (hat and collar only);
     * scenes cannot be taken off.
     */
    fun equip(id: String) {
        val cosmetic = CosmeticCatalog.byId(id) ?: return
        viewModelScope.launch {
            val cat = catRepository.getCatOnce()
            val wornNow = when (cosmetic.category) {
                CosmeticCategory.HAT -> cat.equippedHatId == id
                CosmeticCategory.COLLAR -> cat.equippedCollarId == id
                CosmeticCategory.SCENE -> cat.equippedSceneId == id
            }
            val changed = if (wornNow) {
                cosmeticRepository.unequip(cosmetic.category)
            } else {
                cosmeticRepository.equip(id)
            }
            if (changed) emitReaction(CatReaction.EQUIPPED)
        }
    }

    fun watchAdForGold(activity: Activity) {
        if (adInProgress) return
        adInProgress = true
        viewModelScope.launch {
            val watchedToday = userPreferencesRepository.goldAdsWatchedToday.first()
            if (watchedToday >= EconomyConfig.DAILY_GOLD_AD_LIMIT) {
                adInProgress = false
                return@launch
            }
            adManager.loadRewardedAd(
                adUnitId = adManager.FOOD_AD_ID,
                onAdLoaded = { ad -> showRewardedAd(ad, activity) },
                onAdFailed = { _ ->
                    adInProgress = false
                    emitReaction(CatReaction.AD_FAILED)
                }
            )
        }
    }

    fun consumeReaction() {
        reactionState.update { it.copy(reaction = null) }
    }

    private fun showRewardedAd(ad: RewardedAd, activity: Activity) {
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                adInProgress = false
                emitReaction(CatReaction.AD_FAILED)
            }

            override fun onAdDismissedFullScreenContent() {
                adInProgress = false
            }
        }
        try {
            ad.show(activity) { _ -> grantAdReward() }
        } catch (e: Exception) {
            adInProgress = false
            emitReaction(CatReaction.AD_FAILED)
        }
    }

    private fun grantAdReward() {
        viewModelScope.launch {
            catRepository.addCoins(EconomyConfig.GOLD_PER_AD, EconomySource.AD_REWARD, REWARD_NOTE)
            userPreferencesRepository.incrementGoldAdsWatched()
            emitReaction(CatReaction.AD_REWARD)
        }
    }

    private fun emitReaction(reaction: CatReaction) {
        reactionState.update { ReactionState(reaction = reaction, reactionId = it.reactionId + 1) }
    }

    override fun onCleared() {
        soundManager.release()
        super.onCleared()
    }

    private data class ReactionState(
        val reaction: CatReaction? = null,
        val reactionId: Long = 0L
    )

    private companion object {
        const val MAX_HUNGER = 100
        const val REWARD_NOTE = "rewarded_ad_gold"
    }
}
