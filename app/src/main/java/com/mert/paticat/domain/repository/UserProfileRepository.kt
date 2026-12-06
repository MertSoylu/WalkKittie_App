package com.mert.paticat.domain.repository

import com.mert.paticat.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

/**
 * User profile access. ViewModels never touch DAOs directly.
 */
interface UserProfileRepository {
    fun getUserProfile(): Flow<UserProfile?>
    suspend fun getUserProfileOnce(): UserProfile?
    suspend fun initializeProfileIfNeeded()
    suspend fun upsertProfile(profile: UserProfile)
    suspend fun updateProfile(profile: UserProfile)
    suspend fun updateStepGoal(goal: Int)
}
