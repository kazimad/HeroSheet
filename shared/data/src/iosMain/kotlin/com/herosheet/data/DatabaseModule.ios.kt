package com.herosheet.data.di

import androidx.room.Room
import com.herosheet.data.BundleContentSource
import com.herosheet.data.content.ContentSource
import com.herosheet.data.db.HeroSheetDatabase
import com.herosheet.data.db.buildHeroSheetDatabase
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformDatabaseModule(): Module =
    module {
        single<ContentSource> { BundleContentSource() }
        single<HeroSheetDatabase> {
            buildHeroSheetDatabase(Room.databaseBuilder<HeroSheetDatabase>(name = get<PlatformPaths>().databasePath))
        }
    }
