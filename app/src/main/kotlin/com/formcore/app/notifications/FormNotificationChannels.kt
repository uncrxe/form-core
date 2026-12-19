package com.formcore.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.formcore.core.domain.ReminderScheduleCalculator

object FormNotificationChannels {
    fun ensureCreated(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val workoutChannel = NotificationChannel(
            ReminderScheduleCalculator.CHANNEL_WORKOUT_REMINDERS,
            "Силовые тренировки",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Напоминания о запланированных силовых тренировках"
        }

        val activityChannel = NotificationChannel(
            ReminderScheduleCalculator.CHANNEL_SCHEDULED_ACTIVITY_REMINDERS,
            "Спорт и расписание",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Напоминания о запланированных спортивных активностях"
        }

        val restTimerChannel = NotificationChannel(
            CHANNEL_REST_TIMER,
            "Таймер отдыха",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Уведомления об окончании отдыха между подходами"
            enableVibration(false)
            setSound(null, null)
        }

        manager.createNotificationChannel(workoutChannel)
        manager.createNotificationChannel(activityChannel)
        manager.createNotificationChannel(restTimerChannel)
    }

    const val CHANNEL_REST_TIMER = "rest_timer"
}
