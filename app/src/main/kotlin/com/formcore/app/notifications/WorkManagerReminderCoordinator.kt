package com.formcore.app.notifications

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.formcore.core.data.ReminderCoordinator
import com.formcore.core.data.ReminderScheduleInputProvider
import com.formcore.core.domain.ReminderScheduleCalculator
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkManagerReminderCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scheduleInputProvider: ReminderScheduleInputProvider,
) : ReminderCoordinator {

    override suspend fun syncScheduledReminders() {
        syncScheduledRemindersFrom(ZonedDateTime.now())
    }

    suspend fun syncScheduledRemindersFrom(fromNow: ZonedDateTime) {
        FormNotificationChannels.ensureCreated(context)
        val input = runCatching { scheduleInputProvider.readScheduleInput() }.getOrNull() ?: return
        val planned = ReminderScheduleCalculator.computeNextReminder(
            now = fromNow,
            settings = input.settings,
            weeklySchedule = input.weeklySchedule,
            workoutSessions = input.workoutSessions,
            sportSessions = input.sportSessions,
        )

        runCatching {
            val workManager = WorkManager.getInstance(context)
            if (planned == null) {
                workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            } else {
                val request = OneTimeWorkRequestBuilder<WorkoutReminderWorker>()
                    .setInitialDelay(planned.delayMillis, TimeUnit.MILLISECONDS)
                    .setInputData(
                        workDataOf(
                            WorkoutReminderWorker.KEY_SCHEDULED_DATE to planned.scheduledDateIso,
                        ),
                    )
                    .build()
                workManager.enqueueUniqueWork(
                    UNIQUE_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request,
                )
            }
        }
    }

    override suspend fun cancelAllReminders() {
        runCatching {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }

    private companion object {
        const val UNIQUE_WORK_NAME = "form_core_next_workout_reminder"
    }
}
