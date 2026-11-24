package com.herosheet.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.herosheet.domain.usecase.ObserveKeepScreenOn
import com.herosheet.domain.usecase.SetKeepScreenOn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val keepScreenOn: Boolean = true,
)

class SettingsViewModel(
    observeKeepScreenOn: ObserveKeepScreenOn,
    private val setKeepScreenOn: SetKeepScreenOn,
) : ViewModel() {
    val state: StateFlow<SettingsUiState> =
        observeKeepScreenOn()
            .map { SettingsUiState(keepScreenOn = it) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUiState())

    fun onKeepScreenOnChanged(enabled: Boolean) {
        viewModelScope.launch { setKeepScreenOn(enabled) }
    }
}
