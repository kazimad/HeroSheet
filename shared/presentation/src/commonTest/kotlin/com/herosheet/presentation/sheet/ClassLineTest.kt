package com.herosheet.presentation.sheet

import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.model.AbilityMethod
import com.herosheet.domain.model.AbilityScoresBuild
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.CharacterBuild
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.ClassLevel
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.model.SubclassDef
import kotlin.test.Test
import kotlin.test.assertEquals

class ClassLineTest {
    private val rules = Ruleset.RULES_2024
    private val index =
        ContentIndex(
            listOf(
                ClassDef("t:paladin", "Paladin", rules, hitDie = 10),
                ClassDef("t:wizard", "Wizard", rules, hitDie = 6),
                SubclassDef("t:devotion", "Oath of Devotion", rules, classId = "t:paladin"),
                SubclassDef("t:evoker", "Evoker", rules, classId = "t:wizard"),
            ).associateBy { it.id },
        )

    private fun character(classes: List<ClassLevel>, choices: Map<String, List<String>> = emptyMap()) =
        Character(
            id = "c",
            name = "Aria",
            ruleset = rules,
            build =
                CharacterBuild(
                    AbilityScoresBuild(AbilityMethod.STANDARD_ARRAY, emptyMap()),
                    "t:human",
                    "t:soldier",
                    classes,
                    choices,
                ),
        )

    @Test
    fun withoutASubclassOnlyTheLevelShows() {
        assertEquals("Paladin 2", classLine(character(listOf(ClassLevel("t:paladin", level = 2))), index))
    }

    @Test
    fun subclassFromTheClassLevel() {
        val c = character(listOf(ClassLevel("t:paladin", subclassId = "t:devotion", level = 3)))
        assertEquals("Paladin 3 · Oath of Devotion", classLine(c, index))
    }

    @Test
    fun subclassFromTheSubclassChoice() {
        val c =
            character(
                listOf(ClassLevel("t:paladin", level = 3)),
                mapOf(
                    "t:paladin/subclass#subclass" to listOf("t:devotion"),
                ),
            )
        assertEquals("Paladin 3 · Oath of Devotion", classLine(c, index))
    }

    @Test
    fun multiclassShowsEachClassesOwnSubclass() {
        val c =
            character(
                listOf(
                    ClassLevel("t:paladin", subclassId = "t:devotion", level = 3),
                    ClassLevel("t:wizard", level = 1),
                ),
            )
        assertEquals("Paladin 3 · Oath of Devotion / Wizard 1", classLine(c, index))
    }

    @Test
    fun unknownSubclassIsSkippedInsteadOfShowingAnId() {
        val c = character(listOf(ClassLevel("t:paladin", subclassId = "t:gone", level = 3)))
        assertEquals("Paladin 3", classLine(c, index))
    }
}
