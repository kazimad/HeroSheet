package com.herosheet.presentation

import com.herosheet.data.di.PlatformPaths
import com.herosheet.presentation.builder.BuilderViewModel
import com.herosheet.presentation.characters.CharactersViewModel
import com.herosheet.presentation.compendium.CompendiumViewModel
import com.herosheet.presentation.content.ContentBootstrap
import com.herosheet.presentation.settings.PacksViewModel
import com.herosheet.presentation.sheet.SheetViewModel
import com.herosheet.presentation.startup.StartupViewModel
import com.herosheet.domain.settings.AppLanguage
import com.herosheet.domain.settings.ContentLanguage
import org.koin.core.parameter.parametersOf
import com.herosheet.presentation.di.loadSharedModules
import com.herosheet.presentation.settings.SettingsViewModel
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.core.context.startKoin
import org.koin.dsl.module

/** Called once from Swift (`KoinIosKt.doInitKoin(...)`). */
fun initKoin(databasePath: String, settingsPath: String) {
    startKoin {
        loadSharedModules(
            module {
                single<PlatformPaths> {
                    object : PlatformPaths {
                        override val databasePath = databasePath
                        override val settingsPath = settingsPath
                    }
                }
            },
        )
    }
}

/** Swift-friendly accessors; avoids exposing Koin generics to Objective-C. */
object SharedFactory : KoinComponent {
    fun contentBootstrap(): ContentBootstrap = get()

    fun charactersViewModel(): CharactersViewModel = get()

    fun compendiumViewModel(): CompendiumViewModel = get()

    fun packsViewModel(): PacksViewModel = get()

    fun builderViewModel(): BuilderViewModel = get()

    fun sheetViewModel(id: String): SheetViewModel = get { parametersOf(id) }

    fun settingsViewModel(): SettingsViewModel = get()

    fun startupViewModel(): StartupViewModel = get()

    /** Pack content follows the UI language (ADR-030); the app calls this with the language it resolved. */
    fun setContentLanguage(tag: String) = get<ContentLanguage>().set(AppLanguage.fromTag(tag))
}
