package com.herosheet.presentation.sheet

import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityMethod
import com.herosheet.domain.model.AbilityScoresBuild
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.CharacterBuild
import com.herosheet.domain.model.CharacterState
import com.herosheet.domain.model.ClassLevel
import com.herosheet.domain.model.InventoryEntry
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
import com.herosheet.presentation.i18n.RuStrings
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

/** The inventory lists equipped items first; within a group by name or in the player's own order. */
@OptIn(ExperimentalCoroutinesApi::class)
class InventoryOrderTest {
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

    private val items =
        listOf(
            InventoryEntry(name = "Стрелы"),
            InventoryEntry(name = "Щит", equipped = true),
            InventoryEntry(name = "ёлка"),
            InventoryEntry(name = "Жезл"),
            InventoryEntry(name = "кинжал", equipped = true),
            InventoryEntry(name = "Дубина"),
        )

    private suspend fun vmWithItems(): SheetViewModel {
        val repo =
            InMemoryCharacters().apply { save(character.copy(state = CharacterState(inventory = items))) }
        return sheetVm(repo).also { vm -> vm.state.first { it.character != null } }
    }

    /** Edits are applied in the background, so the test waits for the list to look as expected (or times out). */
    private suspend fun SheetViewModel.awaitListed(vararg names: String) {
        state.first { s -> s.inventoryRows(RuStrings).map { it.name } == names.toList() }
    }

    @Test
    fun equippedItemsComeFirstAndEachGroupIsByName() =
        runTest {
            vmWithItems().awaitListed("кинжал", "Щит", "Дубина", "ёлка", "Жезл", "Стрелы")
        }

    @Test
    fun theOrderGivenByHandIsKeptUntilSortedByName() =
        runTest {
            val vm = vmWithItems()
            vm.reorderInventory(listOf(0, 5, 2, 3)) // Стрелы, Дубина, ёлка, Жезл
            vm.awaitListed("кинжал", "Щит", "Стрелы", "Дубина", "ёлка", "Жезл")

            vm.sortInventoryByName()
            vm.awaitListed("кинжал", "Щит", "Дубина", "ёлка", "Жезл", "Стрелы")
        }

    @Test
    fun anItemThatChangesGroupForgetsItsPlace() =
        runTest {
            val vm = vmWithItems()
            vm.reorderInventory(listOf(0, 5, 2, 3))
            vm.toggleEquipped(0) // Стрелы are equipped: by name among the equipped
            vm.awaitListed("кинжал", "Стрелы", "Щит", "Дубина", "ёлка", "Жезл")

            vm.toggleEquipped(0) // back: after the items that still have a place
            vm.awaitListed("кинжал", "Щит", "Дубина", "ёлка", "Жезл", "Стрелы")
        }
}
