package com.herosheet.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.herosheet.domain.settings.ThemeMode
import com.herosheet.domain.usecase.ObserveKeepScreenOn
import com.herosheet.domain.usecase.ObserveThemeMode
import com.herosheet.domain.usecase.SetKeepScreenOn
import com.herosheet.domain.usecase.SetThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val keepScreenOn: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

class SettingsViewModel(
    observeKeepScreenOn: ObserveKeepScreenOn,
    private val setKeepScreenOn: SetKeepScreenOn,
    observeThemeMode: ObserveThemeMode,
    private val setThemeMode: SetThemeMode,
) : ViewModel() {
    val state: StateFlow<SettingsUiState> =
        combine(observeKeepScreenOn(), observeThemeMode()) { keepOn, theme -> SettingsUiState(keepOn, theme) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUiState())

    fun onThemeModeChanged(mode: ThemeMode) {
        viewModelScope.launch { setThemeMode(mode) }
    }

    fun onKeepScreenOnChanged(enabled: Boolean) {
        viewModelScope.launch { setKeepScreenOn(enabled) }
    }
}
