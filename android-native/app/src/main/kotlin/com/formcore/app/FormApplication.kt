package com.formcore.app

import android.app.Application
import com.formcore.app.notifications.FormNotificationChannels
import com.formcore.core.data.ReminderCoordinator
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class FormApplication : Application() {

    @Inject
    lateinit var reminderCoordinator: ReminderCoordinator

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        FormNotificationChannels.ensureCreated(this)
        applicationScope.launch {
            reminderCoordinator.syncScheduledReminders()
        }
    }
}
