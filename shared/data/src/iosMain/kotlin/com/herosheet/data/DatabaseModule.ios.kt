package com.herosheet.data.di

import androidx.room.Room
import com.herosheet.data.db.HeroSheetDatabase
import com.herosheet.data.db.buildHeroSheetDatabase
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformDatabaseModule(): Module =
    module {
        single<HeroSheetDatabase> {
            buildHeroSheetDatabase(Room.databaseBuilder<HeroSheetDatabase>(name = get<PlatformPaths>().databasePath))
        }
    }
