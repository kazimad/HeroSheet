package com.herosheet.domain

import com.herosheet.core.AppResult
import com.herosheet.core.getOrNull
import com.herosheet.domain.engine.CharacterEngine
import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.engine.TestContent
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.CharacterState
import com.herosheet.domain.model.ChoiceGrant
import com.herosheet.domain.model.ClassLevel
import com.herosheet.domain.model.DeathSaves
import com.herosheet.domain.model.FeatDef
import com.herosheet.domain.model.Hp
import com.herosheet.domain.repository.ContentRepository
import com.herosheet.domain.usecase.ApplyChoice
import com.herosheet.domain.usecase.ChangeHp
import com.herosheet.domain.usecase.ComputeCharacterSheet
import com.herosheet.domain.usecase.GetAvailableOptions
import com.herosheet.domain.usecase.HitDieRoll
import com.herosheet.domain.usecase.SetTempHp
import com.herosheet.domain.usecase.SpendResource
import com.herosheet.domain.usecase.TakeLongRest
import com.herosheet.domain.usecase.TakeShortRest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class UseCasesTest {
    private val index = TestContent.index()
    private val choices =
        mapOf(
            "t:fighter#skills" to listOf("ref:skill/athletics", "ref:skill/stealth"),
            "t:noble#asi" to listOf("ref:ability/str", "ref:ability/dex", "ref:ability/cha"),
        )

    private fun fighter(level: Int, state: CharacterState = CharacterState(hp = Hp(30))): Character =
        TestContent.character(
            classes = listOf(ClassLevel("t:fighter", level = level)),
            scores = Ability.entries.associateWith { 10 } + (Ability.CON to 14),
            choices = choices,
            state = state,
        )

    private fun sheet(c: Character) = CharacterEngine(index).compute(c)

    private class FakeContent(
        val index: ContentIndex,
    ) : ContentRepository {
        override suspend fun loadIndex(packIds: List<String>) = index
    }

    @Test
    fun computeSheetWrapsFormulaErrors() =
        runTest {
            val ok = ComputeCharacterSheet(FakeContent(index))(fighter(1))
            assertEquals(12, ok.getOrNull()?.hpMax)

            val bad = """{"id":"t:bad","type":"class","name":"Bad","ruleset":"5e-2024","hitDie":8,"features":[
            {"id":"t:bad/f","name":"F","level":1,"grants":[{"type":"resource","id":"r","name":"R","max":"1 +","recharge":"none"}]}]}"""
            val c = TestContent.character(classes = listOf(ClassLevel("t:bad", level = 1)), choices = choices)
            val failure = ComputeCharacterSheet(FakeContent(TestContent.index(listOf(bad))))(c)
            assertIs<AppResult.Failure>(failure)
            assertEquals("t:bad/f", failure.error.entityId)
        }

    @Test
    fun changeHpHandlesTempHpAndLimits() {
        val c = fighter(1, CharacterState(hp = Hp(current = 10, temp = 5)))
        val hit = ChangeHp()(c, -7, hpMax = 12)
        assertEquals(Hp(current = 8, temp = 0), hit.state.hp) // 5 temp absorbed, 2 to HP
        assertEquals(0, ChangeHp()(c, -100, 12).state.hp.current)
        assertEquals(12, ChangeHp()(c, +100, 12).state.hp.current)
        assertEquals(Hp(10, 3), ChangeHp()(c, -2, 12).state.hp)
        assertEquals(9, SetTempHp()(c, 9).state.hp.temp)
        assertEquals(0, SetTempHp()(c, -4).state.hp.temp)
    }

    @Test
    fun spendResourceValidates() {
        val c = fighter(1)
        val s = sheet(c) // Second Wind max 2
        val once = SpendResource()(c, s, "second-wind").getOrNull()!!
        assertEquals(1, once.state.resourcesUsed["second-wind"])
        val twice = SpendResource()(once, s, "second-wind").getOrNull()!!
        assertIs<AppResult.Failure>(SpendResource()(twice, s, "second-wind"))
        assertIs<AppResult.Failure>(SpendResource()(c, s, "nope"))
        // restoring uses
        assertEquals(
            0,
            SpendResource()(once, s, "second-wind", amount = -1).getOrNull()!!.state.resourcesUsed["second-wind"],
        )
        assertIs<AppResult.Failure>(SpendResource()(c, s, "second-wind", amount = -1))
    }

    @Test
    fun longRestRestoresEverything() {
        val state =
            CharacterState(
                hp = Hp(current = 3, temp = 4),
                hitDiceUsed = mapOf("d10" to 4),
                deathSaves = DeathSaves(success = 1, failure = 2),
                spellSlotsUsed = listOf(2),
                resourcesUsed = mapOf("second-wind" to 2),
                exhaustion = 2,
            )
        val c = fighter(5, state)
        val rested = TakeLongRest()(c, sheet(c)).state
        assertEquals(sheet(c).hpMax, rested.hp.current)
        assertEquals(4, rested.hp.temp)
        assertEquals(mapOf("d10" to 2), rested.hitDiceUsed) // regains half of 5 dice (2)
        assertEquals(DeathSaves(), rested.deathSaves)
        assertEquals(emptyList(), rested.spellSlotsUsed)
        assertEquals(emptyMap(), rested.resourcesUsed)
        assertEquals(1, rested.exhaustion)

        val single = fighter(1, CharacterState(hp = Hp(1), hitDiceUsed = mapOf("d10" to 1)))
        assertEquals(emptyMap(), TakeLongRest()(single, sheet(single)).state.hitDiceUsed) // minimum 1 die regained
        val fresh = fighter(1, CharacterState(hp = Hp(1)))
        assertEquals(0, TakeLongRest()(fresh, sheet(fresh)).state.exhaustion)
    }

    @Test
    fun longRestRegainsLargestDiceFirst() {
        val multi =
            TestContent.character(
                classes = listOf(ClassLevel("t:wizard", level = 4), ClassLevel("t:fighter", level = 4)),
                choices = choices,
                state = CharacterState(hp = Hp(1), hitDiceUsed = mapOf("d6" to 4, "d10" to 4)),
            )
        val rested = TakeLongRest()(multi, sheet(multi)).state.hitDiceUsed
        assertEquals(mapOf("d6" to 4), rested) // budget 4: all four d10 first
    }

    @Test
    fun shortRestSpendsHitDiceAndResetsShortRestResources() {
        val c = fighter(3, CharacterState(hp = Hp(10), resourcesUsed = mapOf("second-wind" to 1, "other" to 1)))
        val s = sheet(c)
        val result = TakeShortRest()(c, s, listOf(HitDieRoll(10, 6), HitDieRoll(10, 1))).getOrNull()!!
        assertEquals(10 + (6 + 2) + (1 + 2), result.state.hp.current)
        assertEquals(2, result.state.hitDiceUsed["d10"])
        assertEquals(mapOf("other" to 1), result.state.resourcesUsed) // short-rest resource reset, others kept

        // capped at max HP and no healing below zero
        assertEquals(
            s.hpMax,
            TakeShortRest()(
                c,
                s,
                listOf(HitDieRoll(10, 10), HitDieRoll(10, 10), HitDieRoll(10, 10)),
            ).getOrNull()!!.state.hp.current,
        )
        // out of dice / wrong die size
        assertIs<AppResult.Failure>(TakeShortRest()(c, s, List(4) { HitDieRoll(10, 5) }))
        assertIs<AppResult.Failure>(TakeShortRest()(c, s, listOf(HitDieRoll(8, 5))))
        assertEquals(c.state.hp, TakeShortRest()(c, s).getOrNull()!!.state.hp)
    }

    @Test
    fun applyChoiceStoresAndClears() {
        val c = fighter(1)
        val changed = ApplyChoice()(c, "t:fighter#skills", listOf("ref:skill/athletics"))
        assertEquals(listOf("ref:skill/athletics"), changed.build.choices["t:fighter#skills"])
        val cleared = ApplyChoice()(changed, "t:fighter#skills", emptyList())
        assertTrue("t:fighter#skills" !in cleared.build.choices)
    }

    @Test
    fun getAvailableOptionsDelegatesToEngine() {
        val lucky = index.find<FeatDef>("t:lucky")!!
        val style = lucky.grants.filterIsInstance<ChoiceGrant>().single { it.id == "style" }
        assertEquals(listOf("t:defense"), GetAvailableOptions()(style, index).map { it.id })
    }
}
