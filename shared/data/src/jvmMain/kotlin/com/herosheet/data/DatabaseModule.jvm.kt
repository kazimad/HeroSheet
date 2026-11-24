package com.herosheet.data.di

import androidx.room.Room
import com.herosheet.data.db.HeroSheetDatabase
import com.herosheet.data.db.buildHeroSheetDatabase
import org.koin.core.module.Module
import org.koin.dsl.module

/** JVM exists for host tests and tooling; the shipped apps are Android and iOS. */
actual fun platformDatabaseModule(): Module =
    module {
        single<HeroSheetDatabase> {
            buildHeroSheetDatabase(Room.databaseBuilder<HeroSheetDatabase>(name = get<PlatformPaths>().databasePath))
        }
    }
