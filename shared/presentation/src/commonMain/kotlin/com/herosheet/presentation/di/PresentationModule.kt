package com.herosheet.presentation.di

import com.herosheet.data.di.PlatformPaths
import com.herosheet.data.di.dataModule
import com.herosheet.data.di.platformDatabaseModule
import com.herosheet.domain.usecase.ApplyChoice
import com.herosheet.domain.usecase.ChangeHp
import com.herosheet.domain.usecase.CreateCharacter
import com.herosheet.domain.usecase.DuplicateCharacter
import com.herosheet.domain.usecase.LevelUp
import com.herosheet.domain.usecase.ObserveKeepScreenOn
import com.herosheet.domain.usecase.ObserveLanguage
import com.herosheet.domain.usecase.ObserveThemeMode
import com.herosheet.domain.usecase.PrepareSpells
import com.herosheet.domain.usecase.RememberLastCharacter
import com.herosheet.domain.usecase.ResolveStartDestination
import com.herosheet.domain.usecase.SetKeepScreenOn
import com.herosheet.domain.usecase.SetLanguage
import com.herosheet.domain.usecase.SetTempHp
import com.herosheet.domain.usecase.SetThemeMode
import com.herosheet.domain.usecase.SpendResource
import com.herosheet.domain.usecase.TakeLongRest
import com.herosheet.domain.usecase.TakeShortRest
import com.herosheet.presentation.builder.BuilderViewModel
import com.herosheet.presentation.characters.CharactersViewModel
import com.herosheet.presentation.compendium.CompendiumViewModel
import com.herosheet.presentation.content.ContentBootstrap
import com.herosheet.presentation.settings.PacksViewModel
import com.herosheet.presentation.settings.SettingsViewModel
import com.herosheet.presentation.sheet.SheetViewModel
import com.herosheet.presentation.startup.StartupViewModel
import org.koin.core.KoinApplication
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val domainModule: Module =
    module {
        factory { ObserveKeepScreenOn(get()) }
        factory { SetKeepScreenOn(get()) }
        factory { ObserveThemeMode(get()) }
        factory { SetThemeMode(get()) }
        factory { ObserveLanguage(get()) }
        factory { SetLanguage(get()) }
        factory { CreateCharacter(get()) }
        factory { DuplicateCharacter() }
        factory { LevelUp(get()) }
        factory { PrepareSpells(get()) }
        factory { ApplyChoice() }
        factory { ResolveStartDestination(get(), get()) }
        factory { RememberLastCharacter(get()) }
        factory { ChangeHp() }
        factory { SetTempHp() }
        factory { SpendResource() }
        factory { TakeShortRest() }
        factory { TakeLongRest() }
    }

val presentationModule: Module =
    module {
        single { ContentBootstrap(get()) }
        viewModel { StartupViewModel(get(), get()) }
        viewModel { SettingsViewModel(get(), get(), get(), get(), get(), get()) }
        viewModel { CharactersViewModel(get(), get(), get(), get(), get()) }
        viewModel { CompendiumViewModel(get(), get(), get()) }
        viewModel { PacksViewModel(get()) }
        viewModel { BuilderViewModel(get(), get(), get(), get(), get(), language = get()) }
        viewModel { (id: String) ->
            SheetViewModel(id, get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), language = get())
        }
    }

/** All shared modules. The app supplies [PlatformPaths] (and Android's Context) via [platform]. */
fun KoinApplication.loadSharedModules(platform: Module) {
    modules(platform, platformDatabaseModule(), dataModule, domainModule, presentationModule)
}
