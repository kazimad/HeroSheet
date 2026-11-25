package com.herosheet.domain

import com.herosheet.core.AppResult
import com.herosheet.domain.engine.CharacterEngine
import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.engine.ContentLoader
import com.herosheet.domain.engine.PackFiles
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityMethod
import com.herosheet.domain.model.ContentPack
import com.herosheet.domain.repository.ContentRepository
import com.herosheet.domain.usecase.AbilityScoreRules
import com.herosheet.domain.usecase.CharacterDraft
import com.herosheet.domain.usecase.CreateCharacter
import com.herosheet.domain.usecase.DuplicateCharacter
import com.herosheet.domain.usecase.LevelUp
import com.herosheet.domain.usecase.PrepareSpells
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class LifecycleUseCasesTest {
    private val h = """"ruleset":"5e-2024","source":{"pack":"t"}"""
    private val files =
        listOf(
            """{"id":"t:fighter","type":"class","name":"Fighter",$h,"hitDie":10,
              "multiclass":{"requirements":{"str":13}},
              "startingEquipment":[{"choose":1,"options":[
                {"label":"A","items":[{"id":"t:item/chain","qty":1},{"id":"t:item/shield","qty":1}],"gold":5},
                {"label":"B","items":[],"gold":100}]}],
              "features":[{"id":"t:fighter/sub","name":"Sub","level":3,"grants":[
                {"type":"choice","id":"subclass","prompt":"Subclass","choose":1,
                 "from":{"filter":{"type":"subclass","tags":["fighter"]}},"grant":{"type":"subclass"}}]}]}""",
            """{"id":"t:champion","type":"subclass","name":"Champion",$h,"classId":"t:fighter","tags":["fighter"],
              "features":[{"id":"t:champion/f","name":"Crit","level":3,"grants":[
                {"type":"resource","id":"crit","name":"Crit","max":"1","recharge":"long_rest"}]}]}""",
            """{"id":"t:wizard","type":"class","name":"Wizard",$h,"hitDie":6,
              "multiclass":{"requirements":{"int":13}},
              "spellcasting":{"ability":"int","progression":"full","spellList":"t:list/wizard",
                "cantripsKnown":[2,2,2],"spellsPrepared":[1,2,3]},"features":[]}""",
            """{"id":"t:elf","type":"species","name":"Elf",$h,"speed":30,"features":[]}""",
            """{"id":"t:sage","type":"background","name":"Sage",$h,"grants":[]}""",
            """{"id":"t:item/chain","type":"item","name":"Chain",$h,"category":"armor","armor":{"kind":"heavy","baseAc":16,"dexCap":0}}""",
            """{"id":"t:item/shield","type":"item","name":"Shield",$h,"category":"shield","armor":{"baseAc":2}}""",
            """{"id":"t:spark","type":"spell","name":"Spark",$h,"level":0,"school":"evocation"}""",
            """{"id":"t:bolt","type":"spell","name":"Bolt",$h,"level":1,"school":"evocation"}""",
            """{"id":"t:nova","type":"spell","name":"Nova",$h,"level":3,"school":"evocation"}""",
            """{"id":"t:other","type":"spell","name":"Other",$h,"level":1,"school":"evocation"}""",
            """{"id":"t:list/wizard","type":"spell_list","name":"Wizard",$h,"spells":["t:spark","t:bolt","t:nova"]}""",
        )
    private val index: ContentIndex =
        ContentLoader.load(
            listOf(
                PackFiles(
                    ContentPack("t", "t", "1", "5e-2024", "x", files = listOf("a.json")),
                    mapOf("a.json" to files.joinToString(",", "[", "]")),
                ),
            ),
        )
    private val repo = ContentRepository { index }
    private var counter = 0
    private val newId = { "id${counter++}" }
    private val standard =
        mapOf(
            Ability.STR to 15,
            Ability.DEX to 14,
            Ability.CON to 13,
            Ability.INT to 12,
            Ability.WIS to 10,
            Ability.CHA to 8,
        )

    private fun draft(classId: String = "t:fighter", equipment: Int = 0) =
        CharacterDraft(
            name = " Aria ",
            classId = classId,
            speciesId = "t:elf",
            backgroundId = "t:sage",
            scores = standard,
            equipment = mapOf("class:0" to equipment),
        )

    private suspend fun create(d: CharacterDraft = draft()) =
        (CreateCharacter(repo, newId)(d, listOf("t")) as AppResult.Success).value

    @Test
    fun abilityRules() {
        assertEquals(null, AbilityScoreRules.validate(AbilityMethod.STANDARD_ARRAY, standard))
        assertTrue(AbilityScoreRules.validate(AbilityMethod.STANDARD_ARRAY, standard + (Ability.CHA to 9)) != null)
        val buy = Ability.entries.associateWith { 8 } + mapOf(Ability.STR to 15, Ability.DEX to 15, Ability.CON to 15)
        assertEquals(27, AbilityScoreRules.pointBuyTotal(buy))
        assertEquals(null, AbilityScoreRules.validate(AbilityMethod.POINT_BUY, buy))
        assertTrue(AbilityScoreRules.validate(AbilityMethod.POINT_BUY, buy + (Ability.INT to 10)) != null)
        assertTrue(AbilityScoreRules.validate(AbilityMethod.POINT_BUY, buy + (Ability.INT to 16)) != null)
        assertTrue(AbilityScoreRules.validate(AbilityMethod.MANUAL, standard + (Ability.INT to 31)) != null)
        assertTrue(AbilityScoreRules.validate(AbilityMethod.MANUAL, mapOf(Ability.STR to 10)) != null)
        // Rolled (2024): roll six times, then assign exactly those results. Nothing can be typed in.
        val dice = listOf(16, 14, 13, 11, 10, 7)
        val assigned = Ability.entries.zip(dice.reversed()).toMap()
        assertEquals(null, AbilityScoreRules.validate(AbilityMethod.ROLLED, assigned, dice))
        assertTrue(AbilityScoreRules.validate(AbilityMethod.ROLLED, assigned, emptyList()) != null) // not rolled yet
        assertTrue(AbilityScoreRules.validate(AbilityMethod.ROLLED, Ability.entries.associateWith { 18 }, dice) != null)
        assertTrue(AbilityScoreRules.validate(AbilityMethod.ROLLED, assigned + (Ability.STR to 17), dice) != null)
        assertTrue(
            AbilityScoreRules.validate(AbilityMethod.ROLLED, Ability.entries.associateWith { 19 }, List(6) { 19 }) !=
                null,
        )
        // Manual (older hand-entered characters): only the 3..18 range.
        val manual = Ability.entries.associateWith { 10 }
        assertTrue(AbilityScoreRules.validate(AbilityMethod.MANUAL, manual + (Ability.STR to 30)) != null)
        assertEquals(null, AbilityScoreRules.validate(AbilityMethod.MANUAL, manual + (Ability.STR to 18)))
        val random = kotlin.random.Random(42)
        repeat(1000) { assertTrue(AbilityScoreRules.roll4d6DropLowest(random) in 3..18) }
    }

    @Test
    fun createsACharacterWithHpEquipmentAndGold() =
        runTest {
            val c = create()
            assertEquals("Aria", c.name)
            // d10 + CON 13 (+1)
            assertEquals(11, c.state.hp.current)
            assertEquals(5, c.state.currency.gp)
            assertEquals(listOf("t:item/chain", "t:item/shield"), c.state.inventory.map { it.id })
            assertTrue(c.state.inventory.all { it.equipped })
            assertEquals(100, create(draft(equipment = 1)).state.currency.gp)
        }

    @Test
    fun creationValidatesTheDraft() =
        runTest {
            val create = CreateCharacter(repo, newId)
            assertIs<AppResult.Failure>(create(CharacterDraft(), listOf("t")))
            assertIs<AppResult.Failure>(create(draft().copy(name = " "), listOf("t")))
            assertIs<AppResult.Failure>(create(draft().copy(classId = "t:nope"), listOf("t")))
            assertIs<AppResult.Failure>(create(draft().copy(scores = standard + (Ability.CHA to 9)), listOf("t")))
        }

    @Test
    fun levelUpAddsHpAndRequiresSubclassDecisionAtThree() =
        runTest {
            var c = create()
            val levelUp = LevelUp(repo)
            c = (levelUp(c, "t:fighter") as AppResult.Success).value // average 6 + 1
            assertEquals(18, c.state.hp.current)
            c = (levelUp(c, "t:fighter", hpRoll = 10) as AppResult.Success).value // 10 + 1
            assertEquals(29, c.state.hp.current)
            assertEquals(
                3,
                c.build.classes
                    .single()
                    .level,
            )
            val sheet = CharacterEngine(index).compute(c)
            assertTrue(sheet.pendingChoices.any { it.key == "t:fighter/sub#subclass" })

            val picked = c.copy(build = c.build.copy(choices = mapOf("t:fighter/sub#subclass" to listOf("t:champion"))))
            val s2 = CharacterEngine(index).compute(picked)
            assertTrue(s2.pendingChoices.isEmpty())
            assertEquals(listOf("crit"), s2.resources.map { it.id })
            assertIs<AppResult.Failure>(levelUp(c, "t:fighter", hpRoll = 11))
        }

    @Test
    fun multiclassChecksRequirements() =
        runTest {
            val c = create()
            val levelUp = LevelUp(repo)
            // INT 12 < 13
            assertIs<AppResult.Failure>(levelUp(c, "t:wizard"))
            val smart =
                c.copy(
                    build =
                        c.build.copy(
                            abilityScores =
                                c.build.abilityScores.copy(
                                    base =
                                        standard + (Ability.INT to 14),
                                ),
                        ),
                )
            val multi = (levelUp(smart, "t:wizard") as AppResult.Success).value
            assertEquals(listOf("t:fighter", "t:wizard"), multi.build.classes.map { it.classId })
        }

    @Test
    fun cannotPassLevelTwenty() =
        runTest {
            val c = create()
            val maxed =
                c.copy(
                    build =
                        c.build.copy(
                            classes =
                                listOf(
                                    c.build.classes
                                        .single()
                                        .copy(level = 20),
                                ),
                        ),
                )
            assertIs<AppResult.Failure>(LevelUp(repo)(maxed, "t:fighter"))
        }

    @Test
    fun prepareSpellsEnforcesLimits() =
        runTest {
            val wizard = create(draft("t:wizard"))
            val prepare = PrepareSpells(repo)
            assertIs<AppResult.Success<*>>(prepare(wizard, listOf("t:spark", "t:bolt")))
            // 1 prepared spell allowed at level 1
            assertIs<AppResult.Failure>(prepare(wizard, listOf("t:bolt", "t:other")))
            // level-3 spell without level-3 slots, spell off the list, unknown spell
            assertIs<AppResult.Failure>(prepare(wizard, listOf("t:nova")))
            assertIs<AppResult.Failure>(prepare(wizard, listOf("t:other")))
            assertIs<AppResult.Failure>(prepare(wizard, listOf("t:missing")))
            // 2 cantrips allowed, a third is too many
            assertIs<AppResult.Failure>(prepare(wizard, listOf("t:spark", "t:spark2")))
            assertIs<AppResult.Failure>(prepare(create(), listOf("t:spark")))
        }

    @Test
    fun duplicateGetsANewIdAndName() =
        runTest {
            val c = create()
            val copy = DuplicateCharacter(newId)(c)
            assertNotEquals(c.id, copy.id)
            assertEquals("Aria (copy)", copy.name)
        }
}
