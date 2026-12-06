package com.mert.paticat.data.repository

import android.content.Context
import com.mert.paticat.StepCounterManager
import com.mert.paticat.StepStateStore
import com.mert.paticat.WalkSessionManager
import com.mert.paticat.data.local.PatiCatDatabase
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.DataResetRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import com.mert.paticat.widget.WidgetUpdater
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataResetRepositoryImpl @Inject constructor(
    private val database: PatiCatDatabase,
    private val catRepository: CatRepository,
    private val userProfileRepository: UserProfileRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val stepStateStore: StepStateStore,
    private val stepCounterManager: StepCounterManager,
    private val walkSessionManager: WalkSessionManager,
    @ApplicationContext private val context: Context
) : DataResetRepository {

    override suspend fun resetAllData() {
        // Stop active walks & foreground step tracking first so nothing writes back mid-reset
        walkSessionManager.forceReset()
        stepCounterManager.resetForDataWipe()
        stepStateStore.clear()

        withContext(Dispatchers.IO) { database.clearAllTables() }
        userPreferencesRepository.resetExceptLanguage()
        context.getSharedPreferences(CatRepositoryImpl.PET_PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().apply()
        catRepository.initializeCat()
        userProfileRepository.initializeProfileIfNeeded()
        WidgetUpdater.refreshFromStorage(context)
    }
}
