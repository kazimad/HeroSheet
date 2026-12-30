package com.herosheet.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.herosheet.app.presentation.NotesTab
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** Regression: words typed less than the save delay before the notes went away were lost. */
class NotesTabTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private class InMemoryCharacters(
        vararg characters: Character,
    ) : CharacterRepository {
        val store = MutableStateFlow(characters.associateBy { it.id })

        override fun observeAll(): Flow<List<Character>> = store.map { it.values.toList() }

        override suspend fun get(id: String): Character? = store.value[id]

        override suspend fun save(character: Character) {
            store.value = store.value + (character.id to character)
        }

        override suspend fun delete(id: String) {
            store.value = store.value - id
        }

        fun notes(id: String): String? = store.value.getValue(id).profile.notes
    }

    private val content = ContentRepository { ContentIndex.EMPTY }
    private val repo = InMemoryCharacters(character("a"), character("b"))

    private fun character(id: String) =
        Character(
            id = id,
            name = id,
            ruleset = Ruleset.RULES_2024,
            build =
                CharacterBuild(
                    abilityScores = AbilityScoresBuild(AbilityMethod.MANUAL, Ability.entries.associateWith { 10 }),
                    speciesId = "x:species",
                    backgroundId = "x:background",
                    classes = listOf(ClassLevel("x:class", level = 1)),
                ),
        )

    private fun sheetVm(id: String) =
        SheetViewModel(
            id,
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

    private fun loaded(id: String): SheetViewModel {
        val vm = rule.runOnUiThread { sheetVm(id) }
        rule.waitUntil { vm.state.value.sheet != null }
        return vm
    }

    private fun notesField() = rule.onNode(hasSetTextAction() and hasText(rule.activity.getString(R.string.tab_notes)))

    // The clock stands still, so the delayed save never runs: only leaving the field can save the text.
    private fun type(text: String) {
        rule.mainClock.autoAdvance = false
        notesField().performTextInput(text)
        rule.mainClock.advanceTimeByFrame()
    }

    @Test
    fun leavingTheTabSavesTheLastWords() {
        val vm = loaded("a")
        var shown by mutableStateOf(true)
        rule.setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            Column { if (shown) NotesTab(state, vm) }
        }

        type("met the king")
        assertNull("saved too early, the test proves nothing", repo.notes("a"))
        rule.runOnUiThread { shown = false }
        rule.mainClock.advanceTimeByFrame()

        rule.waitUntil { repo.notes("a") != null }
        assertEquals("met the king", repo.notes("a"))
    }

    @Test
    fun goingToTheBackgroundSavesTheLastWords() {
        val vm = loaded("a")
        rule.setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            Column { NotesTab(state, vm) }
        }

        type("met the king")
        assertNull("saved too early, the test proves nothing", repo.notes("a"))
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)

        rule.waitUntil { repo.notes("a") != null }
        assertEquals("met the king", repo.notes("a"))
    }

    /** In the wide layout another character replaces the open one in place. */
    @Test
    fun switchingTheCharacterKeepsTheNotesApart() {
        val first = loaded("a")
        val second = loaded("b")
        var vm by mutableStateOf(first)
        rule.setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            Column { NotesTab(state, vm) }
        }

        type("met the king")
        rule.runOnUiThread { vm = second }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        notesField().performTextInput("lost a boot")

        rule.waitUntil { repo.notes("b") != null }
        assertEquals("lost a boot", repo.notes("b"))
        assertEquals("met the king", repo.notes("a"))
    }
}
