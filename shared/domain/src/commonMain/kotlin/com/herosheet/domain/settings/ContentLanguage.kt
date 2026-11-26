package com.herosheet.domain.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The language pack content (names, descriptions, prompts) is shown in (ADR-030). The platform sets it to the UI
 * language it resolved (the system language or the in-app override); screens that show content reload when it changes.
 */
class ContentLanguage {
    private val mutable = MutableStateFlow(AppLanguage.ENGLISH)
    val current: StateFlow<AppLanguage> = mutable

    fun set(language: AppLanguage) {
        mutable.value = language
    }
}
