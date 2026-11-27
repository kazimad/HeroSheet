package com.herosheet.data

import com.herosheet.domain.engine.CharacterEngine
import com.herosheet.domain.engine.CharacterSheet
import com.herosheet.domain.engine.ContentLoader
import com.herosheet.domain.engine.HeroSheetJson
import com.herosheet.domain.engine.PackFiles
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityMethod
import com.herosheet.domain.model.AbilityScoresBuild
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.CharacterBuild
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.ClassLevel
import com.herosheet.domain.model.ContentPack
import com.herosheet.domain.model.Recharge
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.model.SpeciesDef
import com.herosheet.domain.model.SubclassDef
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the features of the real SRD pack do to a sheet (`mechanics.json`, ADR-032). */
class SrdMechanicsTest {
    private val index =
        File("content/srd-2024").let { dir ->
            val pack = HeroSheetJson.decodeFromString(ContentPack.serializer(), File(dir, "pack.json").readText())
            ContentLoader.load(listOf(PackFiles(pack, pack.files.associateWith { File(dir, it).readText() })))
        }
    private val engine = CharacterEngine(index)

    /** STR 15, DEX 14, CON 13, INT 12, WIS 10, CHA 8 unless [scores] says otherwise. */
    private fun character(
        classId: String = "srd-2024:fighter",
        level: Int = 1,
        subclassId: String? = null,
        species: String = "srd-2024:human",
        background: String = "srd-2024:sage",
        scores: Map<Ability, Int> = Ability.entries.zip(listOf(15, 14, 13, 12, 10, 8)).toMap(),
        choices: Map<String, List<String>> = emptyMap(),
    ) = Character(
        id = "test",
        name = "Test",
        ruleset = Ruleset.RULES_2024,
        packs = listOf("srd-2024"),
        build =
            CharacterBuild(
                abilityScores = AbilityScoresBuild(AbilityMethod.MANUAL, scores),
                speciesId = species,
                backgroundId = background,
                classes = listOf(ClassLevel(classId, subclassId = subclassId, level = level)),
                choices = choices,
            ),
    )

    /** Answers every open choice, taking options from position [offset] on, until nothing new appears. */
    private fun decided(start: Character, offset: Int = 0): Pair<Character, CharacterSheet> {
        var c = start
        repeat(MAX_ROUNDS) {
            val sheet = engine.compute(c)
            val open = sheet.choices.filter { it.key !in c.build.choices }
            if (open.isEmpty()) return c to sheet
            val picks =
                open.associate { choice ->
                    assertTrue(choice.options.size >= choice.choose, "too few options for ${choice.key}")
                    val from = offset % choice.options.size
                    choice.key to
                        (choice.options.drop(from) + choice.options.take(from)).take(choice.choose).map { it.id }
                }
            c = c.copy(build = c.build.copy(choices = c.build.choices + picks))
        }
        error("choices keep appearing")
    }

    private fun check(sheet: CharacterSheet, label: String) {
        assertEquals(emptyList(), sheet.unresolved, label)
        assertEquals(emptyList(), sheet.warnings, label)
        val ids = sheet.resources.map { it.id }
        assertEquals(ids.distinct(), ids, "$label: a resource is granted twice")
        sheet.resources.forEach { assertTrue(it.max >= 1, "$label: ${it.id} has no uses") }
        sheet.actions.forEach { a ->
            assertTrue(a.name.isNotBlank(), label)
            a.resourceId?.let { assertTrue(it in ids, "$label: ${a.name} spends the missing resource $it") }
        }
    }

    @Test
    fun theSrdLoadsWithoutProblems() = assertEquals(emptyList(), index.problems)

    @Test
    fun everyClassAndSubclassComputesAtEveryLevel() {
        for (cls in index.all<ClassDef>()) {
            val subclasses = index.all<SubclassDef>().filter { it.classId == cls.id }
            assertTrue(subclasses.isNotEmpty(), cls.id)
            for (sub in subclasses) {
                for (level in 1..20) {
                    val (_, sheet) = decided(character(cls.id, level, sub.id.takeIf { level >= cls.subclassLevel }))
                    check(sheet, "${sub.id} level $level")
                }
            }
        }
    }

    @Test
    fun everySpeciesVariantAndFeatChoiceComputes() {
        for (species in index.all<SpeciesDef>()) {
            for (offset in 0 until maxOf(1, species.variants.size)) {
                val (_, sheet) = decided(character(level = 20, species = species.id), offset)
                check(sheet, "${species.id} option $offset")
            }
        }
    }

    @Test
    fun theCriminalsAlertAddsTheProficiencyBonusToInitiative() {
        val sheet = engine.compute(character(level = 5, background = "srd-2024:criminal"))
        assertEquals(2 + 3, sheet.initiative)
    }

    @Test
    fun theMonkFightsAndDefendsUnarmored() {
        val scores = Ability.entries.associateWith { 10 } + mapOf(Ability.DEX to 16, Ability.WIS to 14)
        val sheet = engine.compute(character("srd-2024:monk", level = 5, scores = scores))
        assertEquals(10 + 3 + 2, sheet.armorClass)
        val strike = sheet.attacks.single()
        assertTrue(strike.unarmed)
        assertEquals(8, strike.die)
        assertEquals(3 + 3, strike.toHit)
        assertEquals(3, strike.damageBonus)
        assertEquals(40, sheet.speeds["walk"])
        assertEquals(5, sheet.resourcesMax["focus-points"])
    }

    @Test
    fun theBarbarianAddsConstitutionToArmorClass() {
        val sheet = engine.compute(character("srd-2024:barbarian"))
        assertEquals(10 + 2 + 1, sheet.armorClass)
        assertEquals(2, sheet.resourcesMax["rage"])
    }

    @Test
    fun theDwarfHasOneMoreHitPointPerLevel() {
        val human = engine.compute(character(level = 7))
        val dwarf = engine.compute(character(level = 7, species = "srd-2024:dwarf"))
        assertEquals(human.hpMax + 7, dwarf.hpMax)
        assertTrue("ref:damage/poison" in dwarf.resistances)
    }

    @Test
    fun subclassSpellsArriveAtTheirClassLevel() {
        fun spells(level: Int) =
            engine.compute(character("srd-2024:paladin", level, "srd-2024:oath-of-devotion")).alwaysPrepared
        assertTrue("srd-2024:shield-of-faith" in spells(3))
        assertTrue("srd-2024:zone-of-truth" !in spells(4))
        assertTrue("srd-2024:zone-of-truth" in spells(5))
        assertTrue("srd-2024:flame-strike" !in spells(16))
        assertTrue("srd-2024:flame-strike" in spells(17))
    }

    @Test
    fun fontOfInspirationChangesWhenTheUsesComeBack() {
        fun uses(level: Int) =
            engine.compute(character("srd-2024:bard", level)).resources.single { it.id == "bardic-inspiration" }
        assertEquals(Recharge.LONG_REST, uses(4).recharge)
        assertEquals(Recharge.SHORT_REST, uses(5).recharge)
        assertEquals("Bardic Inspiration", uses(5).name)
    }

    private companion object {
        const val MAX_ROUNDS = 5
    }
}
