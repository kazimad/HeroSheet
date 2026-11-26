package com.herosheet.domain.engine

import com.herosheet.domain.formula.FormulaException
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.Ability.CHA
import com.herosheet.domain.model.Ability.CON
import com.herosheet.domain.model.Ability.DEX
import com.herosheet.domain.model.Ability.INT
import com.herosheet.domain.model.Ability.STR
import com.herosheet.domain.model.Ability.WIS
import com.herosheet.domain.model.AbilityScoreGrant
import com.herosheet.domain.model.CharacterState
import com.herosheet.domain.model.ClassLevel
import com.herosheet.domain.model.FeatSelection
import com.herosheet.domain.model.InventoryEntry
import com.herosheet.domain.model.ManualOverride
import com.herosheet.domain.model.ModifierGrant
import com.herosheet.domain.model.Recharge
import com.herosheet.domain.model.Ruleset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CharacterEngineTest {
    private val index = TestContent.index()
    private val engine = CharacterEngine(index)

    private val fighterSkills = mapOf("t:fighter#skills" to listOf("ref:skill/athletics", "ref:skill/stealth"))
    private val asi = mapOf("t:noble#asi" to listOf("ref:ability/str", "ref:ability/dex", "ref:ability/cha"))
    private val baseChoices = fighterSkills + asi

    private fun fighter(
        level: Int,
        scores: Map<Ability, Int> = mapOf(CON to 14),
        vararg extra: Pair<String, List<String>>,
    ) = TestContent.character(
        classes = listOf(ClassLevel("t:fighter", level = level)),
        scores = Ability.entries.associateWith { 10 } + scores,
        choices = baseChoices + extra,
    )

    @Test
    fun abilityModifierRoundsDown() {
        assertEquals(-1, CharacterEngine.mod(9))
        assertEquals(-5, CharacterEngine.mod(1))
        assertEquals(0, CharacterEngine.mod(11))
        assertEquals(5, CharacterEngine.mod(20))
        assertEquals(10, CharacterEngine.mod(30))
    }

    @Test
    fun levelOneBoundary() {
        val s = engine.compute(fighter(1))
        assertEquals(1, s.level)
        assertEquals(2, s.proficiencyBonus)
        // CON 14 stays 14 (Stout's +2 is capped at max 14) -> +2; level 1 takes the maximum die: 10 + 2.
        assertEquals(14, s.abilityScores.getValue(CON))
        assertEquals(12, s.hpMax)
        assertEquals(emptyList(), s.spellSlots)
        assertNull(s.spellDc)
        assertEquals(mapOf(10 to 1), s.hitDice)
        assertEquals(listOf("Second Wind"), s.resources.map { it.name })
        assertFalse(s.actions.any { it.name == "Action Surge" })
    }

    @Test
    fun levelTwentyBoundary() {
        val s = engine.compute(fighter(20))
        assertEquals(6, s.proficiencyBonus)
        // level 1: 10 + 2; levels 2..20: average 6 + 2 each
        assertEquals(12 + 19 * 8, s.hpMax)
        assertEquals(1, s.attackModifier)
        val surge = s.actions.single { it.name == "Action Surge" }
        assertEquals(1, surge.maxUses)
        assertEquals(Recharge.SHORT_REST, surge.recharge)
        assertEquals("action-surge", surge.resourceId)
    }

    @Test
    fun proficiencyBonusSteps() {
        val expected = mapOf(1 to 2, 4 to 2, 5 to 3, 8 to 3, 9 to 4, 12 to 4, 13 to 5, 16 to 5, 17 to 6, 20 to 6)
        for ((level, bonus) in expected) {
            assertEquals(
                bonus,
                engine.compute(fighter(level)).proficiencyBonus,
                "level $level",
            )
        }
    }

    @Test
    fun outOfRangeLevelsWarnButDoNotCrash() {
        assertTrue(engine.compute(fighter(25)).warnings.isNotEmpty())
        assertTrue(engine.compute(fighter(0)).warnings.isNotEmpty())
        val none = engine.compute(TestContent.character(classes = emptyList()))
        assertEquals(1, none.level)
        assertEquals(0, none.hpMax)
    }

    @Test
    fun hpRollsReplaceAverage() {
        val c =
            TestContent.character(
                classes = listOf(ClassLevel("t:fighter", level = 3, hpRolls = listOf(0, 10, 1))),
                choices = baseChoices,
            )
        // con 12 (+1): lvl1 10+1, lvl2 roll 10+1, lvl3 roll 1+1
        assertEquals(11 + 11 + 2, engine.compute(c).hpMax)
    }

    @Test
    fun speciesAndBackgroundGrants() {
        val s = engine.compute(fighter(1))
        assertEquals(mapOf("darkvision" to 60), s.senses)
        assertEquals(setOf("ref:damage/poison"), s.resistances)
        assertEquals(25, s.speeds["walk"])
        assertEquals(17, s.speeds["swim"])
        assertTrue(s.skills.getValue("ref:skill/history").expertise)
        assertEquals(0 + 2 * 2, s.skills.getValue("ref:skill/history").bonus)
        assertEquals(CHA, s.skills.getValue("ref:skill/persuasion").ability)
        assertEquals(
            setOf(
                "ref:skill/athletics",
                "ref:skill/stealth",
                "ref:skill/persuasion",
                "ref:skill/history",
            ),
            s.skills
                .filterValues {
                    it.proficient
                }.keys,
        )
        assertEquals(setOf("ref:save/str", "ref:save/con"), s.proficiencies.getValue("save"))
    }

    @Test
    fun abilityScoreGrantRespectsMax() {
        // Stout: CON +2 / STR +1 with max 14. A score already at the max is not reduced nor raised.
        val capped = engine.compute(fighter(1, mapOf(CON to 14, STR to 14)))
        assertEquals(14, capped.abilityScores.getValue(CON))
        assertEquals(15, capped.abilityScores.getValue(STR)) // +0 from Stout, +1 from the background choice
        val low = engine.compute(fighter(1, mapOf(CON to 10, STR to 10)))
        assertEquals(12, low.abilityScores.getValue(CON))
        assertEquals(12, low.abilityScores.getValue(STR)) // +1 Stout, +1 background
    }

    @Test
    fun backgroundIncreaseNeverRaisesAScoreAbove20() {
        // STR 19 + 2 from the background (+1 picked twice) stays at 20; DEX 10 + 1 = 11 is unaffected.
        val c =
            fighter(
                1,
                mapOf(CON to 14, STR to 19),
                "t:noble#asi" to listOf("ref:ability/str", "ref:ability/str", "ref:ability/dex"),
            )
        val s = engine.compute(c)
        assertEquals(20, s.abilityScores.getValue(STR))
        assertEquals(11, s.abilityScores.getValue(DEX))
    }

    @Test
    fun speciesWithSeveralSizesAsksForOne() {
        val key = "t:folk#size"
        val c =
            TestContent.character(
                classes = listOf(ClassLevel("t:fighter", level = 1)),
                species = "t:folk",
                choices = baseChoices,
            )
        val missing = engine.compute(c)
        assertNull(missing.size)
        assertTrue(missing.pendingChoices.any { it.key == key })
        val info = missing.choices.single { it.key == key }
        assertEquals(listOf("ref:size/small", "ref:size/medium"), info.options.map { it.id })

        val small =
            engine.compute(
                c.copy(
                    build =
                        c.build.copy(
                            choices =
                                c.build.choices + (key to listOf("ref:size/small")),
                        ),
                ),
            )
        assertEquals("small", small.size)
        assertTrue(small.pendingChoices.none { it.key == key })

        // One size: no question, the sheet just shows it.
        val dwarf = engine.compute(fighter(1))
        assertEquals("medium", dwarf.size)
        assertTrue(dwarf.choices.none { it.key.endsWith("#size") })
    }

    @Test
    fun subclassGrantsSpellcastingWhenTheClassHasNone() {
        val knight3 =
            fighter(3).let {
                it.copy(build = it.build.copy(classes = listOf(ClassLevel("t:fighter", "t:knight", 3))))
            }
        val s3 = engine.compute(knight3)
        assertEquals(listOf(2), s3.spellSlots) // third caster: class level 3 -> caster level 1
        val casting = s3.spellcasting.single()
        assertEquals("t:fighter", casting.classId)
        assertEquals("t:list/wizard", casting.spellList)
        assertEquals(2, casting.cantripsKnown)
        assertEquals(3, casting.spellsPrepared)

        val knight7 = knight3.copy(build = knight3.build.copy(classes = listOf(ClassLevel("t:fighter", "t:knight", 7))))
        assertEquals(listOf(4, 2), engine.compute(knight7).spellSlots) // caster level 3

        // Multiclass: Fighter 3 (Knight) + Wizard 3 -> caster level 1 + 3 = 4.
        val multi =
            knight3.copy(
                build =
                    knight3.build.copy(
                        classes = listOf(ClassLevel("t:fighter", "t:knight", 3), ClassLevel("t:wizard", level = 3)),
                    ),
            )
        assertEquals(listOf(4, 3), engine.compute(multi).spellSlots)
    }

    @Test
    fun subclassVariantsArePickedByAFeatureChoice() {
        val base =
            fighter(
                5,
            ).let { it.copy(build = it.build.copy(classes = listOf(ClassLevel("t:fighter", "t:knight", 5)))) }
        val key = "t:knight/maneuvers#pick"
        val info = engine.compute(base).choices.single { it.key == key }
        assertEquals(listOf("Trip Attack", "Parry", "Rally"), info.options.map { it.name })

        val picked =
            base.copy(
                build =
                    base.build.copy(
                        choices =
                            base.build.choices + (key to listOf("t:knight/m-trip", "t:knight/m-parry")),
                    ),
            )
        val s = engine.compute(picked)
        assertEquals(5, s.resources.single { it.id == "trip" }.max) // class_level of the fighter
        assertTrue(s.actions.any { it.name == "Parry" })
        assertTrue(s.pendingChoices.none { it.key == key })
        assertTrue(s.unresolved.none { it.startsWith("t:knight/") })
    }

    @Test
    fun skillAndSaveBonuses() {
        val s = engine.compute(fighter(5, mapOf(STR to 16)))
        // STR 16 (Stout capped at 16) + 1 (background) = 17 -> +3; proficient STR save / Athletics at +3.
        assertEquals(3 + 3, s.saves.getValue(STR))
        assertEquals(3 + 3, s.skills.getValue("ref:skill/athletics").bonus)
        assertEquals(0, s.saves.getValue(WIS))
        assertEquals(s.abilityMods.getValue(DEX), s.initiative)
    }

    @Test
    fun multiclassSlotsHitDiceAndGrants() {
        val classes =
            listOf(ClassLevel("t:wizard", level = 3), ClassLevel("t:paladin", level = 5, hpRolls = listOf(0, 1)))
        val c = TestContent.character(classes = classes, choices = asi)
        val s2024 = engine.compute(c)
        assertEquals(8, s2024.level)
        assertEquals(listOf(4, 3, 3), s2024.spellSlots) // 3 + ceil(5/2) = 6
        assertEquals(mapOf(6 to 3, 10 to 5), s2024.hitDice)
        assertTrue("ref:weapon/martial" in s2024.proficiencies.getValue("weapon")) // multiclass grants only
        assertFalse("ref:save/wis" in s2024.proficiencies.getOrElse("save") { emptySet() }) // not starting grants
        assertEquals(2, s2024.spellcasting.size)
        assertEquals(CHA, s2024.spellcasting[1].ability)
        assertEquals(5 * 5, s2024.resources.single { it.id == "loh" }.max)
        assertEquals(2, s2024.resources.single { it.id == "cd" }.max)

        val s2014 = engine.compute(c.copy(ruleset = Ruleset.RULES_2014))
        assertEquals(listOf(4, 3, 2), s2014.spellSlots) // 3 + floor(5/2) = 5
    }

    @Test
    fun singleHalfCasterAfterNonCasterUsesOwnTable() {
        val c =
            TestContent.character(
                classes = listOf(ClassLevel("t:fighter", level = 4), ClassLevel("t:paladin", level = 5)),
                choices = baseChoices,
            )
        assertEquals(listOf(4, 2), engine.compute(c).spellSlots)
    }

    @Test
    fun spellcastingNumbersAndFormulas() {
        val c =
            TestContent.character(
                classes = listOf(ClassLevel("t:wizard", level = 4)),
                scores = Ability.entries.associateWith { 10 } + (INT to 16),
                choices = asi,
            )
        val sc = engine.compute(c).spellcasting.single()
        assertEquals(8 + 2 + 3, sc.spellDc)
        assertEquals(2 + 3, sc.spellAttack)
        assertEquals(4, sc.cantripsKnown)
        assertEquals(3 + 4, sc.spellsPrepared)

        val p = TestContent.character(classes = listOf(ClassLevel("t:paladin", level = 6)), choices = asi)
        assertNull(
            engine
                .compute(p)
                .spellcasting
                .single()
                .spellsPrepared,
        ) // table has only 5 rows
        assertNull(
            engine
                .compute(p)
                .spellcasting
                .single()
                .cantripsKnown,
        )
    }

    @Test
    fun pactMagic() {
        val c = TestContent.character(classes = listOf(ClassLevel("t:warlock", level = 3)), choices = asi)
        val s = engine.compute(c)
        assertEquals(emptyList(), s.spellSlots)
        assertEquals(PactSlots(count = 2, slotLevel = 2), s.pactSlots)
        val broken = TestContent.character(classes = listOf(ClassLevel("t:warlock2", level = 3)), choices = asi)
        assertNull(engine.compute(broken).pactSlots)
        assertNull(engine.compute(fighter(1)).pactSlots)
    }

    @Test
    fun replacesDisablesTheReplacedFeature() {
        fun wisSave(level: Int) =
            engine.compute(
                TestContent.character(classes = listOf(ClassLevel("t:paladin", level = level)), choices = asi),
            )
        val before = wisSave(2)
        assertTrue(before.features.any { it.id == "t:paladin/aura" })
        // WIS 10 (+0), proficient (+2), Aura adds max(1, cha_mod) = +1.
        assertEquals(3, before.saves.getValue(WIS))

        val after = wisSave(3)
        assertFalse(after.features.any { it.id == "t:paladin/aura" })
        assertTrue(after.features.any { it.id == "t:paladin/aura-plus" })
        assertEquals(2, after.saves.getValue(WIS)) // the replaced Aura no longer contributes
    }

    @Test
    fun conditionalModifiersAreListedNotApplied() {
        val s =
            engine.compute(
                TestContent.character(classes = listOf(ClassLevel("t:paladin", level = 2)), choices = asi),
            )
        val cond = s.conditionalModifiers.single()
        assertEquals("save:dex", cond.target)
        assertEquals("while raging", cond.condition)
        assertEquals(1, cond.value)
        assertEquals(0, s.saves.getValue(DEX))
    }

    @Test
    fun patchAppendedFeatureIsPickedUp() {
        val patch = """{"type":"patch","target":"t:fighter","op":"append","path":"features","value":
            [{"id":"t:fighter/extra","name":"Extra","level":1,"grants":[{"type":"modifier","target":"initiative","value":"4"}]}]}"""
        val patched = CharacterEngine(TestContent.index(patches = listOf(patch)))
        assertEquals(4, patched.compute(fighter(1)).initiative)
        assertEquals(0, engine.compute(fighter(1)).initiative)
    }

    @Test
    fun missingIncompleteAndInvalidChoicesArePending() {
        val missing = engine.compute(TestContent.character(classes = listOf(ClassLevel("t:fighter", level = 1))))
        assertEquals(
            setOf("t:fighter#skills" to PendingReason.MISSING, "t:noble#asi" to PendingReason.MISSING),
            missing.pendingChoices.map { it.key to it.reason }.toSet(),
        )

        val incomplete =
            engine.compute(
                TestContent.character(
                    classes = listOf(ClassLevel("t:fighter", level = 1)),
                    choices = asi + mapOf("t:fighter#skills" to listOf("ref:skill/athletics")),
                ),
            )
        val p = incomplete.pendingChoices.single()
        assertEquals(PendingReason.INCOMPLETE, p.reason)
        assertEquals(1, p.picked)
        assertEquals(2, p.choose)
        assertTrue("ref:skill/athletics" in incomplete.proficiencies.getValue("skill")) // partial picks still apply

        val invalid =
            engine.compute(
                TestContent.character(
                    classes = listOf(ClassLevel("t:fighter", level = 1)),
                    choices = asi + mapOf("t:fighter#skills" to listOf("ref:skill/athletics", "ref:skill/arcana")),
                ),
            )
        assertEquals(PendingReason.INVALID, invalid.pendingChoices.single().reason)
        assertTrue(
            invalid.pendingChoices
                .single()
                .detail!!
                .contains("ref:skill/arcana"),
        )
    }

    @Test
    fun abilityIncreaseOfThreeOnOneScoreIsInvalid() {
        val bad = mapOf("t:noble#asi" to listOf("ref:ability/str", "ref:ability/str", "ref:ability/str"))
        val s =
            engine.compute(
                TestContent.character(
                    classes = listOf(ClassLevel("t:fighter", level = 1)),
                    choices =
                        fighterSkills + bad,
                ),
            )
        assertEquals(PendingReason.INVALID, s.pendingChoices.single().reason)

        val ok = mapOf("t:noble#asi" to listOf("ref:ability/str", "ref:ability/str", "ref:ability/dex")) // +2 / +1
        val s2 =
            engine.compute(
                TestContent.character(
                    classes = listOf(ClassLevel("t:fighter", level = 1)),
                    choices =
                        fighterSkills + ok,
                ),
            )
        assertEquals(emptyList(), s2.pendingChoices)
        assertEquals(13, s2.abilityScores.getValue(STR)) // 10 + 1 (Stout) + 2 (background)
    }

    @Test
    fun unknownIdsAreReportedNotFatal() {
        val c =
            TestContent.character(
                classes =
                    listOf(
                        ClassLevel("t:ghost", subclassId = "t:ghost-sub", level = 3),
                        ClassLevel("t:fighter", subclassId = "t:champion", level = 3),
                    ),
                species = "t:nobody",
                choices = asi + fighterSkills,
                feats = listOf(FeatSelection("t:missing-feat", "x")),
            )
        val s = engine.compute(c)
        assertEquals(listOf("t:ghost", "t:missing-feat", "t:nobody"), s.unresolved) // sorted, no duplicates
        assertEquals(30, s.speeds["walk"]) // falls back to the default speed
        assertEquals(setOf("t:spark"), s.alwaysPrepared) // the resolvable subclass still contributes
    }

    @Test
    fun wrongEntityTypeCountsAsUnresolved() {
        val c = TestContent.character(classes = listOf(ClassLevel("t:dwarf", level = 1)), choices = asi)
        val s = engine.compute(c)
        assertTrue("t:dwarf" in s.unresolved)
        assertTrue(s.warnings.any { it.contains("t:dwarf") })
        assertEquals(0, s.hpMax)
    }

    @Test
    fun grantedFeatsApplyAndChoicesRoute() {
        val feats = listOf(FeatSelection("t:lucky", "t:noble"), FeatSelection("t:defense", "x"))
        val choices =
            baseChoices +
                mapOf(
                    "t:lucky#cantrip" to listOf("t:spark"),
                    "t:lucky#always" to listOf("t:bolt"),
                    "t:lucky#tool" to listOf("ref:tool/a"),
                    "t:lucky#style" to listOf("t:defense"),
                    "t:lucky#sub" to listOf("t:champion"),
                    "t:lucky#feature" to listOf("t:f1"),
                    "t:lucky#item" to listOf("t:sword"),
                )
        val s =
            engine.compute(
                TestContent.character(
                    classes = listOf(ClassLevel("t:fighter", level = 1)),
                    choices = choices,
                    feats = feats,
                ),
            )
        assertEquals(emptyList(), s.pendingChoices)
        assertEquals(setOf("t:spark"), s.grantedSpells)
        assertEquals(setOf("t:bolt"), s.alwaysPrepared)
        assertTrue("ref:tool/a" in s.expertise)
        assertEquals(11, s.armorClass) // 10 + DEX +0 + Defense +1
        assertEquals(listOf("t:f1"), s.unresolved.filter { it == "t:f1" })
    }

    @Test
    fun armorClassFromEquipment() {
        fun ac(vararg items: String, dex: Int = 14): Int {
            val inv = items.map { InventoryEntry(id = it, equipped = true) }
            val c =
                TestContent.character(
                    classes = listOf(ClassLevel("t:fighter", level = 1)),
                    scores = Ability.entries.associateWith { 10 } + (DEX to dex),
                    choices = baseChoices,
                    state = CharacterState(inventory = inv),
                )
            return engine.compute(c).armorClass
        }
        // DEX 14 + 1 (background choice) = 15 -> +2
        assertEquals(10 + 2, ac())
        assertEquals(16, ac("t:chain")) // heavy: dexCap 0
        assertEquals(14 + 2, ac("t:scale")) // medium cap 2
        assertEquals(11 + 2, ac("t:leather")) // light, uncapped
        assertEquals(16 + 2, ac("t:chain", "t:shield"))
        assertEquals(16 + 3, ac("t:chain", "t:shield2"))
        assertEquals(10 + 2, ac("t:club")) // not armor
        // Heavy armor ignores Dexterity entirely, penalties included; medium armor keeps a penalty.
        assertEquals(16, ac("t:chain", dex = 8))
        assertEquals(14 - 1, ac("t:scale", dex = 8))
        val unknown =
            engine.compute(
                TestContent.character(
                    classes = listOf(ClassLevel("t:fighter", level = 1)),
                    choices = baseChoices,
                    state =
                        CharacterState(
                            inventory =
                                listOf(
                                    InventoryEntry("t:nope", equipped = true),
                                    InventoryEntry(null, "Letter", equipped = true),
                                    InventoryEntry("t:chain"),
                                ),
                        ),
                ),
            )
        assertEquals(listOf("t:nope"), unknown.unresolvedInventory)
        assertFalse("t:nope" in unknown.unresolved)
    }

    @Test
    fun manualOverridesWin() {
        val overrides =
            listOf(
                ManualOverride("ac", 20),
                ManualOverride("hp_max", 99),
                ManualOverride("initiative", 7),
                ManualOverride("speed", 40),
                ManualOverride("save:str", 9),
                ManualOverride("skill:athletics", 11),
            )
        val s =
            engine.compute(
                TestContent.character(
                    classes = listOf(ClassLevel("t:fighter", level = 1)),
                    choices = baseChoices,
                    overrides = overrides,
                ),
            )
        assertEquals(20, s.armorClass)
        assertEquals(99, s.hpMax)
        assertEquals(7, s.initiative)
        assertEquals(40, s.speeds["walk"])
        assertEquals(9, s.saves.getValue(STR))
        assertEquals(11, s.skills.getValue("ref:skill/athletics").bonus)

        val casterOverrides = listOf(ManualOverride("spell_dc", 18), ManualOverride("spell_attack", 10))
        val sc =
            engine
                .compute(
                    TestContent.character(
                        classes = listOf(ClassLevel("t:wizard", level = 1)),
                        choices = asi,
                        overrides = casterOverrides,
                    ),
                ).spellcasting
                .single()
        assertEquals(18, sc.spellDc)
        assertEquals(10, sc.spellAttack)
    }

    @Test
    fun formulaErrorsNameTheEntity() {
        val bad = """{"id":"t:badclass","type":"class","name":"Bad","ruleset":"5e-2024","hitDie":8,"features":[
            {"id":"t:badclass/f","name":"F","level":1,"grants":[{"type":"resource","id":"r","name":"R","max":"nonsense + 1","recharge":"none"}]}]}"""
        val e = CharacterEngine(TestContent.index(listOf(bad)))
        val ex =
            assertFailsWith<FormulaException> {
                e.compute(TestContent.character(classes = listOf(ClassLevel("t:badclass", level = 1)), choices = asi))
            }
        assertEquals("t:badclass/f", ex.entityId)
    }

    @Test
    fun choiceOptionsFromListsAndFilters() {
        val lucky = index.find<com.herosheet.domain.model.FeatDef>("t:lucky")!!

        fun choice(id: String) =
            lucky.grants.filterIsInstance<com.herosheet.domain.model.ChoiceGrant>().single {
                it.id ==
                    id
            }
        assertEquals(listOf("t:spark"), ChoiceOptions.forChoice(choice("cantrip"), index).map { it.id })
        assertEquals(listOf("t:bolt", "t:spark"), ChoiceOptions.forChoice(choice("always"), index).map { it.id })
        assertEquals(listOf("ref:tool/a", "ref:tool/b"), ChoiceOptions.forChoice(choice("tool"), index).map { it.id })
        assertEquals(listOf("A", "B"), ChoiceOptions.forChoice(choice("tool"), index).map { it.name })
        assertEquals(listOf("t:defense"), ChoiceOptions.forChoice(choice("style"), index).map { it.id })
        assertEquals(emptyList(), ChoiceOptions.forChoice(choice("sub"), index))
        assertEquals(listOf("t:sword"), ChoiceOptions.forChoice(choice("item"), index).map { it.id })
        // unknown spell list yields nothing
        val unknownList =
            choice("cantrip").let {
                it.copy(from = it.from.copy(filter = it.from.filter!!.copy(spellList = "t:none")))
            }
        assertEquals(emptyList(), ChoiceOptions.forChoice(unknownList, index))
        // every entity type is classified
        listOf(
            "class",
            "subclass",
            "species",
            "background",
            "feat",
            "spell",
            "spell_list",
            "item",
            "reference",
        ).forEach { type ->
            val f =
                choice(
                    "cantrip",
                ).copy(
                    from =
                        com.herosheet.domain.model.ChoiceSource(
                            filter =
                                com.herosheet.domain.model
                                    .ChoiceFilter(type = type),
                        ),
                )
            assertTrue(ChoiceOptions.forChoice(f, index).isNotEmpty(), type)
        }
    }

    @Test
    fun pickedSpeciesVariantBecomesActive() {
        val header = """"ruleset":"5e-2024","source":{"pack":"t"}"""
        val elf =
            """
            {"id":"t:elf","type":"species","name":"Elf",$header,"speed":30,"features":[
              {"id":"t:elf/lineage","name":"Lineage","grants":[{"type":"choice","id":"lineage","prompt":"Lineage",
               "choose":1,"from":{"options":["t:elf/high","t:elf/wood"]},"grant":{"type":"feature"}}]}],
             "variants":[
              {"id":"t:elf/high","name":"High","grants":[{"type":"sense","sense":"darkvision","range":60}]},
              {"id":"t:elf/wood","name":"Wood","grants":[{"type":"sense","sense":"darkvision","range":30}]}]}
            """.trimIndent()
        val withElf = CharacterEngine(TestContent.index(extra = listOf(elf)))
        val classes = listOf(ClassLevel("t:fighter", level = 1))

        val none = withElf.compute(TestContent.character(classes, species = "t:elf", choices = baseChoices))
        assertTrue(none.pendingChoices.any { it.key == "t:elf/lineage#lineage" })
        assertNull(none.senses["darkvision"])

        val picked =
            withElf.compute(
                TestContent.character(
                    classes,
                    species = "t:elf",
                    choices = baseChoices + ("t:elf/lineage#lineage" to listOf("t:elf/high")),
                ),
            )
        assertEquals(60, picked.senses["darkvision"])
        assertTrue(picked.pendingChoices.none { it.key.startsWith("t:elf") })
        assertEquals(emptyList(), picked.unresolved)
    }

    @Test
    fun equippedMagicItemGrantsApplyOnlyWhileEquipped() {
        val ring =
            """
            {"id":"t:ring-of-protection","type":"item","name":"Ring of Protection","ruleset":"5e-2024",
            "source":{"pack":"t"},"category":"magic","magic":{"rarity":"rare","attunement":true,"grants":[
              {"type":"modifier","target":"ac","value":"1"},
              {"type":"modifier","target":"save:wis","value":"1"},
              {"type":"resistance","damageTypes":["ref:damage/fire"]}]}}
            """.trimIndent()
        val withRing = CharacterEngine(TestContent.index(extra = listOf(ring)))
        val worn =
            fighter(
                1,
            ).copy(state = CharacterState(inventory = listOf(InventoryEntry("t:ring-of-protection", equipped = true))))
        val packed = fighter(1).copy(state = CharacterState(inventory = listOf(InventoryEntry("t:ring-of-protection"))))
        val base = withRing.compute(packed)
        val s = withRing.compute(worn)
        assertEquals(base.armorClass + 1, s.armorClass)
        assertEquals(base.saves.getValue(WIS) + 1, s.saves.getValue(WIS))
        assertEquals(base.saves.getValue(STR), s.saves.getValue(STR))
        assertTrue("ref:damage/fire" in s.resistances)
        assertFalse("ref:damage/fire" in base.resistances)
    }

    @Test
    fun customItemEffectsApplyOnlyWhileEquipped() {
        val effects =
            listOf(
                ModifierGrant("ac", "2"),
                ModifierGrant("speed", "10"),
                ModifierGrant("initiative", "-1"),
                ModifierGrant("save:wis", "1"),
                ModifierGrant("skill:stealth", "3"),
                AbilityScoreGrant(bonus = mapOf(STR to 4)),
            )

        fun withItem(equipped: Boolean) =
            fighter(1).copy(
                state =
                    CharacterState(
                        inventory = listOf(InventoryEntry(name = "Amulet", equipped = equipped, grants = effects)),
                    ),
            )
        val base = engine.compute(withItem(equipped = false))
        val worn = engine.compute(withItem(equipped = true))
        assertEquals(base.armorClass + 2, worn.armorClass)
        assertEquals(base.speeds.getValue("walk") + 10, worn.speeds.getValue("walk"))
        assertEquals(base.initiative - 1, worn.initiative)
        assertEquals(base.saves.getValue(WIS) + 1, worn.saves.getValue(WIS))
        assertEquals(
            base.skills.getValue("ref:skill/stealth").bonus + 3,
            worn.skills.getValue("ref:skill/stealth").bonus,
        )
        assertEquals(
            base.skills.getValue("ref:skill/perception").bonus,
            worn.skills.getValue("ref:skill/perception").bonus,
        )
        assertEquals(base.abilityScores.getValue(STR) + 4, worn.abilityScores.getValue(STR))
        assertEquals(base.abilityMods.getValue(STR) + 2, worn.abilityMods.getValue(STR))
        assertEquals(emptyList(), worn.unresolved)
    }

    @Test
    fun statBreakdownsAddUpToTheValues() {
        val c =
            TestContent.character(
                classes = listOf(ClassLevel("t:fighter", level = 5)),
                scores = Ability.entries.associateWith { 10 } + mapOf(DEX to 16),
                choices = baseChoices,
                state =
                    CharacterState(
                        inventory =
                            listOf(
                                InventoryEntry("t:scale", equipped = true),
                                InventoryEntry("t:shield", equipped = true),
                            ),
                    ),
            )
        val s = engine.compute(c)

        fun total(key: String) = s.breakdown.getValue(key).sumOf { it.value }
        assertEquals(s.armorClass, total(StatKeys.AC))
        assertEquals(
            listOf("Scale", "Dexterity modifier (max +2)", "Shield"),
            s.breakdown.getValue(StatKeys.AC).map {
                it.label
            },
        )
        assertEquals(s.initiative, total(StatKeys.INITIATIVE))
        assertEquals(s.speeds.getValue("walk"), total(StatKeys.SPEED))
        assertEquals(3, total(StatKeys.PROFICIENCY))

        val overridden = engine.compute(c.copy(overrides = listOf(ManualOverride("ac", 20))))
        assertEquals(20, overridden.armorClass)
        assertEquals(
            StatPartKind.OVERRIDE,
            overridden.breakdown
                .getValue(StatKeys.AC)
                .last()
                .kind,
        )
    }

    /** The builder computes the class alone (subclass on the Class step) before species and background are picked. */
    @Test
    fun classAloneWithUnknownSpeciesAndBackgroundStillListsClassChoices() {
        val s =
            engine.compute(
                TestContent.character(
                    classes = listOf(ClassLevel("t:fighter", level = 1)),
                    species = "x:none",
                    background = "x:none",
                ),
            )
        assertTrue(s.choices.any { it.key == "t:fighter#skills" })
        assertTrue("x:none" in s.unresolved)
    }
}
