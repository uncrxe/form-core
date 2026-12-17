package com.formcore.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.domain.OnboardingRepository
import com.formcore.core.domain.SettingsRepository
import com.formcore.core.model.AnimationMode
import com.formcore.core.model.AppSettings
import com.formcore.core.model.OnboardingLaunchState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    onboardingRepository: OnboardingRepository,
) : ViewModel() {

    val onboardingLaunchState: StateFlow<OnboardingLaunchState> = onboardingRepository.launchState
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = OnboardingLaunchState.Loading,
        )

    val persistedSettings: StateFlow<AppSettings?> = settingsRepository.observeSettings()
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null,
        )

    val appSettings: StateFlow<AppSettings> = persistedSettings
        .map { it ?: AppSettings() }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AppSettings(),
        )

    val isReducedMotion: StateFlow<Boolean> = appSettings
        .map { settings ->
            settings.reducedMotion || settings.animationMode != AnimationMode.FULL
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = false,
        )

    fun resetUnsupportedRefreshRate() {
        viewModelScope.launch {
            settingsRepository.updateSettings { current ->
                if (current.refreshRateHz != 0) current.copy(refreshRateHz = 0) else current
            }
        }
    }
}
