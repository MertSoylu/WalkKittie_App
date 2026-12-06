package com.mert.paticat.di

import com.mert.paticat.data.repository.CatRepositoryImpl
import com.mert.paticat.data.repository.CosmeticRepositoryImpl
import com.mert.paticat.data.repository.DataResetRepositoryImpl
import com.mert.paticat.data.repository.FishLogRepositoryImpl
import com.mert.paticat.data.repository.HealthRepositoryImpl
import com.mert.paticat.data.repository.ShopRepositoryImpl
import com.mert.paticat.data.repository.UserProfileRepositoryImpl
import com.mert.paticat.data.repository.WalkSessionRepositoryImpl
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.CosmeticRepository
import com.mert.paticat.domain.repository.DataResetRepository
import com.mert.paticat.domain.repository.FishLogRepository
import com.mert.paticat.domain.repository.HealthRepository
import com.mert.paticat.domain.repository.ShopRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import com.mert.paticat.domain.repository.WalkSessionRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module for repository bindings.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindCatRepository(
        catRepositoryImpl: CatRepositoryImpl
    ): CatRepository

    @Binds
    @Singleton
    abstract fun bindHealthRepository(
        healthRepositoryImpl: HealthRepositoryImpl
    ): HealthRepository

    @Binds
    @Singleton
    abstract fun bindShopRepository(
        shopRepositoryImpl: ShopRepositoryImpl
    ): ShopRepository

    @Binds
    @Singleton
    abstract fun bindUserProfileRepository(
        userProfileRepositoryImpl: UserProfileRepositoryImpl
    ): UserProfileRepository

    @Binds
    @Singleton
    abstract fun bindDataResetRepository(
        dataResetRepositoryImpl: DataResetRepositoryImpl
    ): DataResetRepository

    @Binds
    @Singleton
    abstract fun bindWalkSessionRepository(
        walkSessionRepositoryImpl: WalkSessionRepositoryImpl
    ): WalkSessionRepository

    @Binds
    @Singleton
    abstract fun bindCosmeticRepository(
        cosmeticRepositoryImpl: CosmeticRepositoryImpl
    ): CosmeticRepository

    @Binds
    @Singleton
    abstract fun bindFishLogRepository(
        fishLogRepositoryImpl: FishLogRepositoryImpl
    ): FishLogRepository
}
