package com.herosheet.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What a feature gives to a character. See docs/data-model/README.md §5. */
@Serializable
sealed interface Grant

@Serializable
@SerialName("proficiency")
data class ProficiencyGrant(
    val kind: String,
    val ids: List<String>,
    val expertise: Boolean = false,
) : Grant

@Serializable
@SerialName("choice")
data class ChoiceGrant(
    val id: String,
    val prompt: String,
    val choose: Int,
    val from: ChoiceSource,
    val grant: GrantTemplate,
) : Grant

@Serializable
@SerialName("ability_score")
data class AbilityScoreGrant(
    val bonus: Map<Ability, Int> = emptyMap(),
    val max: Int? = null,
) : Grant

@Serializable
@SerialName("spell")
data class SpellGrant(
    val ids: List<String>,
    val alwaysPrepared: Boolean = false,
    val ability: Ability? = null,
    val uses: Uses? = null,
) : Grant

@Serializable
@SerialName("resource")
data class ResourceGrant(
    val id: String,
    /** Empty means the name of the feature that grants it. */
    val name: String = "",
    val max: String,
    val recharge: Recharge,
    val die: String? = null,
) : Grant

@Serializable
@SerialName("modifier")
data class ModifierGrant(
    val target: String,
    val value: String,
    @SerialName("when") val condition: String? = null,
) : Grant

@Serializable
@SerialName("sense")
data class SenseGrant(
    val sense: String,
    val range: Int,
) : Grant

@Serializable
@SerialName("speed")
data class SpeedGrant(
    val mode: String,
    val value: String,
) : Grant

@Serializable
@SerialName("resistance")
data class ResistanceGrant(
    val damageTypes: List<String>,
) : Grant

@Serializable
@SerialName("feat")
data class FeatGrant(
    val id: String,
) : Grant

@Serializable
@SerialName("action")
data class ActionGrant(
    /** Empty means the name of the feature that grants it; so does an empty [description]. */
    val name: String = "",
    val actionType: String,
    val description: String = "",
    val uses: Uses? = null,
) : Grant

/** An attack the character has without carrying a weapon: claws, a bite, a monk's Martial Arts. */
@Serializable
@SerialName("attack")
data class AttackGrant(
    /** Empty means the name of the feature that grants it. */
    val name: String = "",
    /** Formula for the size of the damage die: "6", "col:martial_arts_die". */
    val die: String,
    val count: Int = 1,
    val damageType: String,
    /** "str", "dex" or "finesse" (the better of the two). */
    val ability: String = "str",
    /** This is a form of Unarmed Strike and is listed instead of the plain one. */
    val unarmed: Boolean = false,
    /** Same conditions as [ModifierGrant]: the attack is listed only while it holds. */
    @SerialName("when") val condition: String? = null,
) : Grant

/** Another way to compute Armor Class without body armor (Unarmored Defense). The best one applies. */
@Serializable
@SerialName("armor_class")
data class ArmorClassGrant(
    val value: String,
    /** The formula still works while a Shield is held. */
    val shield: Boolean = true,
) : Grant

/** Where the options of a [ChoiceGrant] come from: an explicit list or a filter over content. */
@Serializable
data class ChoiceSource(
    val options: List<String>? = null,
    val filter: ChoiceFilter? = null,
)

@Serializable
data class ChoiceFilter(
    val type: String,
    val tags: List<String> = emptyList(),
    val spellList: String? = null,
    val level: Int? = null,
    val maxLevel: Int? = null,
    val category: String? = null,
)

/** What is received for every selected option of a choice. */
@Serializable
sealed interface GrantTemplate

@Serializable
@SerialName("proficiency")
data class ProficiencyTemplate(
    val kind: String,
    val expertise: Boolean = false,
) : GrantTemplate

@Serializable
@SerialName("ability_score")
data class AbilityScoreTemplate(
    val amount: Int,
    /** A picked score is not raised above this (2024: 20 for backgrounds and ASI; epic boons use 30). */
    val max: Int = 20,
) : GrantTemplate

@Serializable
@SerialName("spell")
data class SpellTemplate(
    val alwaysPrepared: Boolean = false,
) : GrantTemplate

@Serializable
@SerialName("feat")
data object FeatTemplate : GrantTemplate

@Serializable
@SerialName("feature")
data object FeatureTemplate : GrantTemplate

@Serializable
@SerialName("subclass")
data object SubclassTemplate : GrantTemplate

@Serializable
@SerialName("item")
data object ItemTemplate : GrantTemplate

@Serializable
data class Feature(
    val id: String,
    val name: String,
    val level: Int? = null,
    val description: String = "",
    val grants: List<Grant> = emptyList(),
    val replaces: String? = null,
    val hidden: Boolean = false,
)
