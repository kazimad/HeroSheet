package com.herosheet.domain.settings

import kotlinx.coroutines.flow.Flow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** UI languages (ADR-029). Game content from packs stays in the pack's language. */
enum class AppLanguage(
    val tag: String,
) {
    ENGLISH("en"),
    RUSSIAN("ru"),
    ;

    companion object {
        /** The supported language for a BCP-47 tag or locale string ("ru", "ru-RU", "ru_RU"); English otherwise. */
        fun fromTag(tag: String?): AppLanguage {
            val primary =
                tag
                    .orEmpty()
                    .substringBefore('-')
                    .substringBefore('_')
                    .lowercase()
            return entries.firstOrNull { it.tag == primary } ?: ENGLISH
        }
    }
}

/** Local, non-content app settings. Implemented in the data layer. */
interface AppSettings {
    /** Keep the screen awake while the app is in the foreground. Default: true. */
    val keepScreenOn: Flow<Boolean>

    /** Colour theme. Default: follow the system. */
    val themeMode: Flow<ThemeMode>

    /** The character whose sheet was opened last; the app starts there. Null = none. */
    val lastCharacterId: Flow<String?>

    /** In-app UI language override. Null (the default) = follow the system language. */
    val language: Flow<AppLanguage?>

    suspend fun setKeepScreenOn(enabled: Boolean)

    suspend fun setLastCharacterId(id: String?)

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setLanguage(language: AppLanguage?)
}
