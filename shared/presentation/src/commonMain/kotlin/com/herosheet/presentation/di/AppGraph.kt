package com.herosheet.presentation.di

import com.herosheet.domain.settings.ContentLanguage
import com.herosheet.presentation.builder.BuilderViewModel
import com.herosheet.presentation.characters.CharactersViewModel
import com.herosheet.presentation.compendium.CompendiumViewModel
import com.herosheet.presentation.content.ContentBootstrap
import com.herosheet.presentation.settings.PacksViewModel
import com.herosheet.presentation.settings.SettingsViewModel
import com.herosheet.presentation.sheet.SheetViewModel
import com.herosheet.presentation.startup.StartupViewModel

/**
 * What the screens take from dependency injection (ADR-035). Each platform has its own Metro graph that implements it.
 *
 * The functions make a **new** view model on every call: the caller owns it (a `ViewModelStore` on Android,
 * `ViewModelBox` on iOS). The properties are single instances.
 */
interface AppGraph {
    val contentBootstrap: ContentBootstrap

    /** Pack content follows the UI language (ADR-030); the app sets it to the language it resolved. */
    val contentLanguage: ContentLanguage

    val sheetViewModelFactory: SheetViewModel.Factory

    fun startupViewModel(): StartupViewModel

    fun settingsViewModel(): SettingsViewModel

    fun packsViewModel(): PacksViewModel

    fun charactersViewModel(): CharactersViewModel

    fun compendiumViewModel(): CompendiumViewModel

    fun builderViewModel(): BuilderViewModel
}
