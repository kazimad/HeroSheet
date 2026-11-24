package com.herosheet.presentation.di

import com.herosheet.data.di.PlatformPaths
import com.herosheet.data.di.dataModule
import com.herosheet.data.di.platformDatabaseModule
import com.herosheet.domain.usecase.ObserveKeepScreenOn
import com.herosheet.domain.usecase.SetKeepScreenOn
import com.herosheet.presentation.content.ContentBootstrap
import com.herosheet.presentation.settings.SettingsViewModel
import org.koin.core.KoinApplication
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val domainModule: Module =
    module {
        factory { ObserveKeepScreenOn(get()) }
        factory { SetKeepScreenOn(get()) }
    }

val presentationModule: Module =
    module {
        single { ContentBootstrap(get()) }
        viewModel { SettingsViewModel(get(), get()) }
    }

/** All shared modules. The app supplies [PlatformPaths] (and Android's Context) via [platform]. */
fun KoinApplication.loadSharedModules(platform: Module) {
    modules(platform, platformDatabaseModule(), dataModule, domainModule, presentationModule)
}
