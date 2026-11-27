package com.herosheet.presentation.i18n

import com.herosheet.domain.engine.StatPart
import com.herosheet.domain.engine.StatTerm
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.CoinUnit
import com.herosheet.domain.model.Recharge
import com.herosheet.domain.settings.AppLanguage
import com.herosheet.domain.usecase.AbilityScoreProblem
import com.herosheet.presentation.builder.BuilderStep
import com.herosheet.presentation.compendium.CompendiumCategory
import com.herosheet.presentation.sheet.CustomEffect
import com.herosheet.presentation.sheet.CustomEffectGroup

/**
 * User-facing text produced by the shared layer, plus the names of game terms (abilities, skills, conditions, damage
 * types, ...). One implementation per [AppLanguage] (ADR-029); the compiler makes sure every language has every string.
 * Platform-only text (screen titles, buttons) lives in the platform resources instead.
 *
 * Game content from packs (spell, class, feature names and descriptions) is not translated.
 */
interface Strings {
    // ---- Game terms. Ids are content slugs ("sleight-of-hand", "fire"); unknown slugs fall back to a readable form.

    fun ability(a: Ability): String

    /** "STR" / "СИЛ". */
    fun abilityAbbr(a: Ability): String

    /** Skill by slug ("sleight-of-hand"); null when unknown. */
    fun skill(slug: String): String?

    /** Condition by its stored English name ("Blinded"). */
    fun condition(name: String): String

    /** Lowercase damage type by slug ("fire"). */
    fun damageType(slug: String): String

    fun school(slug: String): String

    fun size(slug: String): String

    fun creatureType(slug: String): String

    fun itemCategory(slug: String): String

    fun featCategory(slug: String): String

    fun weaponProperty(slug: String): String

    fun weaponMastery(slug: String): String

    /** "Simple melee weapon". */
    fun weaponLine(kind: String, range: String): String

    /** Armor training, weapon categories and languages ("ref:armor/light", "ref:language/druidic"); null when not a term. */
    fun proficiencyTerm(type: String, slug: String): String?

    /** Activation of an action ("action", "bonus", "reaction", "free"). */
    fun actionType(type: String): String

    /** Dice notation as written in the language: "2d6 + 3" / "2к6 + 3". */
    fun dice(expr: String): String = expr

    /** Spell components: "V, S, M (a pearl)" / "В, С, М (жемчужина)". */
    fun components(verbal: Boolean, somatic: Boolean, material: String?): String

    /** Movement mode or sense ("walk", "climb", "darkvision"...). */
    fun movementOrSense(key: String): String

    fun coin(unit: CoinUnit): String

    /** Short coin label: "gp" / "зм". */
    fun coinAbbr(slug: String): String

    fun recharge(r: Recharge): String

    /** "Full caster", "Half caster", "Pact magic". */
    fun casterProgression(slug: String): String

    // ---- Units.

    fun feet(n: Int): String

    fun pounds(n: String): String

    // ---- Spells.

    /** Casting time: "Action", "2 actions", "Bonus action", "1 minute", "10 minutes". */
    fun castingTime(amount: Int, unit: String): String

    /** Duration: "1 minute", "8 hours", "Instantaneous", "Until dispelled". */
    fun duration(amount: Int?, unit: String?, type: String): String

    /** Range types other than a distance: "Self", "Touch", "Sight", "Unlimited", "Special", "Ranged". */
    fun rangeType(type: String): String

    /** "15-ft cone". */
    fun area(size: Int, shape: String): String

    /** "Ranged attack" / "Melee attack". */
    fun spellAttack(kind: String): String

    /** "DEX save". */
    fun spellSave(a: Ability): String

    /** "Cantrips", "1st level", "2nd level". */
    fun spellLevelHeading(level: Int): String

    /** Short: "Cantrip" / "Level 3". */
    fun spellLevel(level: Int): String

