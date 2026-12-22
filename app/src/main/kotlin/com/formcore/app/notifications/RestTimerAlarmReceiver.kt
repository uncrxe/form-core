package com.formcore.app.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.formcore.app.MainActivity
import com.formcore.app.R
import com.formcore.core.data.AppForegroundState

class RestTimerAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != RestTimerAlarmScheduler.ACTION_REST_TIMER_FINISHED) return
        // Foreground UI already triggers in-app VibrationEffect and ToneGenerator chime.
        if (AppForegroundState.isForeground) return

        val timerEndMs = intent.getLongExtra(RestTimerAlarmScheduler.EXTRA_TIMER_END_MS, -1L)
        if (timerEndMs > 0L && !markAlertDeliveredIfNew(timerEndMs)) return

        val exerciseName = intent.getStringExtra(RestTimerAlarmScheduler.EXTRA_EXERCISE_NAME).orEmpty()
        val vibrate = intent.getBooleanExtra(RestTimerAlarmScheduler.EXTRA_VIBRATE, true)
        val sound = intent.getBooleanExtra(RestTimerAlarmScheduler.EXTRA_SOUND, true)

        FormNotificationChannels.ensureCreated(context)

        if (vibrate) {
            triggerShortVibration(context)
        }
        if (sound) {
            playFallbackAlertSound(context)
        }

        if (!hasNotificationPermission(context)) return

        val body = if (exerciseName.isNotBlank()) {
            "Пора к следующему подходу: $exerciseName"
        } else {
            "Время отдыха истекло — можно начинать следующий подход."
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            RestTimerAlarmScheduler.NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, FormNotificationChannels.CHANNEL_REST_TIMER)
            .setSmallIcon(R.drawable.ic_form_notification)
            .setContentTitle("Отдых завершён")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setSilent(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(context)
                .notify(RestTimerAlarmScheduler.NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked before posting notification
        }
    }

    private fun triggerShortVibration(context: Context) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() != true) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(220L, VibrationEffect.DEFAULT_AMPLITUDE),
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(220L)
            }
        }
    }

    private fun playFallbackAlertSound(context: Context) {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) ?: return
            val ringtone = RingtoneManager.getRingtone(context, uri) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                ringtone.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            }
            ringtone.play()
        }
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    companion object {
        private val deliveredLock = Any()
        @Volatile
        private var lastDeliveredTimerEndMs: Long = -1L

        internal fun markAlertDeliveredIfNew(timerEndMs: Long): Boolean = synchronized(deliveredLock) {
            if (lastDeliveredTimerEndMs == timerEndMs) {
                false
            } else {
                lastDeliveredTimerEndMs = timerEndMs
                true
            }
        }

        internal fun resetDeliveredStateForTest() {
            synchronized(deliveredLock) {
                lastDeliveredTimerEndMs = -1L
            }
        }
    }
}
