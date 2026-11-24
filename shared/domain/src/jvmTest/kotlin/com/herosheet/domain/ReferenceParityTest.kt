package com.herosheet.domain

import com.herosheet.domain.engine.CharacterEngine
import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.engine.ContentLoader
import com.herosheet.domain.engine.HeroSheetJson
import com.herosheet.domain.engine.PackFiles
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.ContentPack
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Parity with the Python prototype: `python3 docs/data-model/tools/check.py docs/data-model/examples`.
 * Expected values below are that script's output for example-paladin.json.
 */
class ReferenceParityTest {
    private val examples = File("../../docs/data-model/examples")

    private fun loadPack(id: String): PackFiles {
        val dir = File(examples, "content/$id")
        val pack = HeroSheetJson.decodeFromString(ContentPack.serializer(), File(dir, "pack.json").readText())
        return PackFiles(pack, pack.files.associateWith { File(dir, it).readText() })
    }

    private fun character(): Character =
        HeroSheetJson.decodeFromString(
            Character.serializer(),
            File(examples, "characters/example-paladin.json").readText(),
        )

    private fun index(character: Character): ContentIndex = ContentLoader.load(character.packs.map(::loadPack))

    @Test
    fun contentLoadsWithoutProblems() {
        val idx = index(character())
        assertEquals(emptyList(), idx.problems)
        assertEquals(7, idx.entities.size) // as in the prototype
    }

    @Test
    fun matchesPythonReferenceForExamplePaladin() {
        val c = character()
        val sheet = CharacterEngine(index(c)).compute(c)

        assertEquals(5, sheet.level)
        assertEquals(3, sheet.proficiencyBonus)
        assertEquals(
            mapOf(
                Ability.STR to 15,
                Ability.DEX to 10,
                Ability.CON to 13,
                Ability.INT to 8,
                Ability.WIS to 13,
                Ability.CHA to 16,
            ),
            sheet.abilityScores,
        )
        assertEquals(
            mapOf(
                Ability.STR to 2,
                Ability.DEX to 0,
                Ability.CON to 1,
                Ability.INT to -1,
                Ability.WIS to 1,
                Ability.CHA to 3,
            ),
            sheet.abilityMods,
        )
        assertEquals(44, sheet.hpMax)
        assertEquals(
            mapOf(
                Ability.STR to 2,
                Ability.DEX to 0,
                Ability.CON to 1,
                Ability.INT to -1,
                Ability.WIS to 4,
                Ability.CHA to 6,
            ),
            sheet.saves,
        )
        assertEquals(
            setOf("ref:skill/athletics", "ref:skill/insight", "ref:skill/persuasion", "ref:skill/religion"),
            sheet.proficiencies.getValue("skill"),
        )
        assertEquals(mapOf("stonecunning" to 3, "lay-on-hands" to 25, "channel-divinity" to 2), sheet.resourcesMax)
        assertEquals(listOf(4, 2), sheet.spellSlots)
        assertEquals(14, sheet.spellDc)
        assertEquals(
            setOf(
                "srd-2024:aid",
                "srd-2024:divine-smite",
                "srd-2024:protection-from-evil-and-good",
                "srd-2024:shield-of-faith",
                "srd-2024:zone-of-truth",
            ),
            sheet.alwaysPrepared,
        )
        assertEquals(mapOf("darkvision" to 120), sheet.senses)
        assertEquals(setOf("ref:damage/poison"), sheet.resistances)
        assertEquals(emptyList(), sheet.pendingChoices)
        assertEquals(
            listOf(
                "srd-2024:ability-score-improvement",
                "srd-2024:aid",
                "srd-2024:defense",
                "srd-2024:divine-smite",
                "srd-2024:javelin",
                "srd-2024:longsword",
                "srd-2024:magic-initiate-cleric",
                "srd-2024:protection-from-evil-and-good",
                "srd-2024:zone-of-truth",
            ),
            sheet.unresolved,
        )
        assertTrue(sheet.warnings.isEmpty())
    }
}
