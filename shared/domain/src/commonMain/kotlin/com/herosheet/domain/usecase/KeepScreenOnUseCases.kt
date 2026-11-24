package com.herosheet.domain.usecase

import com.herosheet.domain.settings.AppSettings
import com.herosheet.domain.settings.ThemeMode
import kotlinx.coroutines.flow.Flow

class ObserveKeepScreenOn(
    private val settings: AppSettings,
) {
    operator fun invoke(): Flow<Boolean> = settings.keepScreenOn
}

class SetKeepScreenOn(
    private val settings: AppSettings,
) {
    suspend operator fun invoke(enabled: Boolean) = settings.setKeepScreenOn(enabled)
}

class ObserveThemeMode(
    private val settings: AppSettings,
) {
    operator fun invoke(): Flow<ThemeMode> = settings.themeMode
}

class SetThemeMode(
    private val settings: AppSettings,
) {
    suspend operator fun invoke(mode: ThemeMode) = settings.setThemeMode(mode)
}
