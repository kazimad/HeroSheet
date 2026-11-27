package com.herosheet.data

import androidx.room.Room
import com.herosheet.core.AppResult
import com.herosheet.data.content.ContentImporter
import com.herosheet.data.content.RoomContentRepository
import com.herosheet.data.db.HeroSheetDatabase
import com.herosheet.data.db.buildHeroSheetDatabase
import com.herosheet.domain.engine.CharacterEngine
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityMethod
import com.herosheet.domain.model.Character
import com.herosheet.domain.usecase.ApplyChoice
import com.herosheet.domain.usecase.CharacterDraft
import com.herosheet.domain.usecase.CreateCharacter
import com.herosheet.domain.usecase.LevelUp
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The whole flow on the real SRD content: create a Dwarf Paladin, level to 4, pick subclass and feat. */
class SrdCharacterFlowTest {
    private val packs = listOf("srd-2024")

    @Test
    fun paladinFromLevelOneToFour() =
        runBlocking {
            val db = buildHeroSheetDatabase(Room.inMemoryDatabaseBuilder<HeroSheetDatabase>())
            ContentImporter(DirectoryContentSource(File("content")), db.contentDao()).importAll()
            val content = RoomContentRepository(db.contentDao())
            val index = content.loadIndex(packs)
            val engine = CharacterEngine(index)
            val apply = ApplyChoice()

            val draft =
                CharacterDraft(
                    name = "Aria",
                    classId = "srd-2024:paladin",
                    speciesId = "srd-2024:dwarf",
                    backgroundId = "srd-2024:acolyte",
                    method = AbilityMethod.STANDARD_ARRAY,
                    scores =
                        mapOf(
                            Ability.STR to 15,
                            Ability.DEX to 8,
                            Ability.CON to 14,
                            Ability.INT to 10,
                            Ability.WIS to 12,
                            Ability.CHA to 13,
                        ),
                    choices =
                        mapOf(
                            "srd-2024:acolyte#asi" to listOf("ref:ability/wis", "ref:ability/wis", "ref:ability/cha"),
                            "srd-2024:paladin#skills" to listOf("ref:skill/athletics", "ref:skill/insight"),
                        ),
                )
            var c: Character = (CreateCharacter(content)(draft, packs) as AppResult.Success).value
            // d10 + CON 14 (+2) + Dwarven Toughness
            assertEquals(13, c.state.hp.current)
            assertTrue(c.state.inventory.any { it.id == "srd-2024:item/chain-mail" && it.equipped })

            val levelUp = LevelUp(content)
            repeat(3) { c = (levelUp(c, "srd-2024:paladin") as AppResult.Success).value }
            assertEquals(
                4,
                c.build.classes
                    .single()
                    .level,
            )
            // 3 levels at the average (6) + CON 2 + Dwarven Toughness 1 each
            assertEquals(13 + 3 * 9, c.state.hp.current)

            val before = engine.compute(c)
            val keys = before.pendingChoices.map { it.key }
            assertTrue("srd-2024:paladin/subclass#subclass" in keys, keys.toString())
            assertTrue("srd-2024:paladin/fighting-style#feat-fighting_style" in keys, keys.toString())
            assertTrue("srd-2024:paladin/ability-score-improvement#feat-general" in keys, keys.toString())

            c = apply(c, "srd-2024:paladin/subclass#subclass", listOf("srd-2024:oath-of-devotion"))
            c = apply(c, "srd-2024:paladin/fighting-style#feat-fighting_style", listOf("srd-2024:defense"))
            c =
                apply(
                    c,
                    "srd-2024:paladin/ability-score-improvement#feat-general",
                    listOf("srd-2024:ability-score-improvement"),
                )
            c = apply(c, "srd-2024:ability-score-improvement#asi", listOf("ref:ability/str", "ref:ability/str"))
            val after = engine.compute(c)

            assertEquals(emptyList(), after.pendingChoices.map { it.key })
            assertEquals(emptyList(), after.unresolved)
            assertEquals(17, after.abilityScores.getValue(Ability.STR)) // 15 + 2 from the feat
            assertEquals(14, after.abilityScores.getValue(Ability.WIS)) // 12 + 2 from the background
            assertTrue(
                after.features.any { it.id.startsWith("srd-2024:oath-of-devotion/") },
                "subclass features active",
            )
            assertTrue(after.features.any { it.name == "Defense" }, "fighting style feat active")
            assertEquals(listOf(3), after.spellSlots) // half caster, level 4
            db.close()
        }
}
