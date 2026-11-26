package com.herosheet.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.herosheet.domain.settings.AppLanguage
import com.herosheet.domain.settings.AppSettings
import com.herosheet.domain.settings.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import okio.Path.Companion.toPath

class DataStoreAppSettings(
    private val store: DataStore<Preferences>,
) : AppSettings {
    override val keepScreenOn: Flow<Boolean> = store.data.map { it[KEEP_SCREEN_ON] ?: true }

    override val themeMode: Flow<ThemeMode> =
        store.data.map { prefs -> ThemeMode.entries.firstOrNull { it.name == prefs[THEME_MODE] } ?: ThemeMode.SYSTEM }

    override val lastCharacterId: Flow<String?> = store.data.map { it[LAST_CHARACTER] }

    override val language: Flow<AppLanguage?> =
        store.data.map { prefs -> AppLanguage.entries.firstOrNull { it.tag == prefs[LANGUAGE] } }

    override suspend fun setLanguage(language: AppLanguage?) {
        store.edit { if (language == null) it.remove(LANGUAGE) else it[LANGUAGE] = language.tag }
    }

    override suspend fun setLastCharacterId(id: String?) {
        store.edit { if (id == null) it.remove(LAST_CHARACTER) else it[LAST_CHARACTER] = id }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[THEME_MODE] = mode.name }
    }

    override suspend fun setKeepScreenOn(enabled: Boolean) {
        store.edit { it[KEEP_SCREEN_ON] = enabled }
    }

    private companion object {
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_CHARACTER = stringPreferencesKey("last_character_id")
        val LANGUAGE = stringPreferencesKey("language")
    }
}

fun createSettingsDataStore(absolutePath: String): DataStore<Preferences> =
    PreferenceDataStoreFactory.createWithPath(produceFile = { absolutePath.toPath() })
