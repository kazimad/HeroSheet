package com.herosheet.presentation.i18n

import com.herosheet.domain.engine.StatTerm
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.CoinUnit
import com.herosheet.domain.model.Recharge
import com.herosheet.domain.usecase.AbilityScoreProblem
import com.herosheet.domain.usecase.ErrorCodes
import com.herosheet.presentation.builder.BuilderStep
import com.herosheet.presentation.compendium.CompendiumCategory
import com.herosheet.presentation.sheet.CustomEffect
import com.herosheet.presentation.sheet.CustomEffectGroup

object EnStrings : Strings {
    override fun ability(a: Ability) =
        when (a) {
            Ability.STR -> "Strength"
            Ability.DEX -> "Dexterity"
            Ability.CON -> "Constitution"
            Ability.INT -> "Intelligence"
            Ability.WIS -> "Wisdom"
            Ability.CHA -> "Charisma"
        }

    override fun abilityAbbr(a: Ability) = a.name

    private val skills =
        mapOf(
            "acrobatics" to "Acrobatics",
            "animal-handling" to "Animal Handling",
            "arcana" to "Arcana",
            "athletics" to "Athletics",
            "deception" to "Deception",
            "history" to "History",
            "insight" to "Insight",
            "intimidation" to "Intimidation",
            "investigation" to "Investigation",
            "medicine" to "Medicine",
            "nature" to "Nature",
            "perception" to "Perception",
            "performance" to "Performance",
            "persuasion" to "Persuasion",
            "religion" to "Religion",
            "sleight-of-hand" to "Sleight of Hand",
            "stealth" to "Stealth",
            "survival" to "Survival",
        )

    override fun skill(slug: String) = skills[slug]

    override fun condition(name: String) = name

    override fun damageType(slug: String) = slugOf(slug)

    override fun school(slug: String) = readable(slug)

    override fun size(slug: String) = readable(slug)

    override fun creatureType(slug: String) = readable(slug)

    override fun itemCategory(slug: String) = readable(slug)

    override fun featCategory(slug: String) = readable(slug)

    override fun weaponProperty(slug: String) = slug

    override fun weaponMastery(slug: String) = slug

    override fun weaponLine(kind: String, range: String) = "${readable(kind)} $range weapon"

    override fun proficiencyTerm(type: String, slug: String): String? =
        when ("$type/$slug") {
            "armor/light" -> "Light armor"
            "armor/medium" -> "Medium armor"
            "armor/heavy" -> "Heavy armor"
            "armor/shield" -> "Shields"
            "weapon/simple" -> "Simple weapons"
            "weapon/martial" -> "Martial weapons"
            "weapon/martial-melee" -> "Martial melee weapons"
            "weapon/martial-ranged" -> "Martial ranged weapons"
            "weapon/simple-melee" -> "Simple melee weapons"
            "weapon/simple-ranged" -> "Simple ranged weapons"
            "language/common" -> "Common"
            "language/common-sign-language" -> "Common Sign Language"
            "language/dwarvish" -> "Dwarvish"
            "language/elvish" -> "Elvish"
            "language/giant" -> "Giant"
            "language/gnomish" -> "Gnomish"
            "language/goblin" -> "Goblin"
            "language/halfling" -> "Halfling"
            "language/orc" -> "Orc"
            "language/abyssal" -> "Abyssal"
            "language/celestial" -> "Celestial"
            "language/deep-speech" -> "Deep Speech"
            "language/draconic" -> "Draconic"
            "language/druidic" -> "Druidic"
            "language/infernal" -> "Infernal"
            "language/primordial" -> "Primordial"
            "language/sylvan" -> "Sylvan"
            "language/thieves-cant" -> "Thieves' Cant"
            "language/undercommon" -> "Undercommon"
            else -> null
        }

    override fun coin(unit: CoinUnit) = unit.label

    override fun coinAbbr(slug: String) = slug

    override fun recharge(r: Recharge) =
        when (r) {
            Recharge.SHORT_REST -> "Short rest"
            Recharge.LONG_REST -> "Long rest"
            Recharge.DAWN -> "Dawn"
            Recharge.TURN -> "Each turn"
            Recharge.NONE -> "—"
        }

    override fun casterProgression(slug: String) =
        when (slug) {
            "pact" -> "pact magic"
            else -> "$slug caster"
        }

    override fun feet(n: Int) = "$n ft"

    override fun pounds(n: String) = "$n lb"

    override fun actionType(type: String) =
        when (type) {
            "action" -> "Action"
            "bonus" -> "Bonus action"
            "reaction" -> "Reaction"
            "free" -> "Free"
            else -> readable(type)
        }

    override fun components(verbal: Boolean, somatic: Boolean, material: String?) =
        listOfNotNull("V".takeIf { verbal }, "S".takeIf { somatic }, material?.let { "M ($it)" }).joinToString()

