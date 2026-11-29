package com.formcore.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.app.ui.FormAppRoot
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormThemeAccent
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

        setContent {
            val settings by mainViewModel.appSettings.collectAsStateWithLifecycle()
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

            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )
            }

            FormTheme(
                reducedMotion = reducedMotion,
                darkTheme = darkTheme,
                accent = accent,
                fontScale = fontScale,
            ) {
                FormAppRoot()
            }
        }
    }
}
