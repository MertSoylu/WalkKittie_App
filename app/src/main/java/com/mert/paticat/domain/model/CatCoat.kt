package com.mert.paticat.domain.model

/** Fur colour of the cat. Purely cosmetic and free to switch; every pose exists for every coat. */
enum class CatCoat(val id: String) {
    ORANGE("orange"),
    TUXEDO("tuxedo"),
    SILVER("silver"),
    CALICO("calico"),
    SIAMESE("siamese");

    companion object {
        fun fromId(id: String?): CatCoat = entries.firstOrNull { it.id == id } ?: ORANGE
    }
}
