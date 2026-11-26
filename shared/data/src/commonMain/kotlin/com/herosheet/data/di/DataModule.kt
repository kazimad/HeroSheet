package com.herosheet.data.di

import com.herosheet.data.character.RoomCharacterRepository
import com.herosheet.data.content.ContentImporter
import com.herosheet.data.content.RoomContentRepository
import com.herosheet.data.content.RoomPackRepository
import com.herosheet.data.db.HeroSheetDatabase
import com.herosheet.data.settings.DataStoreAppSettings
import com.herosheet.data.settings.createSettingsDataStore
import com.herosheet.domain.repository.CharacterRepository
import com.herosheet.domain.repository.ContentRepository
import com.herosheet.domain.repository.PackRepository
import com.herosheet.domain.settings.AppSettings
import com.herosheet.domain.settings.ContentLanguage
import org.koin.core.module.Module
import org.koin.dsl.module

/** [databaseFactory] is platform-specific (Android needs a Context), so apps provide it. */
expect fun platformDatabaseModule(): Module

val dataModule: Module =
    module {
        single<AppSettings> { DataStoreAppSettings(createSettingsDataStore(get<PlatformPaths>().settingsPath)) }
        single { get<HeroSheetDatabase>().contentPackDao() }
        single { get<HeroSheetDatabase>().characterDao() }
        single { get<HeroSheetDatabase>().contentDao() }
        single { ContentImporter(get(), get()) }
        single<CharacterRepository> { RoomCharacterRepository(get()) }
        single<PackRepository> { RoomPackRepository(get(), get(), get<ContentRepository>() as RoomContentRepository) }
        single { ContentLanguage() }
        single<ContentRepository> { RoomContentRepository(get(), get()) }
    }