    /** "Cantrips 2/3 · Prepared 4/5"; [preparedMax] null = no limit. */
    fun spellCounts(cantrips: Int, cantripsMax: Int, prepared: Int, preparedMax: Int?): String

    val concentration: String
    val ritual: String

    // ---- Builder.

    fun builderStep(step: BuilderStep): String

    val chooseClass: String
    val chooseSpecies: String
    val chooseBackground: String
    val giveName: String

    /** The engine's size choice prompt. */
    val chooseSize: String

    /** Source name of the class skill choice. */
    val classProficiencies: String

    /** "Needs decision: <prompts>". */
    fun needsDecision(prompts: String): String

    fun abilityProblem(p: AbilityScoreProblem): String

    /** Equipment option body when it grants nothing. */
    val nothing: String

    // ---- Sheet.

    val unarmedStrike: String

    /** "Versatile (1d10)". */
    fun versatile(dice: String): String

    /** Fallback name of an inventory entry without one. */
    val item: String

    /** "AC 14". */
    fun armorClassShort(ac: Int): String

    fun customEffectGroup(g: CustomEffectGroup): String

    fun customEffect(e: CustomEffect): String

    /** "All saves" in an item summary. */
    val allSaves: String

    /** Label of a stat breakdown line: localized for engine terms, the content name otherwise. */
    fun statPart(p: StatPart): String =
        when (p.term) {
            null -> p.label
            else -> statTerm(p.term!!, p.arg)
        }

    fun statTerm(term: StatTerm, arg: String?): String

    // ---- Compendium.

    fun compendiumCategory(c: CompendiumCategory): String

    fun hitDie(die: Int): String

    /** "speed 30" in a list subtitle. */
    fun speedShort(n: Int): String

    val description: String
    val higherLevelSlot: String
    val castingTimeLabel: String
    val rangeLabel: String
    val componentsLabel: String
    val durationLabel: String
    val classesLabel: String

    /** "Wild Shape · level 2". */
    fun featureAtLevel(name: String, level: Int): String

    val primaryAbilityLabel: String
    val savingThrowsLabel: String
    val spellcastingLabel: String

    fun subclassAtLevel(level: Int): String

    /** "Wizard subclass". */
    fun subclassOf(className: String): String

    val sizeLabel: String
    val speedLabel: String

    /** Joins alternatives: "Small or Medium". */
    val or: String
    val options: String
    val background: String
    val originFeatLabel: String
    val proficienciesLabel: String
    val repeatable: String
    val prerequisiteLabel: String

    fun prerequisiteLevel(level: Int): String

    val prerequisiteSpellcasting: String
    val costLabel: String
    val weightLabel: String
    val propertiesLabel: String
    val masteryLabel: String

    /** "versatile 1d10" inside a weapon line. */
    fun versatileLower(dice: String): String

    /** "AC 14 + Dex (max 2), Str 13, Stealth disadvantage". */
    fun armorLine(baseAc: Int, dexCap: Int?, strength: Int?, stealthDisadvantage: Boolean): String

    // ---- Settings, packs, errors.

    /** "Imported "X" (120 entries)." */
    fun packImported(name: String, entries: Int, replaced: Boolean): String

    val aboutDisclaimer: String
    val aboutSrdNote: String

    /** Unmet multiclass requirements ("Wizard|int|13" each) as "Wizard: INT 13; Paladin: STR 13, CHA 13". */
    fun requirements(args: List<String>): String =
        args.joinToString("; ") { req ->
            val parts = req.split('|')
            parts.first() + ": " +
                parts.drop(1).chunked(2).joinToString { pair ->
                    val ab = Ability.fromId(pair[0])?.let(::abilityAbbr) ?: pair[0].uppercase()
                    "$ab ${pair.getOrElse(1) { "" }}"
                }
        }

    /** Localized text of a domain error code (see [com.herosheet.core.AppError.code]); null when unknown. */
    fun error(code: String, args: List<String>): String?
}
