package com.herosheet.presentation.di

import com.herosheet.domain.repository.CharacterRepository
import com.herosheet.domain.repository.ContentRepository
import com.herosheet.domain.settings.AppSettings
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
import dev.zacsweers.metro.Provides
import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC

/**
 * Use cases are bound here, not with `@Inject`: the domain module depends on no framework (ADR-035). Hidden from Swift, which
 * would otherwise see one generated factory per function.
 */
@OptIn(ExperimentalObjCRefinement::class)
@HiddenFromObjC
interface UseCaseBindings {
    @Provides
    fun provideObserveKeepScreenOn(settings: AppSettings): ObserveKeepScreenOn = ObserveKeepScreenOn(settings)

    @Provides
    fun provideSetKeepScreenOn(settings: AppSettings): SetKeepScreenOn = SetKeepScreenOn(settings)

    @Provides
    fun provideObserveThemeMode(settings: AppSettings): ObserveThemeMode = ObserveThemeMode(settings)

    @Provides
    fun provideSetThemeMode(settings: AppSettings): SetThemeMode = SetThemeMode(settings)

    @Provides
    fun provideObserveLanguage(settings: AppSettings): ObserveLanguage = ObserveLanguage(settings)

    @Provides
    fun provideSetLanguage(settings: AppSettings): SetLanguage = SetLanguage(settings)

    @Provides
    fun provideRememberLastCharacter(settings: AppSettings): RememberLastCharacter = RememberLastCharacter(settings)

    @Provides
    fun provideResolveStartDestination(
        settings: AppSettings,
        characters: CharacterRepository,
    ): ResolveStartDestination = ResolveStartDestination(settings, characters)

    @Provides
    fun provideCreateCharacter(content: ContentRepository): CreateCharacter = CreateCharacter(content)

    @Provides
    fun provideLevelUp(content: ContentRepository): LevelUp = LevelUp(content)

    @Provides
    fun providePrepareSpells(content: ContentRepository): PrepareSpells = PrepareSpells(content)

    @Provides
    fun provideDuplicateCharacter(): DuplicateCharacter = DuplicateCharacter()

    @Provides
    fun provideApplyChoice(): ApplyChoice = ApplyChoice()

    @Provides
    fun provideChangeHp(): ChangeHp = ChangeHp()

    @Provides
    fun provideSetTempHp(): SetTempHp = SetTempHp()

    @Provides
    fun provideSpendResource(): SpendResource = SpendResource()

    @Provides
    fun provideTakeShortRest(): TakeShortRest = TakeShortRest()

    @Provides
    fun provideTakeLongRest(): TakeLongRest = TakeLongRest()
}
