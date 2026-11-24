package com.herosheet.app

import android.app.Application
import com.herosheet.data.di.PlatformPaths
import com.herosheet.presentation.content.ContentBootstrap
import com.herosheet.presentation.di.loadSharedModules
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

class HeroSheetApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@HeroSheetApp)
            loadSharedModules(
                module {
                    single<PlatformPaths> {
                        object : PlatformPaths {
                            override val databasePath = "herosheet.db"
                            override val settingsPath =
                                filesDir.resolve("settings.preferences_pb").absolutePath
                        }
                    }
                },
            )
        }
        GlobalContext.get().get<ContentBootstrap>().start()
    }
}
