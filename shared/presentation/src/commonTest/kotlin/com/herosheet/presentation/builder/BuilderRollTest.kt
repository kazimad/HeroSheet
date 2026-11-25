package com.herosheet.presentation.builder

import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.model.AbilityMethod
import com.herosheet.domain.model.Character
import com.herosheet.domain.repository.CharacterRepository
import com.herosheet.domain.repository.ContentRepository
import com.herosheet.domain.repository.PackImportResult
import com.herosheet.domain.repository.PackInfo
import com.herosheet.domain.repository.PackRepository
import com.herosheet.domain.usecase.AbilityScoreRules
import com.herosheet.domain.usecase.ApplyChoice
import com.herosheet.domain.usecase.CreateCharacter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** One roll per character: rolling again, or switching methods and back, must not produce a new set. */
@OptIn(ExperimentalCoroutinesApi::class)
class BuilderRollTest {
    private val content = ContentRepository { ContentIndex.EMPTY }

    private val packs =
        object : PackRepository {
            override suspend fun enabledPackIds(): List<String> = emptyList()

            override fun observePacks(): Flow<List<PackInfo>> = flowOf(emptyList())

            override suspend fun setEnabled(packId: String, enabled: Boolean) = Unit

            override suspend fun delete(packId: String): Boolean = false

            override suspend fun importBundle(json: String): PackImportResult = PackImportResult.Rejected(emptyList())
        }

    private val characters =
        object : CharacterRepository {
            override fun observeAll(): Flow<List<Character>> = emptyFlow()

            override suspend fun get(id: String): Character? = null

            override suspend fun save(character: Character) = Unit

            override suspend fun delete(id: String) = Unit
        }

    private fun vm() = BuilderViewModel(content, packs, characters, CreateCharacter(content), ApplyChoice())

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun theFirstRollIsFinal() {
        val vm = vm()
        vm.setMethod(AbilityMethod.ROLLED)
        vm.rollScoresWith(Random(1))
        val first = vm.state.value.draft.rolledValues
        assertEquals(6, first.size)
        assertTrue(first.all { it in AbilityScoreRules.ROLLED_MIN..AbilityScoreRules.ROLLED_MAX })

        vm.rollScoresWith(Random(2))
        assertEquals(first, vm.state.value.draft.rolledValues)

        vm.setMethod(AbilityMethod.STANDARD_ARRAY)
        vm.setMethod(AbilityMethod.ROLLED)
        vm.rollScoresWith(Random(3))
        val draft = vm.state.value.draft
        assertEquals(first, draft.rolledValues)
        assertEquals(first.sorted(), draft.scores.values.sorted())
        assertNull(AbilityScoreRules.validate(draft.method, draft.scores, draft.rolledValues))
    }
}
