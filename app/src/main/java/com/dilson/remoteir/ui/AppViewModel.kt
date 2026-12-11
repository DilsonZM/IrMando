package com.dilson.remoteir.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.dilson.remoteir.AppContainer
import com.dilson.remoteir.data.preferences.AppSettings
import com.dilson.remoteir.core.display.RefreshRateMode
import com.dilson.remoteir.data.preferences.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** ViewModel global de preferencias y estado del motor IR. */
class AppViewModel(private val container: AppContainer) : ViewModel() {

    val settings: StateFlow<AppSettings> = container.settingsRepository.settings.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        AppSettings()
    )

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        container.settingsRepository.setThemeMode(mode)
    }

    fun setHaptics(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setHaptics(enabled)
    }

    fun setHapticStrength(value: Int) = viewModelScope.launch {
        container.settingsRepository.setHapticStrength(value)
    }

    fun setGridEnabled(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setGridEnabled(enabled)
    }

    fun setGridSize(dp: Int) = viewModelScope.launch {
        container.settingsRepository.setGridSize(dp)
    }

    fun setSnapToGrid(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setSnapToGrid(enabled)
    }

    fun setKeepScreenOn(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setKeepScreenOn(enabled)
    }

    fun setFullscreen(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setFullscreen(enabled)
    }

    fun setRefreshRateMode(mode: RefreshRateMode) = viewModelScope.launch {
        container.settingsRepository.setRefreshRateMode(mode)
    }

    fun setMediaNotification(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setMediaNotification(enabled)
    }

    fun setPerformanceMonitor(enabled: Boolean) = viewModelScope.launch {
        container.settingsRepository.setPerformanceMonitor(enabled)
    }

    fun setThemeColors(accent: Long, background: Long, surface: Long, button: Long, border: Long) =
        viewModelScope.launch {
            container.settingsRepository.setThemeColors(accent, background, surface, button, border)
        }

    fun irAvailability() = container.irManager.availability()

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer { AppViewModel(container) }
        }
    }
}
