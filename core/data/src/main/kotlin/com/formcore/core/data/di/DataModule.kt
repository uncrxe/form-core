package com.formcore.core.data.di

import com.formcore.core.data.DefaultAnatomyRepository
import com.formcore.core.data.DefaultOnboardingRepository
import com.formcore.core.data.DefaultOverviewRepository
import com.formcore.core.data.DefaultProfileRepository
import com.formcore.core.data.DefaultReminderScheduleInputProvider
import com.formcore.core.data.DefaultSettingsRepository
import com.formcore.core.data.DefaultStatisticsRepository
import com.formcore.core.data.DefaultTimeProvider
import com.formcore.core.data.DefaultWorkoutsRepository
import com.formcore.core.data.LocalProfileAvatarStorage
import com.formcore.core.data.ReminderScheduleInputProvider
import com.formcore.core.datastore.AnatomyPreferencesGateway
import com.formcore.core.datastore.FormPreferencesDataStore
import com.formcore.core.datastore.OnboardingPreferencesGateway
import com.formcore.core.datastore.ProfilePreferencesGateway
import com.formcore.core.datastore.ProgramPlansPreferencesGateway
import com.formcore.core.datastore.WorkoutsPreferencesGateway
import com.formcore.core.domain.AnatomyRepository
import com.formcore.core.domain.OnboardingRepository
import com.formcore.core.domain.OverviewRepository
import com.formcore.core.domain.ProfileAvatarStorage
import com.formcore.core.domain.ProfileRepository
import com.formcore.core.domain.SettingsRepository
import com.formcore.core.domain.StatisticsRepository
import com.formcore.core.domain.TimeProvider
import com.formcore.core.domain.WorkoutsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    abstract fun bindTimeProvider(impl: DefaultTimeProvider): TimeProvider

    @Binds
    abstract fun bindOverviewRepository(impl: DefaultOverviewRepository): OverviewRepository

    @Binds
    abstract fun bindSettingsRepository(impl: DefaultSettingsRepository): SettingsRepository

    @Binds
    abstract fun bindWorkoutsRepository(impl: DefaultWorkoutsRepository): WorkoutsRepository

    @Binds
    abstract fun bindAnatomyRepository(impl: DefaultAnatomyRepository): AnatomyRepository

    @Binds
    abstract fun bindStatisticsRepository(impl: DefaultStatisticsRepository): StatisticsRepository

    @Binds
    abstract fun bindProfileRepository(impl: DefaultProfileRepository): ProfileRepository

    @Binds
    abstract fun bindProfileAvatarStorage(impl: LocalProfileAvatarStorage): ProfileAvatarStorage

    @Binds
    abstract fun bindOnboardingRepository(impl: DefaultOnboardingRepository): OnboardingRepository

    @Binds
    abstract fun bindReminderScheduleInputProvider(
        impl: DefaultReminderScheduleInputProvider,
    ): ReminderScheduleInputProvider

    @Binds
    abstract fun bindWorkoutsPreferencesGateway(impl: FormPreferencesDataStore): WorkoutsPreferencesGateway

    @Binds
    abstract fun bindAnatomyPreferencesGateway(impl: FormPreferencesDataStore): AnatomyPreferencesGateway

    @Binds
    abstract fun bindProgramPlansPreferencesGateway(impl: FormPreferencesDataStore): ProgramPlansPreferencesGateway

    @Binds
    abstract fun bindProfilePreferencesGateway(impl: FormPreferencesDataStore): ProfilePreferencesGateway

    @Binds
    abstract fun bindOnboardingPreferencesGateway(impl: FormPreferencesDataStore): OnboardingPreferencesGateway
}
