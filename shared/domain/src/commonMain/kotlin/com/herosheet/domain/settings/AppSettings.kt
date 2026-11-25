package com.herosheet.domain.settings

import kotlinx.coroutines.flow.Flow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Local, non-content app settings. Implemented in the data layer. */
interface AppSettings {
    /** Keep the screen awake while the app is in the foreground. Default: true. */
    val keepScreenOn: Flow<Boolean>

    /** Colour theme. Default: follow the system. */
    val themeMode: Flow<ThemeMode>

    /** The character whose sheet was opened last; the app starts there. Null = none. */
    val lastCharacterId: Flow<String?>

    suspend fun setKeepScreenOn(enabled: Boolean)

    suspend fun setLastCharacterId(id: String?)

    suspend fun setThemeMode(mode: ThemeMode)
}