    override fun movementOrSense(key: String) =
        when (key) {
            "walk" -> "walk"
            "fly" -> "fly"
            "swim" -> "swim"
            "climb" -> "climb"
            "burrow" -> "burrow"
            "darkvision" -> "darkvision"
            "blindsight" -> "blindsight"
            "tremorsense" -> "tremorsense"
            "truesight" -> "truesight"
            else -> readable(key).lowercase()
        }

    override fun castingTime(amount: Int, unit: String) =
        when (unit) {
            "action" -> if (amount == 1) "Action" else "$amount actions"
            "bonus" -> "Bonus action"
            "reaction" -> "Reaction"
            else -> "$amount $unit${if (amount == 1) "" else "s"}"
        }

    override fun duration(amount: Int?, unit: String?, type: String) =
        if (amount != null && unit != null) {
            "$amount $unit${if (amount == 1) "" else "s"}"
        } else {
            when (type) {
                "instant" -> "Instantaneous"
                "until_dispelled" -> "Until dispelled"
                else -> readable(type)
            }
        }

    override fun rangeType(type: String) = readable(type)

    override fun area(size: Int, shape: String) = "$size-ft $shape"

    override fun spellAttack(kind: String) = "${readable(kind)} attack"

    override fun spellSave(a: Ability) = "${a.name} save"

    override fun spellLevelHeading(level: Int) =
        when (level) {
            0 -> "Cantrips"
            1 -> "1st level"
            2 -> "2nd level"
            3 -> "3rd level"
            else -> "${level}th level"
        }

    override fun spellLevel(level: Int) = if (level == 0) "Cantrip" else "Level $level"

    override fun spellCounts(cantrips: Int, cantripsMax: Int, prepared: Int, preparedMax: Int?) =
        "Cantrips $cantrips/$cantripsMax · Prepared $prepared/${preparedMax ?: "∞"}"

    override val concentration = "Concentration"
    override val ritual = "Ritual"

    override fun builderStep(step: BuilderStep) =
        when (step) {
            BuilderStep.CLASS -> "Class"
            BuilderStep.SPECIES -> "Species"
            BuilderStep.BACKGROUND -> "Background"
            BuilderStep.ABILITIES -> "Ability Scores"
            BuilderStep.CHOICES -> "Choices"
            BuilderStep.EQUIPMENT -> "Equipment"
            BuilderStep.DETAILS -> "Name & details"
        }

    override val chooseClass = "Choose a class."
    override val chooseSpecies = "Choose a species."
    override val chooseBackground = "Choose a background."
    override val giveName = "Give the character a name."
    override val chooseSize = "Choose your size"
    override val classProficiencies = "Class proficiencies"

    override fun needsDecision(prompts: String) = "Needs decision: $prompts"

    override fun abilityProblem(p: AbilityScoreProblem) = p.message

    override val nothing = "nothing"

    override val unarmedStrike = "Unarmed Strike"

    override fun versatile(dice: String) = "Versatile ($dice)"

    override val item = "Item"

    override fun armorClassShort(ac: Int) = "AC $ac"

    override fun customEffectGroup(g: CustomEffectGroup) =
        when (g) {
            CustomEffectGroup.STAT -> "Bonuses while equipped"
            CustomEffectGroup.ABILITY_SCORE -> "Ability scores"
            CustomEffectGroup.SKILL -> "Skills"
        }

    override fun customEffect(e: CustomEffect) =
        when (e) {
            CustomEffect.AC -> "Armor Class"
            CustomEffect.INITIATIVE -> "Initiative"
            CustomEffect.SPEED -> "Speed (ft)"
            CustomEffect.HP_MAX -> "Hit point maximum"
            CustomEffect.ATTACK -> "Attack rolls"
            CustomEffect.DAMAGE -> "Damage rolls"
            CustomEffect.SPELL_DC -> "Spell save DC"
            CustomEffect.SPELL_ATTACK -> "Spell attack"
            CustomEffect.SAVES -> "All saving throws"
            else ->
                e.ability?.let { "${ability(it)} score" }
                    ?: e.skillSlug?.let { slug -> "${skill(slug)} (${abilityAbbr(e.skillAbility!!)})" }
                    ?: e.key
        }

    override val allSaves = "All saves"

    override fun statTerm(term: StatTerm, arg: String?) =
        when (term) {
            StatTerm.DEX_MODIFIER -> "Dexterity modifier"
            StatTerm.DEX_MODIFIER_HEAVY_ARMOR -> "Dexterity modifier (not added with heavy armor)"
            StatTerm.DEX_MODIFIER_MAX -> "Dexterity modifier (max $arg)"
            StatTerm.UNARMORED -> "Unarmored"
            StatTerm.CHARACTER_LEVEL -> "Character level $arg"
            StatTerm.DEFAULT_SPEED -> "Default speed"
            StatTerm.SPECIES -> "Species: $arg"
            StatTerm.MANUAL_OVERRIDE -> "Manual override"
        }

