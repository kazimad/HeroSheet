package com.herosheet.data.di

import android.content.Context
import androidx.room.Room
import com.herosheet.data.AssetContentSource
import com.herosheet.data.content.ContentSource
import com.herosheet.data.db.HeroSheetDatabase
import com.herosheet.data.db.buildHeroSheetDatabase
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformDatabaseModule(): Module =
    module {
        single<ContentSource> { AssetContentSource(get<Context>().applicationContext.assets) }
        single<HeroSheetDatabase> {
            val context = get<Context>()
            buildHeroSheetDatabase(
                Room.databaseBuilder<HeroSheetDatabase>(
                    context = context.applicationContext,
                    name = get<PlatformPaths>().databasePath,
                ),
            )
        }
    }
