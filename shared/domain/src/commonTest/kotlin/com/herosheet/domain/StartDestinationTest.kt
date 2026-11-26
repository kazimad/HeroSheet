package com.herosheet.domain

import com.herosheet.domain.model.AbilityMethod
import com.herosheet.domain.model.AbilityScoresBuild
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.CharacterBuild
import com.herosheet.domain.model.ClassLevel
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.repository.CharacterRepository
import com.herosheet.domain.settings.AppLanguage
import com.herosheet.domain.settings.AppSettings
import com.herosheet.domain.settings.ThemeMode
import com.herosheet.domain.usecase.RememberLastCharacter
import com.herosheet.domain.usecase.ResolveStartDestination
import com.herosheet.domain.usecase.StartDestination
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StartDestinationTest {
    private class Settings : AppSettings {
        override val keepScreenOn = MutableStateFlow(true)
        override val themeMode = MutableStateFlow(ThemeMode.SYSTEM)
        override val lastCharacterId = MutableStateFlow<String?>(null)
        override val language = MutableStateFlow<AppLanguage?>(null)

        override suspend fun setLanguage(language: AppLanguage?) {
            this.language.value = language
        }

        override suspend fun setKeepScreenOn(enabled: Boolean) = Unit

        override suspend fun setThemeMode(mode: ThemeMode) = Unit

        override suspend fun setLastCharacterId(id: String?) {
            lastCharacterId.value = id
        }
    }

    private class Repo(
        ids: List<String>,
    ) : CharacterRepository {
        val all = MutableStateFlow(ids.map(::character))

        override fun observeAll(): Flow<List<Character>> = all

        override suspend fun get(id: String) = all.value.firstOrNull { it.id == id }

        override suspend fun save(character: Character) = Unit

        override suspend fun delete(id: String) = Unit
    }

    private companion object {
        fun character(id: String) =
            Character(
                id = id,
                name = id,
                ruleset = Ruleset.RULES_2024,
                build =
                    CharacterBuild(
                        AbilityScoresBuild(AbilityMethod.STANDARD_ARRAY, emptyMap()),
                        "t:human",
                        "t:soldier",
                        listOf(ClassLevel("t:fighter", level = 1)),
                    ),
            )
    }

    @Test
    fun savedCharacterOpensItsSheet() =
        runTest {
            val settings = Settings().also { it.lastCharacterId.value = "b" }
            assertEquals(
                StartDestination.OpenCharacter("b"),
                ResolveStartDestination(settings, Repo(listOf("a", "b")))(),
            )
        }

    @Test
    fun noCharactersShowsTheList() =
        runTest {
            assertEquals(StartDestination.CharacterList, ResolveStartDestination(Settings(), Repo(emptyList()))())
        }

    @Test
    fun nothingRememberedOpensTheFirstCharacter() =
        runTest {
            val destination = ResolveStartDestination(Settings(), Repo(listOf("a", "b")))()
            assertEquals(StartDestination.OpenCharacter("a"), destination)
        }

    @Test
    fun deletedSavedCharacterIsClearedAndTheFirstOneOpens() =
        runTest {
            val settings = Settings().also { it.lastCharacterId.value = "gone" }
            assertEquals(
                StartDestination.OpenCharacter("a"),
                ResolveStartDestination(settings, Repo(listOf("a", "b")))(),
            )
            assertNull(settings.lastCharacterId.first())
        }

    @Test
    fun deletedSavedCharacterWithNoOthersShowsTheList() =
        runTest {
            val settings = Settings().also { it.lastCharacterId.value = "gone" }
            assertEquals(StartDestination.CharacterList, ResolveStartDestination(settings, Repo(emptyList()))())
            assertNull(settings.lastCharacterId.first())
        }

    @Test
    fun rememberStoresTheId() =
        runTest {
            val settings = Settings()
            RememberLastCharacter(settings)("x")
            assertEquals("x", settings.lastCharacterId.first())
        }
}
