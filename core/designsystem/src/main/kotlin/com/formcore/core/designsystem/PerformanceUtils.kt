package com.formcore.core.designsystem

import android.app.ActivityManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

object PerformanceTier {
    fun detectIsWeakDevice(context: Context): Boolean {
        return try {
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memoryInfo = ActivityManager.MemoryInfo()
            activityManager?.getMemoryInfo(memoryInfo)
            val totalMemoryGb = memoryInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
            val cores = Runtime.getRuntime().availableProcessors()
            // Detect budget/mid-range hardware such as Helio G81 / Mali-G52 (<= 4 cores or <= 6GB RAM or low RAM device)
            cores <= 4 || totalMemoryGb <= 6.0 || (activityManager?.isLowRamDevice() == true)
        } catch (e: Exception) {
            false
        }
    }
}

val LocalIsWeakDevice = staticCompositionLocalOf { false }

@Composable
fun rememberWeakDeviceFlag(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        PerformanceTier.detectIsWeakDevice(context)
    }
}
