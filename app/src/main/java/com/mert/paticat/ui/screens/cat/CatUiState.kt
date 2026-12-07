package com.mert.paticat.ui.screens.cat

import com.mert.paticat.domain.model.BondTier
import com.mert.paticat.domain.model.CatState
import com.mert.paticat.domain.model.Cosmetic
import com.mert.paticat.domain.model.CosmeticCatalog
import com.mert.paticat.domain.model.ShopItem

data class PantryItem(val item: ShopItem, val quantity: Int)

data class ShopEntry(val item: ShopItem, val owned: Int, val canAfford: Boolean, val isFull: Boolean)

data class CosmeticEntry(val cosmetic: Cosmetic, val owned: Boolean, val equipped: Boolean, val canAfford: Boolean)

enum class CatReaction {
    PURR, YUM, PET_LIMIT, BOUGHT, NOT_ENOUGH_GOLD, PANTRY_FULL, ALREADY_FULL,
    COSMETIC_BOUGHT, EQUIPPED, UNEQUIPPED, FREEZE_BOUGHT, TOKEN_BOUGHT, TOKEN_LIMIT
}

data class CatUiState(
    val isLoading: Boolean = true,
    val userName: String = "",
    val catName: String = "Mochi",
    val catState: CatState = CatState.HAPPY,
    val bondTier: BondTier = BondTier.NEW_FRIEND,
    val hunger: Int = 60,
    val mood: Int = 60,
    val coins: Int = 0,
    val pantry: List<PantryItem> = emptyList(),
    val shop: List<ShopEntry> = emptyList(),
    val streakFreezes: Int = 1,
    val reaction: CatReaction? = null,
    val reactionId: Long = 0L,
    val lastFedItemId: String? = null,
    val playTokens: Int = 0,
    val tokensBoughtToday: Int = 0,
    val equippedHatId: String? = null,
    val sceneId: String = CosmeticCatalog.SCENE_CUSHION.id,
    val owned: Set<String> = CosmeticCatalog.DEFAULT_OWNED_IDS,
    val cosmeticShop: List<CosmeticEntry> = emptyList()
)
