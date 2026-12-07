package com.mert.paticat.domain.model

import com.mert.paticat.R
import kotlin.random.Random

/**
 * A fish that can be caught while fishing.
 * [rarity]: 1 common, 2 uncommon, 3 rare. [coinValue] is the sale price, [hunger] the amount restored when fed.
 */
data class FishSpecies(
    val id: String,
    val nameResId: Int,
    val rarity: Int,
    val coinValue: Int,
    val hunger: Int
)

object FishCatalog {

    val MINNOW = FishSpecies("fish_minnow", R.string.fish_minnow, 1, 5, 5)
    val PERCH = FishSpecies("fish_perch", R.string.fish_perch, 1, 6, 6)
    val CARP = FishSpecies("fish_carp", R.string.fish_carp, 1, 8, 8)
    val TROUT = FishSpecies("fish_trout", R.string.fish_trout, 1, 10, 10)
    val BREAM = FishSpecies("fish_bream", R.string.fish_bream, 1, 8, 8)
    val PIKE = FishSpecies("fish_pike", R.string.fish_pike, 2, 18, 15)
    val CATFISH = FishSpecies("fish_catfish", R.string.fish_catfish, 2, 20, 16)
    val SALMON = FishSpecies("fish_salmon", R.string.fish_salmon, 2, 22, 18)
    val KOI = FishSpecies("fish_koi", R.string.fish_koi, 2, 25, 15)
    val EEL = FishSpecies("fish_eel", R.string.fish_eel, 2, 16, 12)
    val GOLDEN_CARP = FishSpecies("fish_golden_carp", R.string.fish_golden_carp, 3, 45, 25)
    val MOON_FISH = FishSpecies("fish_moon_fish", R.string.fish_moon_fish, 3, 60, 30)

    val ALL: List<FishSpecies> = listOf(
        MINNOW, PERCH, CARP, TROUT, BREAM, PIKE, CATFISH, SALMON, KOI, EEL, GOLDEN_CARP, MOON_FISH
    )

    /** Relative weight per rarity tier: 60% common, 30% uncommon, 10% rare. */
    val RARITY_WEIGHTS: Map<Int, Int> = mapOf(1 to 60, 2 to 30, 3 to 10)

    fun byId(id: String): FishSpecies? = ALL.firstOrNull { it.id == id }

    /** Average gold one cast earns if the catch is sold, from [RARITY_WEIGHTS] and uniform species picks. */
    fun expectedSaleValue(): Double {
        val totalWeight = RARITY_WEIGHTS.values.sum().toDouble()
        return RARITY_WEIGHTS.entries.sumOf { (tier, weight) ->
            val pool = ALL.filter { it.rarity == tier }
            weight / totalWeight * pool.sumOf { it.coinValue } / pool.size
        }
    }

    /**
     * Picks a rarity tier by [RARITY_WEIGHTS], then a species of that tier uniformly.
     */
    fun roll(random: Random = Random.Default): FishSpecies {
        var pick = random.nextInt(RARITY_WEIGHTS.values.sum())
        var rarity = RARITY_WEIGHTS.keys.last()
        for ((tier, weight) in RARITY_WEIGHTS) {
            if (pick < weight) {
                rarity = tier
                break
            }
            pick -= weight
        }
        val pool = ALL.filter { it.rarity == rarity }
        return pool[random.nextInt(pool.size)]
    }
}
