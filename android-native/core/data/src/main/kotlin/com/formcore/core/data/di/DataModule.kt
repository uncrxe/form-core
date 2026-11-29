package com.formcore.core.data.di

import com.formcore.core.data.AnatomyRepository
import com.formcore.core.data.DefaultAnatomyRepository
import com.formcore.core.data.DefaultOverviewRepository
import com.formcore.core.data.DefaultSettingsRepository
import com.formcore.core.data.DefaultWorkoutsRepository
import com.formcore.core.data.OverviewRepository
import com.formcore.core.data.SettingsRepository
import com.formcore.core.data.WorkoutsRepository
import com.formcore.core.datastore.AnatomyPreferencesGateway
import com.formcore.core.datastore.FormPreferencesDataStore
import com.formcore.core.datastore.WorkoutsPreferencesGateway
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    abstract fun bindOverviewRepository(impl: DefaultOverviewRepository): OverviewRepository

    @Binds
    abstract fun bindSettingsRepository(impl: DefaultSettingsRepository): SettingsRepository

    @Binds
    abstract fun bindWorkoutsRepository(impl: DefaultWorkoutsRepository): WorkoutsRepository

    @Binds
    abstract fun bindAnatomyRepository(impl: DefaultAnatomyRepository): AnatomyRepository

    @Binds
    abstract fun bindWorkoutsPreferencesGateway(impl: FormPreferencesDataStore): WorkoutsPreferencesGateway

    @Binds
    abstract fun bindAnatomyPreferencesGateway(impl: FormPreferencesDataStore): AnatomyPreferencesGateway
}