    override fun compendiumCategory(c: CompendiumCategory) =
        when (c) {
            CompendiumCategory.SPELLS -> "Spells"
            CompendiumCategory.CLASSES -> "Classes"
            CompendiumCategory.SUBCLASSES -> "Subclasses"
            CompendiumCategory.SPECIES -> "Species"
            CompendiumCategory.BACKGROUNDS -> "Backgrounds"
            CompendiumCategory.FEATS -> "Feats"
            CompendiumCategory.ITEMS -> "Items"
        }

    override fun hitDie(die: Int) = "Hit die d$die"

    override fun speedShort(n: Int) = "speed $n"

    override val description = "Description"
    override val higherLevelSlot = "Using a higher-level slot"
    override val castingTimeLabel = "Casting time"
    override val rangeLabel = "Range"
    override val componentsLabel = "Components"
    override val durationLabel = "Duration"
    override val classesLabel = "Classes"

    override fun featureAtLevel(name: String, level: Int) = "$name · level $level"

    override val primaryAbilityLabel = "Primary ability"
    override val savingThrowsLabel = "Saving throws"
    override val spellcastingLabel = "Spellcasting"

    override fun subclassAtLevel(level: Int) = "Subclass at level $level"

    override fun subclassOf(className: String) = "$className subclass"

    override val sizeLabel = "Size"
    override val speedLabel = "Speed"
    override val or = " or "
    override val options = "Options"
    override val background = "Background"
    override val originFeatLabel = "Origin feat"
    override val proficienciesLabel = "Proficiencies"
    override val repeatable = "repeatable"
    override val prerequisiteLabel = "Prerequisite"

    override fun prerequisiteLevel(level: Int) = "level $level"

    override val prerequisiteSpellcasting = "spellcasting"
    override val costLabel = "Cost"
    override val weightLabel = "Weight"
    override val propertiesLabel = "Properties"
    override val masteryLabel = "Mastery"

    override fun versatileLower(dice: String) = "versatile $dice"

    override fun armorLine(baseAc: Int, dexCap: Int?, strength: Int?, stealthDisadvantage: Boolean) =
        "AC $baseAc" +
            when (dexCap) {
                null -> " + Dex"
                0 -> ""
                else -> " + Dex (max $dexCap)"
            } +
            (strength?.let { ", Str $it" }.orEmpty()) +
            (if (stealthDisadvantage) ", Stealth disadvantage" else "")

    override fun packImported(name: String, entries: Int, replaced: Boolean) =
        "${if (replaced) "Updated" else "Imported"} \"$name\" ($entries entries)."

    override val aboutDisclaimer =
        "HeroSheet is an unofficial, offline character sheet for fifth-edition fantasy tabletop role-playing games. " +
            "It is not affiliated with or endorsed by Wizards of the Coast. Everything stays on your device: " +
            "the app makes no network requests and collects no analytics."
    override val aboutSrdNote =
        "Built-in game content comes from the System Reference Document 5.2.1 under the Creative Commons " +
            "Attribution 4.0 International License (CC-BY-4.0)."

    override fun error(code: String, args: List<String>): String? {
        fun a(i: Int) = args.getOrElse(i) { "" }
        return when (code) {
            ErrorCodes.CANTRIPS_MAX -> "You know at most ${a(0)} cantrips."
            ErrorCodes.CANTRIPS_MAX_MULTI -> "You know at most ${a(0)} cantrips across your classes."
            ErrorCodes.PREPARED_MAX -> "You can prepare at most ${a(0)} spells."
            ErrorCodes.PREPARED_CLASS_LIMIT -> "Too many spells for one of your classes."
            ErrorCodes.NOT_A_CASTER -> "This character does not cast spells."
            ErrorCodes.SPELL_LEVEL_TOO_HIGH -> "${a(0)} is level ${a(1)}; you only have level ${a(2)} slots."
            ErrorCodes.SPELL_NOT_ON_LIST -> "${a(0)} is not on your class spell list."
            ErrorCodes.NOT_ENOUGH_USES -> "Not enough uses left (${a(0)} max)"
            ErrorCodes.RESTORE_TOO_MUCH -> "Cannot restore more than was spent"
            ErrorCodes.NO_HIT_DICE -> "No ${a(0)} Hit Dice left"
            ErrorCodes.MAX_LEVEL -> "Already at level ${a(0)}."
            ErrorCodes.MULTICLASS_REQUIREMENTS -> "Multiclass requirements: ${requirements(args)}"
            ErrorCodes.CONTENT_MISSING -> "Not in the enabled packs: ${a(0)}"
            ErrorCodes.FORMULA_ERROR -> "Error in a content formula: ${a(0)}"
            ErrorCodes.HP_ROLL_RANGE -> "A d${a(0)} roll must be between 1 and ${a(0)}."
            ErrorCodes.NEEDS_DECISION -> needsDecision(a(0))
            ErrorCodes.NAME_MISSING -> giveName
            ErrorCodes.CLASS_MISSING -> chooseClass
            ErrorCodes.SPECIES_MISSING -> chooseSpecies
            ErrorCodes.BACKGROUND_MISSING -> chooseBackground
            else -> null
        }
    }
}
