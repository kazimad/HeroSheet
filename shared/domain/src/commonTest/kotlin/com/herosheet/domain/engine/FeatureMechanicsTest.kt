package com.herosheet.domain.engine

import com.herosheet.domain.model.Ability.CON
import com.herosheet.domain.model.Ability.DEX
import com.herosheet.domain.model.Ability.STR
import com.herosheet.domain.model.CharacterState
import com.herosheet.domain.model.ClassLevel
import com.herosheet.domain.model.FeatSelection
import com.herosheet.domain.model.InventoryEntry
import com.herosheet.domain.model.ItemDef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What traits and feats do to the sheet: granted feats, natural weapons, Armor Class formulas, movement. */
class FeatureMechanicsTest {
    private val species =
        """
        {"id":"t:cat","type":"species","name":"Cat",${TestContent.HEADER},"size":["medium"],"speed":30,"features":[
          {"id":"t:cat/claws","name":"Claws","description":"Sharp.","grants":[
            {"type":"attack","die":"6","damageType":"slashing","unarmed":true},
            {"type":"action","actionType":"action"}]},
          {"id":"t:cat/climb","name":"Climbing","grants":[{"type":"speed","mode":"climb","value":"speed"}]},
          {"id":"t:cat/hide","name":"Thick Hide","grants":[
            {"type":"armor_class","value":"10 + dex_mod + con_mod"},
            {"type":"modifier","target":"speed","value":"10","when":"no_heavy_armor"},
            {"type":"modifier","target":"skill:unproficient","value":"floor(prof / 2)"},
            {"type":"resource","id":"hide","max":"prof","recharge":"long_rest"}]},
          {"id":"t:cat/talent","name":"Cat's Talent","grants":[
            {"type":"proficiency","kind":"skill","ids":["ref:skill/stealth"]}]}
        ]}
        """.trimIndent()

    private val engine = CharacterEngine(TestContent.index(extra = listOf(species)))

    private fun sheet(state: CharacterState = CharacterState(), choices: Map<String, List<String>> = emptyMap()) =
        engine.compute(
            TestContent.character(
                classes = listOf(ClassLevel("t:fighter", level = 1)),
                species = "t:cat",
                scores = mapOf(STR to 14, DEX to 14, CON to 16),
                choices = choices,
                state = state,
            ),
        )

    @Test
    fun aFeatGrantedByTheBackgroundApplies() {
        assertTrue("ref:language/cant" in sheet().proficiencies.getValue("language"))
    }

    @Test
    fun naturalWeaponsBecomeAttacksAndNamelessGrantsUseTheFeature() {
        val s = sheet()
        val claws = s.attacks.single()
        assertEquals("Claws", claws.name)
        assertEquals(4, claws.toHit) // STR +2, proficiency +2
        assertEquals(6, claws.die)
        assertEquals(2, claws.damageBonus)
        assertTrue(claws.unarmed)
        assertEquals("Claws" to "Sharp.", s.actions.single().let { it.name to it.description })
        assertEquals("Thick Hide", s.resources.single { it.id == "hide" }.name)
    }

    @Test
    fun movementModesFollowTheWalkingSpeed() {
        val s = sheet()
        assertEquals(40, s.speeds["walk"])
        assertEquals(40, s.speeds["climb"])
        assertEquals(
            "Climbing",
            s.breakdown
                .getValue(StatKeys.movement("climb"))
                .single()
                .label,
        )
        val armored = sheet(CharacterState(inventory = listOf(InventoryEntry(id = "t:chain", equipped = true))))
        assertEquals(30, armored.speeds["walk"])
    }

    @Test
    fun armorClassFormulaAppliesOnlyWithoutArmor() {
        val s = sheet()
        assertEquals(15, s.armorClass)
        assertEquals(
            "Thick Hide",
            s.breakdown
                .getValue(StatKeys.AC)
                .single()
                .label,
        )
        val armored = sheet(CharacterState(inventory = listOf(InventoryEntry(id = "t:chain", equipped = true))))
        assertEquals(16, armored.armorClass)
    }

    @Test
    fun halfProficiencyOnlyForSkillsWithoutProficiency() {
        val s = sheet()
        assertEquals(4, s.skills.getValue("ref:skill/stealth").bonus) // DEX +2, proficiency +2
        assertEquals(3, s.skills.getValue("ref:skill/acrobatics").bonus) // DEX +2, half proficiency
    }

    @Test
    fun choicesTellWhichProficienciesTheCharacterAlreadyHas() {
        val skills = sheet().choices.single { it.key == "t:fighter#skills" }
        assertEquals("Cat's Talent", skills.alreadyHas["ref:skill/stealth"])
        assertNull(skills.alreadyHas["ref:skill/athletics"])
    }

    @Test
    fun expertiseOffersOnlyProficientSkills() {
        val expert =
            """
            {"id":"t:expert","type":"feat","name":"Expert",${TestContent.HEADER},"category":"origin","grants":[
              {"type":"choice","id":"pick","prompt":"Expertise","choose":1,
               "from":{"options":["ref:skill/stealth","ref:skill/arcana"]},
               "grant":{"type":"proficiency","kind":"skill","expertise":true}}]}
            """.trimIndent()
        val s =
            CharacterEngine(TestContent.index(extra = listOf(species, expert))).compute(
                TestContent.character(
                    classes = listOf(ClassLevel("t:fighter", level = 1)),
                    species = "t:cat",
                    feats = listOf(FeatSelection("t:expert", "level")),
                ),
            )
        val choice = s.choices.single { it.key == "t:expert#pick" }
        assertEquals(listOf("ref:skill/stealth"), choice.options.map { it.id })
        assertTrue(choice.alreadyHas.isEmpty())
    }

    @Test
    fun weaponProficiencyMayNameTheWeapon() {
        val sword =
            """
            {"id":"t:item/shortsword","type":"item","name":"Shortsword",${TestContent.HEADER},"category":"weapon",
             "weapon":{"kind":"martial","range":"melee","damage":{"dice":"1d6","type":"ref:damage/piercing"}}}
            """.trimIndent()
        val index = TestContent.index(extra = listOf(sword))
        val item = index.find<ItemDef>("t:item/shortsword")!!
        assertTrue(index.isProficientWith(setOf("ref:weapon/shortswords"), item))
        assertTrue(index.isProficientWith(setOf("ref:weapon/martial-melee"), item))
        assertFalse(index.isProficientWith(setOf("ref:weapon/simple", "ref:weapon/longswords"), item))
    }
}
