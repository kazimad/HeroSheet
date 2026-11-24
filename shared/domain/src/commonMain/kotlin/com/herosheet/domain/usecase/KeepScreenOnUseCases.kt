package com.herosheet.domain.usecase

import com.herosheet.domain.settings.AppSettings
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
