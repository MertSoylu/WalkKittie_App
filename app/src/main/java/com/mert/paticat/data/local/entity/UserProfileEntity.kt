package com.mert.paticat.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity for the user profile. Single row, always id = 1.
 */
@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey
    val id: Long = 1L,
    val name: String = "User",
    val gender: String = "FEMALE", // "MALE" or "FEMALE"
    val weight: Float = 70f,       // kg
    val dailyStepGoal: Int = 8000,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0
)
