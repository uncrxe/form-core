package com.formcore.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.data.SettingsRepository
import com.formcore.core.model.AnimationMode
import com.formcore.core.model.AppSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
) : ViewModel() {

    val appSettings: StateFlow<AppSettings> = settingsRepository.observeSettings()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AppSettings(),
        )

    val isReducedMotion: StateFlow<Boolean> = appSettings
        .map { settings ->
            settings.reducedMotion || settings.animationMode != AnimationMode.FULL
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = false,
        )
}
