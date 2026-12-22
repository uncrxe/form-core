package com.formcore.app

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.formcore.app.notifications.RestTimerAlarmReceiver
import com.formcore.app.notifications.RestTimerAlarmScheduler
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestTimerAlarmTest {

    private lateinit var context: Context
    private lateinit var scheduler: RestTimerAlarmScheduler

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        scheduler = RestTimerAlarmScheduler(context)
        RestTimerAlarmReceiver.resetDeliveredStateForTest()
        scheduler.cancelRestTimer()
    }

    @Test
    fun scheduleAndCancelRestTimer_matchesActionAndRemovesPendingIntent() {
        val endMs = System.currentTimeMillis() + 60_000L
        scheduler.scheduleRestTimer(
            endTimestampMs = endMs,
            exerciseName = "Жим лёжа",
            vibrate = true,
            sound = false,
        )

        val lookupIntent = Intent(context, RestTimerAlarmReceiver::class.java).apply {
            action = RestTimerAlarmScheduler.ACTION_REST_TIMER_FINISHED
        }
        val scheduledPendingIntent = PendingIntent.getBroadcast(
            context,
            4201,
            lookupIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        assertNotNull(scheduledPendingIntent)

        scheduler.cancelRestTimer()

        val cancelledPendingIntent = PendingIntent.getBroadcast(
            context,
            4201,
            lookupIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        assertNull(cancelledPendingIntent)
    }

    @Test
    fun scheduleRestTimer_withExpiredTimestamp_cancelsExistingAlarm() {
        val futureEndMs = System.currentTimeMillis() + 30_000L
        scheduler.scheduleRestTimer(
            endTimestampMs = futureEndMs,
            exerciseName = "Тяга",
            vibrate = true,
            sound = true,
        )

        val lookupIntent = Intent(context, RestTimerAlarmReceiver::class.java).apply {
            action = RestTimerAlarmScheduler.ACTION_REST_TIMER_FINISHED
        }
        assertNotNull(
            PendingIntent.getBroadcast(
                context,
                4201,
                lookupIntent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ),
        )

        scheduler.scheduleRestTimer(
            endTimestampMs = System.currentTimeMillis() - 1_000L,
            exerciseName = "Тяга",
            vibrate = true,
            sound = true,
        )

        assertNull(
            PendingIntent.getBroadcast(
                context,
                4201,
                lookupIntent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ),
        )
    }

    @Test
    fun receiverDeduplicatesSameTimerEndTimestamp_andAllowsNewTimer() {
        val firstEndMs = 1_700_000_000_000L
        val secondEndMs = 1_700_000_060_000L

        assertTrue(RestTimerAlarmReceiver.markAlertDeliveredIfNew(firstEndMs))
        assertFalse(RestTimerAlarmReceiver.markAlertDeliveredIfNew(firstEndMs))
        assertTrue(RestTimerAlarmReceiver.markAlertDeliveredIfNew(secondEndMs))
        assertFalse(RestTimerAlarmReceiver.markAlertDeliveredIfNew(secondEndMs))
    }
}
