package com.herosheet.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.herosheet.domain.settings.AppLanguage
import com.herosheet.domain.settings.ThemeMode
import com.herosheet.domain.usecase.ObserveKeepScreenOn
import com.herosheet.domain.usecase.ObserveLanguage
import com.herosheet.domain.usecase.ObserveThemeMode
import com.herosheet.domain.usecase.SetKeepScreenOn
import com.herosheet.domain.usecase.SetLanguage
import com.herosheet.domain.usecase.SetThemeMode
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val keepScreenOn: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** In-app language override; null = follow the system language. */
    val language: AppLanguage? = null,
)

@Inject
class SettingsViewModel(
    observeKeepScreenOn: ObserveKeepScreenOn,
    private val setKeepScreenOn: SetKeepScreenOn,
    observeThemeMode: ObserveThemeMode,
    private val setThemeMode: SetThemeMode,
    observeLanguage: ObserveLanguage,
    private val setLanguage: SetLanguage,
) : ViewModel() {
    val state: StateFlow<SettingsUiState> =
        combine(observeKeepScreenOn(), observeThemeMode(), observeLanguage()) { keepOn, theme, language ->
            SettingsUiState(keepOn, theme, language)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUiState())

    fun onThemeModeChanged(mode: ThemeMode) {
        viewModelScope.launch { setThemeMode(mode) }
    }

    fun onKeepScreenOnChanged(enabled: Boolean) {
        viewModelScope.launch { setKeepScreenOn(enabled) }
    }

    /** Null = follow the system language. */
    fun onLanguageChanged(language: AppLanguage?) {
        viewModelScope.launch { setLanguage(language) }
    }
}
