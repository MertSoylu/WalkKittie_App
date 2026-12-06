package com.mert.paticat.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity for the cat. Single row, always id = 1.
 * Column defaults must match the SQL defaults in MIGRATION_16_17.
 */
@Entity(tableName = "cat_state")
data class CatEntity(
    @PrimaryKey
    val id: Long = 1L,
    val name: String = "Mochi",
    val hunger: Int = 60,
    val mood: Int = 60,
    val coins: Int = 0,
    val lastUpdated: Long = System.currentTimeMillis(),
    val lastInteractionTime: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0")
    val playTokens: Int = 3,
    val equippedHatId: String? = null,
    val equippedCollarId: String? = null,
    @ColumnInfo(defaultValue = "'scene_cushion'")
    val equippedSceneId: String = "scene_cushion"
)
