package com.formcore.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.formcore.core.domain.ReminderScheduleCalculator

object FormNotificationChannels {
    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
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

        manager.createNotificationChannel(workoutChannel)
        manager.createNotificationChannel(activityChannel)
    }
}
