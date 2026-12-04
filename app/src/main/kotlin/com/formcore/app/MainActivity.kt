package com.formcore.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.app.ui.FormAppRoot
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.model.TextSizeMode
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
            val fontScale = when (settings.textSize) {
                TextSizeMode.COMPACT -> 0.92f
                TextSizeMode.NORMAL -> 1.0f
                TextSizeMode.LARGE -> 1.12f
            }

            FormTheme(
                reducedMotion = reducedMotion,
                fontScale = fontScale,
            ) {
                FormAppRoot()
            }
        }
    }
}
