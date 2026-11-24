package com.herosheet.domain

import com.herosheet.domain.settings.AppSettings
import com.herosheet.domain.usecase.ObserveKeepScreenOn
import com.herosheet.domain.usecase.SetKeepScreenOn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KeepScreenOnUseCasesTest {
    private class FakeSettings : AppSettings {
        val state = MutableStateFlow(true)
        override val keepScreenOn = state

        override suspend fun setKeepScreenOn(enabled: Boolean) {
            state.value = enabled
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
}
