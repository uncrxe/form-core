package com.formcore.app

import android.app.Application
import com.formcore.app.notifications.FormNotificationChannels
import com.formcore.core.data.ReminderCoordinator
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class FormApplication : Application() {

    @Inject
    lateinit var reminderCoordinator: Lazy<ReminderCoordinator>

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            FormNotificationChannels.ensureCreated(this@FormApplication)
            reminderCoordinator.get().syncScheduledReminders()
        }
    }
}
