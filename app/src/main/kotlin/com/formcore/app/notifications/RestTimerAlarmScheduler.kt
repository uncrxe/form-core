package com.formcore.app.notifications

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import com.formcore.core.data.RestTimerAlertScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RestTimerAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : RestTimerAlertScheduler {

    override fun scheduleRestTimer(
        endTimestampMs: Long,
        exerciseName: String,
        vibrate: Boolean,
        sound: Boolean,
    ) {
        val delayMs = endTimestampMs - System.currentTimeMillis()
        if (delayMs <= 0L) {
            cancelRestTimer()
            return
        }
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = buildReceiverPendingIntent(
            exerciseName = exerciseName,
            vibrate = vibrate,
            sound = sound,
        )
        val triggerAtElapsed = SystemClock.elapsedRealtime() + delayMs

        runCatching {
            val canUseExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                alarmManager.canScheduleExactAlarms()
            if (canUseExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsed,
                    pendingIntent,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsed,
                    pendingIntent,
                )
            }
        }
    }

    override fun cancelRestTimer() {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, RestTimerAlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (alarmManager != null && pendingIntent != null) {
            runCatching { alarmManager.cancel(pendingIntent) }
            pendingIntent.cancel()
        }
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }

    private fun buildReceiverPendingIntent(
        exerciseName: String,
        vibrate: Boolean,
        sound: Boolean,
    ): PendingIntent {
        val intent = Intent(context, RestTimerAlarmReceiver::class.java).apply {
            action = ACTION_REST_TIMER_FINISHED
            putExtra(EXTRA_EXERCISE_NAME, exerciseName)
            putExtra(EXTRA_VIBRATE, vibrate)
            putExtra(EXTRA_SOUND, sound)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_REST_TIMER_FINISHED = "com.formcore.app.ACTION_REST_TIMER_FINISHED"
        const val EXTRA_EXERCISE_NAME = "extra_exercise_name"
        const val EXTRA_VIBRATE = "extra_vibrate"
        const val EXTRA_SOUND = "extra_sound"
        const val NOTIFICATION_ID = 4201
        private const val REQUEST_CODE = 4201
    }
}
