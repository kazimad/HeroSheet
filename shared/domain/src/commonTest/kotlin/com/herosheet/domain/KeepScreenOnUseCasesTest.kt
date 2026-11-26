package com.herosheet.domain

import com.herosheet.domain.settings.AppLanguage
import com.herosheet.domain.settings.AppSettings
import com.herosheet.domain.settings.ThemeMode
import com.herosheet.domain.usecase.ObserveKeepScreenOn
import com.herosheet.domain.usecase.ObserveThemeMode
import com.herosheet.domain.usecase.SetKeepScreenOn
import com.herosheet.domain.usecase.SetThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KeepScreenOnUseCasesTest {
    private class FakeSettings : AppSettings {
        val state = MutableStateFlow(true)
        override val keepScreenOn = state

        val theme = MutableStateFlow(ThemeMode.SYSTEM)
        override val themeMode = theme

        override val lastCharacterId = MutableStateFlow<String?>(null)
        override val language = MutableStateFlow<AppLanguage?>(null)

        override suspend fun setLanguage(language: AppLanguage?) {
            this.language.value = language
        }

        override suspend fun setLastCharacterId(id: String?) {
            lastCharacterId.value = id
        }

        override suspend fun setKeepScreenOn(enabled: Boolean) {
            state.value = enabled
        }

        override suspend fun setThemeMode(mode: ThemeMode) {
            theme.value = mode
        }
    }

    @Test
    fun defaultIsOnAndCanBeToggled() =
        runTest {
            val settings = FakeSettings()
            assertTrue(ObserveKeepScreenOn(settings)().first())
            SetKeepScreenOn(settings)(false)
            assertFalse(ObserveKeepScreenOn(settings)().first())
        }

    @Test
    fun themeDefaultsToSystemAndCanBeChanged() =
        runTest {
            val settings = FakeSettings()
            assertEquals(ThemeMode.SYSTEM, ObserveThemeMode(settings)().first())
            SetThemeMode(settings)(ThemeMode.DARK)
            assertEquals(ThemeMode.DARK, ObserveThemeMode(settings)().first())
        }
}
