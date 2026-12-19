package com.formcore.core.data

interface RestTimerAlertScheduler {
    fun scheduleRestTimer(
        endTimestampMs: Long,
        exerciseName: String,
        vibrate: Boolean,
        sound: Boolean,
    )

    fun cancelRestTimer()
}

object NoOpRestTimerAlertScheduler : RestTimerAlertScheduler {
    override fun scheduleRestTimer(
        endTimestampMs: Long,
        exerciseName: String,
        vibrate: Boolean,
        sound: Boolean,
    ) = Unit

    override fun cancelRestTimer() = Unit
}

object AppForegroundState {
    @Volatile
    var isForeground: Boolean = false
}
