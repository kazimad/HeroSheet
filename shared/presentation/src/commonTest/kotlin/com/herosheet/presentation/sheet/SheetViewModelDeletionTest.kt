package com.herosheet.presentation.sheet

import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityMethod
import com.herosheet.domain.model.AbilityScoresBuild
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.CharacterBuild
import com.herosheet.domain.model.ClassLevel
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.repository.CharacterRepository
import com.herosheet.domain.repository.ContentRepository
import com.herosheet.domain.usecase.ApplyChoice
import com.herosheet.domain.usecase.ChangeHp
import com.herosheet.domain.usecase.LevelUp
import com.herosheet.domain.usecase.PrepareSpells
import com.herosheet.domain.usecase.SetTempHp
import com.herosheet.domain.usecase.SpendResource
import com.herosheet.domain.usecase.TakeLongRest
import com.herosheet.domain.usecase.TakeShortRest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Regression: a sheet kept alive after its character was deleted must not write the character back. */
@OptIn(ExperimentalCoroutinesApi::class)
class SheetViewModelDeletionTest {
    private class InMemoryCharacters : CharacterRepository {
        val store = MutableStateFlow<Map<String, Character>>(emptyMap())

        override fun observeAll(): Flow<List<Character>> = store.map { it.values.toList() }

        override suspend fun get(id: String): Character? = store.value[id]

        override suspend fun save(character: Character) {
            store.value = store.value + (character.id to character)
        }

        override suspend fun delete(id: String) {
            store.value = store.value - id
        }
    }

    private val content = ContentRepository { ContentIndex.EMPTY }
    private val character =
        Character(
            id = "c1",
            name = "Hero",
            ruleset = Ruleset.RULES_2024,
            build =
                CharacterBuild(
                    abilityScores = AbilityScoresBuild(AbilityMethod.MANUAL, Ability.entries.associateWith { 10 }),
                    speciesId = "x:species",
                    backgroundId = "x:background",
                    classes = listOf(ClassLevel("x:class", level = 1)),
                ),
        )

    private fun sheetVm(repo: CharacterRepository) =
        SheetViewModel(
            "c1",
            repo,
            content,
            ApplyChoice(),
            ChangeHp(),
            SetTempHp(),
            SpendResource(),
            TakeShortRest(),
            TakeLongRest(),
            LevelUp(content),
            PrepareSpells(content),
        )

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun editingAfterDeletionDoesNotResurrectTheCharacter() =
        runTest {
            val repo = InMemoryCharacters().apply { save(character) }
            val vm = sheetVm(repo)
            vm.state.first { it.character != null || it.notFound }
            assertFalse(vm.state.value.notFound)

            repo.delete("c1")
            vm.toggleInspiration()

            assertNull(repo.get("c1"), "the deleted character was saved again")
            assertTrue(vm.state.value.notFound)
        }

    @Test
    fun reloadShowsNotFoundForADeletedCharacter() =
        runTest {
            val repo = InMemoryCharacters().apply { save(character) }
            val vm = sheetVm(repo)
            vm.state.first { it.character != null || it.notFound }
            repo.delete("c1")

            vm.reload()

            assertTrue(vm.state.value.notFound)
            assertNull(vm.state.value.character)
        }
}
