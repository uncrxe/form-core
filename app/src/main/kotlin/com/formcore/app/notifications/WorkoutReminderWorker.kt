package com.formcore.app.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.formcore.app.MainActivity
import com.formcore.app.R
import com.formcore.core.data.ReminderScheduleInputProvider
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.ReminderScheduleCalculator
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

class WorkoutReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerEntryPoint {
        fun scheduleInputProvider(): ReminderScheduleInputProvider
        fun workManagerReminderCoordinator(): WorkManagerReminderCoordinator
    }

    override suspend fun doWork(): Result {
        FormNotificationChannels.ensureCreated(applicationContext)
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            WorkerEntryPoint::class.java,
        )
        val input = runCatching {
            entryPoint.scheduleInputProvider().readScheduleInput()
        }.getOrNull() ?: return Result.success()

        val nowZdt = ZonedDateTime.now()
        val today = LocalDate.now()
        val todayIso = DateUtils.formatLocalIsoDate(today)
        val scheduledDateIso = inputData.getString(KEY_SCHEDULED_DATE)
        val targetTime = ReminderScheduleCalculator.parseReminderTime(input.settings.reminderTime)
        val targetTodayZdt = ZonedDateTime.of(today, targetTime, nowZdt.zone)
        val secondsBeforeTarget = Duration.between(nowZdt, targetTodayZdt).seconds
        val isDueWindow = scheduledDateIso == todayIso && secondsBeforeTarget <= 60L

        var postedForToday = false
        if (isDueWindow && hasNotificationPermission()) {
            val due = ReminderScheduleCalculator.evaluateDueReminderForDate(
                date = today,
                settings = input.settings,
                weeklySchedule = input.weeklySchedule,
                workoutSessions = input.workoutSessions,
                sportSessions = input.sportSessions,
                nowEpochMillis = nowZdt.toInstant().toEpochMilli(),
                triggerZdt = nowZdt,
            )
            if (due != null) {
                postReminderNotification(
                    channelId = due.channelId,
                    notificationId = NOTIFICATION_ID_BASE + due.kind.ordinal,
                    title = due.title,
                    body = due.body,
                )
                postedForToday = true
            }
        }

        val nextAnchor = if (postedForToday && nowZdt.isBefore(targetTodayZdt)) {
            targetTodayZdt.plusSeconds(1)
        } else {
            nowZdt
        }
        entryPoint.workManagerReminderCoordinator().syncScheduledRemindersFrom(nextAnchor)
        return Result.success()
    }

    private fun hasNotificationPermission(): Boolean {
        val notificationManager = NotificationManagerCompat.from(applicationContext)
        if (!notificationManager.areNotificationsEnabled()) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun postReminderNotification(
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
    ) {
        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_form_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        try {
            NotificationManagerCompat.from(applicationContext).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission may be revoked right before notify; safely ignore
        }
    }

    companion object {
        const val KEY_SCHEDULED_DATE = "scheduled_date_iso"
        private const val NOTIFICATION_ID_BASE = 4100
    }
}
