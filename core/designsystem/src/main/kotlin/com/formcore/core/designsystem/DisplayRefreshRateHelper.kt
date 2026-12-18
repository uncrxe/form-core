package com.formcore.core.designsystem

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

data class DisplayModeSpec(
    val modeId: Int,
    val physicalWidth: Int,
    val physicalHeight: Int,
    val refreshRateHz: Float,
)

@Immutable
data class RefreshRateCapabilities(
    val supportedRatesHz: List<Int> = emptyList(),
    val maxRateHz: Int = 60,
    val currentModeWidth: Int = 0,
    val currentModeHeight: Int = 0,
) {
    val isMultiRefreshRateSupported: Boolean
        get() = supportedRatesHz.size > 1

    fun supportsHz(hz: Int): Boolean = hz in supportedRatesHz
}

object DisplayRefreshRateResolver {

    fun filterSameResolutionModes(
        modes: List<DisplayModeSpec>,
        currentWidth: Int,
        currentHeight: Int,
    ): List<DisplayModeSpec> {
        if (modes.isEmpty()) return emptyList()
        if (currentWidth <= 0 || currentHeight <= 0) return modes
        val filtered = modes.filter {
            it.physicalWidth == currentWidth && it.physicalHeight == currentHeight
        }
        return filtered.ifEmpty { modes }
    }

    fun extractUniqueSortedRatesHz(sameResModes: List<DisplayModeSpec>): List<Int> =
        sameResModes
            .map { it.refreshRateHz.roundToInt() }
            .filter { it > 0 }
            .distinct()
            .sorted()

    fun resolveTargetMode(
        sameResModes: List<DisplayModeSpec>,
        preferredHz: Int,
    ): DisplayModeSpec? {
        if (sameResModes.isEmpty()) return null
        if (preferredHz <= 0) {
            return sameResModes.maxByOrNull { it.refreshRateHz }
        }
        return sameResModes
            .filter { it.refreshRateHz.roundToInt() == preferredHz }
            .maxByOrNull { it.refreshRateHz }
    }

    fun normalizeSavedRefreshRateHz(
        savedHz: Int,
        supportedRatesHz: List<Int>,
    ): Int {
        if (savedHz <= 0) return 0
        if (supportedRatesHz.isEmpty()) return 0
        return if (savedHz in supportedRatesHz) savedHz else 0
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun Activity.currentDisplayCompat(): Display? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching { display }.getOrNull()?.let { return it }
    }
    @Suppress("DEPRECATION")
    return runCatching { windowManager?.defaultDisplay }.getOrNull()
}

fun Context.currentDisplayCompat(): Display? {
    findActivity()?.currentDisplayCompat()?.let { return it }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching { display }.getOrNull()?.let { return it }
    }
    val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return null
    return runCatching { dm.getDisplay(Display.DEFAULT_DISPLAY) }.getOrNull()
}

fun Display.supportedSameResolutionModes(): List<Display.Mode> {
    val activeMode = mode
    val allModes = supportedModes.toList()
    if (allModes.isEmpty()) return listOf(activeMode)
    val sameResolution = allModes.filter {
        it.physicalWidth == activeMode.physicalWidth &&
            it.physicalHeight == activeMode.physicalHeight
    }
    return sameResolution.ifEmpty { listOf(activeMode) }
}

fun Display.inspectRefreshRateCapabilities(): RefreshRateCapabilities {
    val activeMode = mode
    val sameResSpecs = supportedSameResolutionModes().map {
        DisplayModeSpec(
            modeId = it.modeId,
            physicalWidth = it.physicalWidth,
            physicalHeight = it.physicalHeight,
            refreshRateHz = it.refreshRate,
        )
    }
    val sortedRates = DisplayRefreshRateResolver.extractUniqueSortedRatesHz(sameResSpecs)
    val fallbackRate = activeMode.refreshRate.roundToInt().coerceAtLeast(60)
    val finalRates = sortedRates.ifEmpty { listOf(fallbackRate) }
    return RefreshRateCapabilities(
        supportedRatesHz = finalRates,
        maxRateHz = finalRates.maxOrNull() ?: fallbackRate,
        currentModeWidth = activeMode.physicalWidth,
        currentModeHeight = activeMode.physicalHeight,
    )
}

fun Context.getRefreshRateCapabilities(): RefreshRateCapabilities {
    val display = currentDisplayCompat() ?: return RefreshRateCapabilities()
    return runCatching { display.inspectRefreshRateCapabilities() }
        .getOrElse { RefreshRateCapabilities() }
}

fun Display.resolveDisplayMode(preferredHz: Int): Display.Mode? {
    val sameResModes = supportedSameResolutionModes()
    if (sameResModes.isEmpty()) return null
    val specs = sameResModes.map {
        DisplayModeSpec(
            modeId = it.modeId,
            physicalWidth = it.physicalWidth,
            physicalHeight = it.physicalHeight,
            refreshRateHz = it.refreshRate,
        )
    }
    val chosenSpec = DisplayRefreshRateResolver.resolveTargetMode(specs, preferredHz)
        ?: DisplayRefreshRateResolver.resolveTargetMode(specs, 0)
        ?: return sameResModes.maxByOrNull { it.refreshRate }
    return sameResModes.firstOrNull { it.modeId == chosenSpec.modeId }
        ?: sameResModes.maxByOrNull { it.refreshRate }
}

fun Activity.applyRefreshRateMode(mode: Display.Mode?) {
    if (mode == null) return
    val layoutParams = window.attributes
    var changed = false
    if (layoutParams.preferredDisplayModeId != mode.modeId) {
        layoutParams.preferredDisplayModeId = mode.modeId
        changed = true
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        if (layoutParams.preferredRefreshRate != mode.refreshRate) {
            layoutParams.preferredRefreshRate = mode.refreshRate
            changed = true
        }
    }
    if (changed) {
        window.attributes = layoutParams
    }
}
