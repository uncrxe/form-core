package com.formcore.app.notifications

import com.formcore.core.data.ReminderCoordinator
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class NotificationsModule {
    @Binds
    @Singleton
    abstract fun bindReminderCoordinator(impl: WorkManagerReminderCoordinator): ReminderCoordinator
}
