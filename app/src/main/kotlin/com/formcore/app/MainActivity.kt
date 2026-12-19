package com.formcore.app

import android.graphics.Color
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.app.ui.FormLaunchGate
import com.formcore.core.data.AppForegroundState
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormThemeAccent
import com.formcore.core.designsystem.applyRefreshRateMode
import com.formcore.core.designsystem.currentDisplayCompat
import com.formcore.core.designsystem.inspectRefreshRateCapabilities
import com.formcore.core.designsystem.resolveDisplayMode
import com.formcore.core.model.AccentColorMode
import com.formcore.core.model.TextSizeMode
import com.formcore.core.model.ThemeMode
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        mainViewModel.persistedSettings.value?.let { loaded ->
            applyPreferredRefreshRate(loaded.refreshRateHz)
        }

        setContent {
            val onboardingState by mainViewModel.onboardingLaunchState.collectAsStateWithLifecycle()
            val settings by mainViewModel.appSettings.collectAsStateWithLifecycle()
            val persistedSettings by mainViewModel.persistedSettings.collectAsStateWithLifecycle()
            val reducedMotion by mainViewModel.isReducedMotion.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (settings.theme) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }
            val accent = when (settings.accentColor) {
                AccentColorMode.EMERALD -> FormThemeAccent.EMERALD
                AccentColorMode.MINT -> FormThemeAccent.MINT
                AccentColorMode.AMBER -> FormThemeAccent.AMBER
            }
            val fontScale = when (settings.textSize) {
                TextSizeMode.COMPACT -> 0.92f
                TextSizeMode.NORMAL -> 1.0f
                TextSizeMode.LARGE -> 1.12f
            }

            LaunchedEffect(persistedSettings?.refreshRateHz) {
                val loaded = persistedSettings ?: return@LaunchedEffect
                applyPreferredRefreshRate(loaded.refreshRateHz)
            }

            LaunchedEffect(darkTheme) {
                val style = if (darkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            FormTheme(
                reducedMotion = reducedMotion,
                darkTheme = darkTheme,
                accent = accent,
                fontScale = fontScale,
            ) {
                FormLaunchGate(launchState = onboardingState)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppForegroundState.isForeground = true
    }

    override fun onStop() {
        AppForegroundState.isForeground = false
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        val preferredHz = mainViewModel.persistedSettings.value?.refreshRateHz ?: return
        applyPreferredRefreshRate(preferredHz)
    }

    private fun applyPreferredRefreshRate(preferredHz: Int) {
        val display = currentDisplayCompat() ?: return
        val capabilities = runCatching { display.inspectRefreshRateCapabilities() }.getOrNull() ?: return
        val effectiveHz = if (preferredHz != 0 && !capabilities.supportsHz(preferredHz)) {
            mainViewModel.resetUnsupportedRefreshRate()
            0
        } else {
            preferredHz
        }
        applyRefreshRate(display.resolveDisplayMode(effectiveHz))
    }

    private fun applyRefreshRate(mode: Display.Mode?) {
        applyRefreshRateMode(mode)
    }
}
