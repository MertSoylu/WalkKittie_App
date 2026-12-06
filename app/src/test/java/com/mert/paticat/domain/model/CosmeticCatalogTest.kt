package com.mert.paticat.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CosmeticCatalogTest {

    @Test
    fun `catalog has the expected ids per category`() {
        val byCategory = CosmeticCatalog.ALL.groupBy { it.category }.mapValues { entry -> entry.value.map { it.id } }
        assertEquals(
            listOf("hat_explorer", "hat_beanie", "hat_straw", "hat_leaf_crown"),
            byCategory[CosmeticCategory.HAT]
        )
        assertEquals(
            listOf("collar_red_scarf", "collar_bell", "collar_bowtie", "collar_bandana"),
            byCategory[CosmeticCategory.COLLAR]
        )
        assertEquals(
            listOf("scene_cushion", "scene_forest_camp", "scene_rainy_window", "scene_pier_sunset", "scene_night_terrace"),
            byCategory[CosmeticCategory.SCENE]
        )
    }

    @Test
    fun `default owned scene is free and in the catalog`() {
        assertEquals(setOf("scene_cushion"), CosmeticCatalog.DEFAULT_OWNED_IDS)
        assertEquals(0, CosmeticCatalog.byId("scene_cushion")?.price)
    }

    @Test
    fun `byId returns null for unknown ids`() {
        assertNull(CosmeticCatalog.byId("hat_crown_of_doom"))
        assertTrue(CosmeticCatalog.ALL.all { CosmeticCatalog.byId(it.id) == it })
    }
}
