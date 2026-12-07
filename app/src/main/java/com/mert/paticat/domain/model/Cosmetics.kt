package com.mert.paticat.domain.model

import com.mert.paticat.R

enum class CosmeticCategory { HAT, SCENE }

/**
 * A cosmetic the cat can wear or a scene behind it. [price] is in coins.
 */
data class Cosmetic(
    val id: String,
    val category: CosmeticCategory,
    val nameResId: Int,
    val price: Int
)

object CosmeticCatalog {

    val HAT_EXPLORER = Cosmetic("hat_explorer", CosmeticCategory.HAT, R.string.cos_hat_explorer, 340)
    val HAT_BEANIE = Cosmetic("hat_beanie", CosmeticCategory.HAT, R.string.cos_hat_beanie, 120)
    val HAT_STRAW = Cosmetic("hat_straw", CosmeticCategory.HAT, R.string.cos_hat_straw, 220)
    val HAT_LEAF_CROWN = Cosmetic("hat_leaf_crown", CosmeticCategory.HAT, R.string.cos_hat_leaf_crown, 500)

    val SCENE_CUSHION = Cosmetic("scene_cushion", CosmeticCategory.SCENE, R.string.cos_scene_cushion, 0)
    val SCENE_FOREST_CAMP = Cosmetic("scene_forest_camp", CosmeticCategory.SCENE, R.string.cos_scene_forest_camp, 480)
    val SCENE_RAINY_WINDOW = Cosmetic("scene_rainy_window", CosmeticCategory.SCENE, R.string.cos_scene_rainy_window, 300)
    val SCENE_PIER_SUNSET = Cosmetic("scene_pier_sunset", CosmeticCategory.SCENE, R.string.cos_scene_pier_sunset, 680)
    val SCENE_NIGHT_TERRACE = Cosmetic("scene_night_terrace", CosmeticCategory.SCENE, R.string.cos_scene_night_terrace, 900)

    val ALL: List<Cosmetic> = listOf(
        HAT_EXPLORER, HAT_BEANIE, HAT_STRAW, HAT_LEAF_CROWN,
        SCENE_CUSHION, SCENE_FOREST_CAMP, SCENE_RAINY_WINDOW, SCENE_PIER_SUNSET, SCENE_NIGHT_TERRACE
    )

    /** Cosmetics the player owns from the start. */
    val DEFAULT_OWNED_IDS: Set<String> = setOf(SCENE_CUSHION.id)

    fun byId(id: String): Cosmetic? = ALL.firstOrNull { it.id == id }
}
