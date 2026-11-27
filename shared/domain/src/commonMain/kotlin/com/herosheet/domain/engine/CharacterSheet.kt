package com.herosheet.domain.engine

import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.Recharge

data class SkillBonus(
    val id: String,
    val ability: Ability,
    val bonus: Int,
    val proficient: Boolean,
    val expertise: Boolean,
)

data class ResourceInfo(
    val id: String,
    val name: String,
    val max: Int,
    val recharge: Recharge,
    val die: String?,
    val sourceId: String,
)

data class ActionInfo(
    val name: String,
    val actionType: String,
    val description: String,
    val maxUses: Int?,
    val recharge: Recharge?,
    val resourceId: String?,
    val sourceId: String,
)

/** An attack granted by a feature ([com.herosheet.domain.model.AttackGrant]). */
data class AttackInfo(
    val name: String,
    val toHit: Int,
    val count: Int,
    val die: Int,
    val damageBonus: Int,
    val damageType: String,
    val unarmed: Boolean,
    val sourceId: String,
)

data class ActiveFeature(
    val id: String,
    val name: String,
    val description: String,
    val level: Int?,
    val sourceId: String,
    val hidden: Boolean,
)

data class ClassSpellcasting(
    val classId: String,
    val ability: Ability,
    val spellDc: Int,
    val spellAttack: Int,
    val cantripsKnown: Int?,
    val spellsPrepared: Int?,
    /** The spell list to prepare from: the class's, or its subclass's when the subclass grants spellcasting. */
    val spellList: String? = null,
)

data class PactSlots(
    val count: Int,
    val slotLevel: Int,
)

enum class PendingReason { MISSING, INCOMPLETE, INVALID }

/** A choice the player still has to make (or got wrong). The UI shows a "Needs decision" badge. */
data class PendingChoice(
    val key: String,
    val prompt: String,
    val choose: Int,
    val picked: Int,
    val reason: PendingReason,
    val detail: String? = null,
)

/** Any choice of an active feature, answered or not, with its options; drives the choice pickers. */
data class ChoiceInfo(
    val key: String,
    val prompt: String,
    val choose: Int,
    val picked: List<String>,
    val options: List<ChoiceOption>,
    /** Options may be picked more than once (ability score increases). */
    val repeatable: Boolean,
    /** `proficiency`, `ability_score`, `spell`, `feat`, `feature`, `subclass`, `item`. */
    val kind: String,
    val sourceName: String,
    /** Proficiency options the character already has from elsewhere: option id to the name of that source. */
    val alreadyHas: Map<String, String> = emptyMap(),
)

/** A modifier with an unrecognised `when` condition; shown but not applied automatically. */
data class ConditionalModifier(
    val target: String,
    val value: Int,
    val condition: String,
    val sourceId: String,
)

/** One line of how a derived number is built: "Dexterity modifier +2", "Shield +2", "Manual override 18". */
data class StatPart(
    /** English label: a content name (armor, feature, item) or the English text of [term]. */
    val label: String,
    val value: Int,
    val kind: StatPartKind = StatPartKind.ADD,
    /** Set when the line is an engine term rather than content, so the UI can translate it; [arg] fills it in. */
    val term: StatTerm? = null,
    val arg: String? = null,
)

/** Engine-made breakdown lines (ADR-029). */
enum class StatTerm {
    DEX_MODIFIER,
    DEX_MODIFIER_HEAVY_ARMOR,

    /** arg: the cap, signed ("+2"). */
    DEX_MODIFIER_MAX,
    UNARMORED,

    /** arg: the character level. */
    CHARACTER_LEVEL,
    DEFAULT_SPEED,

    /** arg: the species name. */
    SPECIES,
    MANUAL_OVERRIDE,
}

enum class StatPartKind {
    /** The starting value (armor, species speed, DEX for initiative). */
    BASE,

    /** Added to the total. */
    ADD,

    /** A manual override: the total is this value, the other parts are ignored. */
    OVERRIDE,
}

/** Keys of [CharacterSheet.breakdown]. */
object StatKeys {
    const val AC = "ac"
    const val INITIATIVE = "initiative"
    const val SPEED = "speed"
    const val PROFICIENCY = "proficiency"

    fun movement(mode: String) = "$SPEED:$mode"
}

/** Everything derived from a [com.herosheet.domain.model.Character] plus content. Never stored. */
data class CharacterSheet(
    val level: Int,
    val proficiencyBonus: Int,
    val abilityScores: Map<Ability, Int>,
    val abilityMods: Map<Ability, Int>,
    val hpMax: Int,
    val hitDice: Map<Int, Int>,
    val saves: Map<Ability, Int>,
    val proficiencies: Map<String, Set<String>>,
    val expertise: Set<String>,
    val skills: Map<String, SkillBonus>,
    val initiative: Int,
    val armorClass: Int,
    val speeds: Map<String, Int>,
    val senses: Map<String, Int>,
    val resistances: Set<String>,
    val resources: List<ResourceInfo>,
    val spellSlots: List<Int>,
    val pactSlots: PactSlots?,
    val spellcasting: List<ClassSpellcasting>,
    val alwaysPrepared: Set<String>,
    val grantedSpells: Set<String>,
    val actions: List<ActionInfo>,
    val features: List<ActiveFeature>,
    val attackModifier: Int,
    val damageModifier: Int,
    val conditionalModifiers: List<ConditionalModifier>,
    val pendingChoices: List<PendingChoice>,
    val choices: List<ChoiceInfo>,
    /** IDs referenced by the character or content that could not be found. */
    val unresolved: List<String>,
    /** Equipped inventory IDs that are not in the content (AC may be inaccurate). */
    val unresolvedInventory: List<String>,
    val warnings: List<String>,
    /** Natural weapons and other attacks granted by features. */
    val attacks: List<AttackInfo> = emptyList(),
    /** Added to attack rolls with ranged weapons on top of [attackModifier]. */
    val rangedAttackModifier: Int = 0,
    /** "small", "medium", ...; null while a species with several sizes has no size chosen yet. */
    val size: String? = null,
    /**
     * How AC, initiative, walking speed and proficiency bonus are built ([StatKeys]); parts add up to the value.
     * Other movement modes are under [StatKeys.movement] and name their source.
     */
    val breakdown: Map<String, List<StatPart>> = emptyMap(),
) {
    val resourcesMax: Map<String, Int> get() = resources.associate { it.id to it.max }

    /** DC of the first spellcasting class, or null for non-casters. */
    val spellDc: Int? get() = spellcasting.firstOrNull()?.spellDc
}
