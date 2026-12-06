package com.mert.paticat.ui.screens.cat

import com.mert.paticat.domain.model.CatState
import com.mert.paticat.domain.model.Cosmetic
import com.mert.paticat.domain.model.CosmeticCatalog
import com.mert.paticat.domain.model.ShopItem

data class PantryItem(val item: ShopItem, val quantity: Int)

data class ShopEntry(val item: ShopItem, val owned: Int, val canAfford: Boolean, val isFull: Boolean)

data class CosmeticEntry(val cosmetic: Cosmetic, val owned: Boolean, val equipped: Boolean, val canAfford: Boolean)

enum class CatReaction {
    PURR, YUM, PET_LIMIT, BOUGHT, NOT_ENOUGH_GOLD, PANTRY_FULL, ALREADY_FULL, AD_REWARD, AD_FAILED,
    COSMETIC_BOUGHT, EQUIPPED
}

data class CatUiState(
    val isLoading: Boolean = true,
    val catName: String = "Mochi",
    val catState: CatState = CatState.HAPPY,
    val hunger: Int = 60,
    val mood: Int = 60,
    val coins: Int = 0,
    val pantry: List<PantryItem> = emptyList(),   // only quantity > 0, ShopItem.ALL order
    val shop: List<ShopEntry> = emptyList(),      // all 4 foods
    val adsLeftToday: Int = 0,
    val reaction: CatReaction? = null,
    val reactionId: Long = 0L,                    // increments on every new reaction
    val playTokens: Int = 0,
    val equippedHatId: String? = null,
    val equippedCollarId: String? = null,
    val sceneId: String = CosmeticCatalog.SCENE_CUSHION.id,
    val owned: Set<String> = CosmeticCatalog.DEFAULT_OWNED_IDS,   // owned cosmetic ids
    val cosmeticShop: List<CosmeticEntry> = emptyList()           // all cosmetics, CosmeticCatalog.ALL order
)
