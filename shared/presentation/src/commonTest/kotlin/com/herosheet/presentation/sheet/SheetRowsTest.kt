package com.herosheet.presentation.sheet

import com.herosheet.domain.engine.CharacterEngine
import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityMethod
import com.herosheet.domain.model.AbilityScoresBuild
import com.herosheet.domain.model.CastingTime
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.CharacterBuild
import com.herosheet.domain.model.CharacterState
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.ClassLevel
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.model.SpellDamage
import com.herosheet.domain.model.SpellDef
import com.herosheet.domain.model.SpellRange
import com.herosheet.presentation.i18n.EnStrings
import kotlin.test.Test
import kotlin.test.assertEquals

/** The flat rows SwiftUI reads (combat strip, ability tiles, spell cards). */
class SheetRowsTest {
    private val rules = Ruleset.RULES_2024

    private fun spell(id: String, name: String, level: Int, damage: List<SpellDamage> = emptyList()) =
        SpellDef(
            "t:$id",
            name,
            rules,
            level = level,
            school = "evocation",
            castingTime = CastingTime(unit = "action"),
            range = SpellRange("ranged", 120),
            concentration = level == 2,
            damage = damage,
        )

    private val state: SheetUiState =
        run {
            val index =
                ContentIndex(
                    listOf(
                        ClassDef("t:wizard", "Wizard", rules, hitDie = 6),
                        spell("web", "Web", 2),
                        spell("bolt", "Fire Bolt", 0, listOf(SpellDamage("1d10", "ref:damage/fire"))),
                        spell("blur", "Blur", 2),
                    ).associateBy { it.id },
                )
            val character =
                Character(
                    id = "c",
                    name = "Aria",
                    ruleset = rules,
                    build =
                        CharacterBuild(
                            AbilityScoresBuild(AbilityMethod.MANUAL, Ability.entries.associateWith { 10 }),
                            "t:human",
                            "t:sage",
                            listOf(ClassLevel("t:wizard", level = 1)),
                        ),
                    state = CharacterState(exhaustion = 2, preparedSpells = listOf("t:web", "t:bolt", "t:blur")),
                )
            SheetUiState(
                loading = false,
                character = character,
                sheet = CharacterEngine(index).compute(character),
                index = index,
            )
        }

    @Test
    fun headerCarriesTheExhaustionLevel() {
        assertEquals(2, state.header(EnStrings)?.exhaustion)
    }

    @Test
    fun abilityRowsNameTheAbilityInFullForScreenReaders() {
        val first = state.abilityRows(EnStrings).first()
        assertEquals("STR" to "Strength", first.name to first.fullName)
    }

    @Test
    fun knownSpellsAreGroupedByLevelThenName() {
        val groups = state.knownSpellGroups(EnStrings)
        assertEquals(listOf("Cantrips", "2nd level"), groups.map { it.heading })
        assertEquals(listOf(listOf("Fire Bolt"), listOf("Blur", "Web")), groups.map { g -> g.spells.map { it.name } })
    }

    @Test
    fun theFilterDropsEmptyLevels() {
        assertEquals(listOf(2), state.knownSpellGroups(EnStrings, " WEB ").map { it.level })
        assertEquals(emptyList(), state.knownSpellGroups(EnStrings, "shield"))
    }

    @Test
    fun aSpellRowHasTheTagsAndTheEffect() {
        val (cantrip, second) = state.knownSpellGroups(EnStrings).map { it.spells.first() }
        assertEquals(listOf("Action", "120 ft"), cantrip.tags)
        assertEquals("1d10 fire", cantrip.effect)
        assertEquals(false to true, cantrip.concentration to second.concentration)
        assertEquals(null, second.effect)
    }
}
