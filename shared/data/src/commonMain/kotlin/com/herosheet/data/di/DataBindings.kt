package com.herosheet.data.di

import com.herosheet.data.character.RoomCharacterRepository
import com.herosheet.data.content.RoomContentRepository
import com.herosheet.data.content.RoomPackRepository
import com.herosheet.data.db.CharacterDao
import com.herosheet.data.db.ContentDao
import com.herosheet.data.db.HeroSheetDatabase
import com.herosheet.data.settings.DataStoreAppSettings
import com.herosheet.data.settings.createSettingsDataStore
import com.herosheet.domain.repository.CharacterRepository
import com.herosheet.domain.repository.ContentRepository
import com.herosheet.domain.repository.PackRepository
import com.herosheet.domain.settings.AppSettings
import com.herosheet.domain.settings.ContentLanguage
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/** Data bindings common to all platforms. A platform graph adds the database, the bundled content and the paths. */
internal interface DataBindings {
    @Binds
    val RoomContentRepository.bindContent: ContentRepository

    @Binds
    val RoomPackRepository.bindPacks: PackRepository

    @Provides
    @SingleIn(AppScope::class)
    fun provideCharacters(dao: CharacterDao): CharacterRepository = RoomCharacterRepository(dao)

    @Provides
    @SingleIn(AppScope::class)
    fun provideSettings(paths: PlatformPaths): AppSettings =
        DataStoreAppSettings(createSettingsDataStore(paths.settingsPath))

    @Provides
    @SingleIn(AppScope::class)
    fun provideContentLanguage(): ContentLanguage = ContentLanguage()

    @Provides
    fun provideCharacterDao(database: HeroSheetDatabase): CharacterDao = database.characterDao()

    @Provides
    fun provideContentDao(database: HeroSheetDatabase): ContentDao = database.contentDao()
}
