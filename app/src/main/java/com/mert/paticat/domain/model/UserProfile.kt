package com.mert.paticat.domain.model

/**
 * User settings and streak information.
 */
data class UserProfile(
    val id: Long = 1L,
    val name: String = "User",
    val gender: String = "FEMALE",   // "MALE" or "FEMALE"
    val weight: Float = 70f,
    val dailyStepGoal: Int = 8000,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0
)
