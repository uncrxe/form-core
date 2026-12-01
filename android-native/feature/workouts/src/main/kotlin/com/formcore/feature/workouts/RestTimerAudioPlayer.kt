package com.formcore.feature.workouts

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember

class RestTimerAudioPlayer {
    private var toneGenerator: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
    } catch (_: RuntimeException) {
        null
    }

    fun playTimerFinishedChime() {
        val generator = toneGenerator ?: return
        try {
            generator.startTone(ToneGenerator.TONE_PROP_BEEP2, 240)
        } catch (_: RuntimeException) {
            // Audio HAL unavailable on some headless environments
        }
    }

    fun release() {
        try {
            toneGenerator?.release()
        } catch (_: RuntimeException) {
            // Ignore cleanup errors
        } finally {
            toneGenerator = null
        }
    }
}

@Composable
fun rememberRestTimerAudioPlayer(): RestTimerAudioPlayer {
    val player = remember { RestTimerAudioPlayer() }
    DisposableEffect(player) {
        onDispose {
            player.release()
        }
    }
    return player
}
