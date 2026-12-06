package com.mert.paticat.domain.repository

/**
 * Wipes all user data (tables and preferences, keeping the chosen language)
 * and re-creates the default cat and profile.
 */
interface DataResetRepository {
    suspend fun resetAllData()
}
