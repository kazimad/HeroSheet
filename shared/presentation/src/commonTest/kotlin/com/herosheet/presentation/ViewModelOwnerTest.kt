package com.herosheet.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.herosheet.presentation.sheet.SheetViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** On iOS a screen clears its view model through [ViewModelOwner] (ADR-034). */
@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelOwnerTest {
    private class Plain : ViewModel()

    /** Every save waits for [gate], like a slow disk. */
    private class SlowCharacters(
        character: Character,
    ) : CharacterRepository {
        val gate = CompletableDeferred<Unit>()
        val store = MutableStateFlow(mapOf(character.id to character))

        override fun observeAll(): Flow<List<Character>> = store.map { it.values.toList() }

        override suspend fun get(id: String): Character? = store.value[id]

        override suspend fun save(character: Character) {
            gate.await()
            store.value = store.value + (character.id to character)
        }

        override suspend fun delete(id: String) {
            store.value = store.value - id
        }
    }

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

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun clearCancelsTheViewModelScope() {
        val vm = Plain()
        val scope = vm.viewModelScope
        val owner = ViewModelOwner(vm)
        assertTrue(scope.isActive)

        owner.clear()

        assertFalse(scope.isActive)
    }

    @Test
    fun otherObjectsAreAccepted() = ViewModelOwner("not a view model").clear()

    @Test
    fun editsMadeBeforeTheScreenWentAwayAreStillSaved() =
        runTest {
            val content = ContentRepository { ContentIndex.EMPTY }
            val repo = SlowCharacters(character)
            val vm =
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
            val owner = ViewModelOwner(vm)
            vm.state.first { it.sheet != null }

            vm.setNotes("met the king") // being saved
            vm.setBackstory("a farmer") // waits for its turn
            owner.clear()
            repo.gate.complete(Unit)

            val saved = repo.store.map { it.getValue("c1").profile }.first { it.backstory != null }
            assertEquals("met the king", saved.notes)
            assertEquals("a farmer", saved.backstory)
        }
}
