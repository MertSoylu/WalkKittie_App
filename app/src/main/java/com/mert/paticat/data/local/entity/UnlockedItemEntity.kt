package com.mert.paticat.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Collection record. Cosmetics use the CosmeticCategory name (HAT, SCENE) as [category] (count 1 when owned).
 * Fish use category "FISH" and [count] for how many are held.
 * Milestone stickers use category "STICKER".
 */
@Entity(tableName = "unlocked_items")
data class UnlockedItemEntity(
    @PrimaryKey
    val itemId: String,
    val category: String,
    val unlockedAt: Long,
    val count: Int = 1
)
