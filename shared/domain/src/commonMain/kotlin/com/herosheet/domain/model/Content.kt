package com.herosheet.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class ContentPack(
    val id: String,
    val name: String,
    val version: String,
    /** A [Ruleset] id or "mixed". */
    val ruleset: String,
    val license: String,
    val attribution: String? = null,
    val private: Boolean = false,
    val dependsOn: List<String> = emptyList(),
    val files: List<String> = emptyList(),
)

/** Anything that can appear in a content file: entities and patches. */
@Serializable
sealed interface ContentItem

@Serializable
sealed interface Entity : ContentItem {
    val id: String
    val name: String
    val ruleset: Ruleset
    val source: Source
    val description: String?
    val tags: List<String>
}

@Serializable
@SerialName("class")
data class ClassDef(
    override val id: String,
    override val name: String,
    override val ruleset: Ruleset,
    override val source: Source = Source(),
    override val description: String? = null,
    override val tags: List<String> = emptyList(),
    val hitDie: Int,
    val primaryAbility: List<Ability> = emptyList(),
    val savingThrows: List<Ability> = emptyList(),
    val subclassLevel: Int = 3,
    val startingGrants: List<Grant> = emptyList(),
    val multiclass: MulticlassInfo? = null,
    val startingEquipment: List<EquipmentChoice> = emptyList(),
    val spellcasting: Spellcasting? = null,
    /** Per-level tables; index 0 is level 1. Cells are numbers, strings or null. */
    val columns: Map<String, List<JsonPrimitive>> = emptyMap(),
    val features: List<Feature> = emptyList(),
    /** Options a `choice` with `{"type":"feature"}` can pick (fighting styles, invocations...). */
    val variants: List<Feature> = emptyList(),
) : Entity

@Serializable
data class MulticlassInfo(
    val requirements: Map<Ability, Int> = emptyMap(),
    val grants: List<Grant> = emptyList(),
)

@Serializable
enum class CastingProgression {
    @SerialName("full")
    FULL,

    @SerialName("half")
    HALF,

    @SerialName("third")
    THIRD,

    @SerialName("pact")
    PACT,

    @SerialName("none")
    NONE,
}

@Serializable
data class Spellcasting(
    val ability: Ability,
    val progression: CastingProgression,
    val preparation: String = "prepared",
    val spellList: String? = null,
    val cantripsKnown: List<Int> = emptyList(),
    /** Either a JSON array (table by class level) or a formula string. */
    val spellsPrepared: JsonElement? = null,
    val ritualCasting: Boolean = false,
    val focus: String? = null,
)

@Serializable
data class EquipmentChoice(
    val choose: Int = 1,
    val options: List<EquipmentOption> = emptyList(),
)

@Serializable
data class EquipmentOption(
    val label: String,
    val items: List<EquipmentItem> = emptyList(),
    val gold: Int? = null,
)

@Serializable
data class EquipmentItem(
    val id: String,
    val qty: Int = 1,
)

@Serializable
@SerialName("subclass")
data class SubclassDef(
    override val id: String,
    override val name: String,
    override val ruleset: Ruleset,
    override val source: Source = Source(),
    override val description: String? = null,
    override val tags: List<String> = emptyList(),
    val classId: String,
    val features: List<Feature> = emptyList(),
    val bonusSpells: List<BonusSpells> = emptyList(),
    /** Spellcasting the subclass grants when its class has none (Eldritch Knight, Arcane Trickster). */
    val spellcasting: Spellcasting? = null,
    /** Options a `choice` with `{"type":"feature"}` can pick (maneuvers, armor models...). */
    val variants: List<Feature> = emptyList(),
) : Entity

@Serializable
data class BonusSpells(
    val level: Int,
    val spells: List<String>,
)

@Serializable
@SerialName("species")
data class SpeciesDef(
    override val id: String,
    override val name: String,
    override val ruleset: Ruleset,
    override val source: Source = Source(),
    override val description: String? = null,
    override val tags: List<String> = emptyList(),
    val creatureType: String = "humanoid",
    val size: List<String> = listOf("medium"),
    val speed: Int = 30,
    val features: List<Feature> = emptyList(),
    val variants: List<Feature> = emptyList(),
) : Entity

@Serializable
@SerialName("background")
data class BackgroundDef(
    override val id: String,
    override val name: String,
    override val ruleset: Ruleset,
    override val source: Source = Source(),
    override val description: String? = null,
    override val tags: List<String> = emptyList(),
    val grants: List<Grant> = emptyList(),
    val startingEquipment: List<EquipmentChoice> = emptyList(),
) : Entity

@Serializable
@SerialName("feat")
data class FeatDef(
    override val id: String,
    override val name: String,
    override val ruleset: Ruleset,
    override val source: Source = Source(),
    override val description: String? = null,
    override val tags: List<String> = emptyList(),
    val category: String = "other",
    val prerequisites: List<Prerequisite> = emptyList(),
    val repeatable: Boolean = false,
    val grants: List<Grant> = emptyList(),
) : Entity

/** Prerequisites are kept loosely typed; only `text` ones are meant for the player to verify. */
@Serializable
data class Prerequisite(
    val type: String,
    val min: Int? = null,
    val ability: Ability? = null,
    val id: String? = null,
    val kind: String? = null,
    val text: String? = null,
)

@Serializable
@SerialName("spell")
data class SpellDef(
    override val id: String,
    override val name: String,
    override val ruleset: Ruleset,
    override val source: Source = Source(),
    override val description: String? = null,
    override val tags: List<String> = emptyList(),
    val level: Int,
    val school: String,
    val castingTime: CastingTime? = null,
    val range: SpellRange? = null,
    val components: SpellComponents? = null,
    val duration: SpellDuration? = null,
    val concentration: Boolean = false,
    val ritual: Boolean = false,
    val higherLevels: String? = null,
    val attack: String? = null,
    val save: Ability? = null,
    val damage: List<SpellDamage> = emptyList(),
) : Entity

@Serializable
data class CastingTime(
    val amount: Int = 1,
    val unit: String,
    val condition: String? = null,
)

@Serializable
data class SpellRange(
    val type: String,
    val distance: Int? = null,
    val area: SpellArea? = null,
)

@Serializable
data class SpellArea(
    val shape: String,
    val size: Int,
)

@Serializable
data class SpellComponents(
    val v: Boolean = false,
    val s: Boolean = false,
    val m: MaterialComponent? = null,
)

@Serializable
data class MaterialComponent(
    val text: String,
    val cost: Int? = null,
    val consumed: Boolean = false,
)

@Serializable
data class SpellDuration(
    val type: String,
    val amount: Int? = null,
    val unit: String? = null,
)

@Serializable
data class SpellDamage(
    val dice: String,
    val type: String,
    val scaling: String? = null,
)

@Serializable
@SerialName("spell_list")
data class SpellListDef(
    override val id: String,
    override val name: String,
    override val ruleset: Ruleset,
    override val source: Source = Source(),
    override val description: String? = null,
    override val tags: List<String> = emptyList(),
    val spells: List<String> = emptyList(),
) : Entity

@Serializable
@SerialName("item")
data class ItemDef(
    override val id: String,
    override val name: String,
    override val ruleset: Ruleset,
    override val source: Source = Source(),
    override val description: String? = null,
    override val tags: List<String> = emptyList(),
    val category: String,
    val cost: Cost? = null,
    val weight: Double? = null,
    val weapon: WeaponInfo? = null,
    val armor: ArmorInfo? = null,
    val magic: MagicInfo? = null,
) : Entity

@Serializable
data class Cost(
    val amount: Int,
    val unit: String,
)

@Serializable
data class WeaponInfo(
    val kind: String,
    val range: String,
    val damage: SpellDamage? = null,
    val versatile: String? = null,
    val properties: List<String> = emptyList(),
    val mastery: String? = null,
    val normalRange: Int? = null,
    val longRange: Int? = null,
)

@Serializable
data class ArmorInfo(
    val kind: String? = null,
    val baseAc: Int,
    /** null = the whole Dexterity modifier applies. */
    val dexCap: Int? = null,
    val strengthReq: Int? = null,
    val stealthDisadvantage: Boolean = false,
)

@Serializable
data class MagicInfo(
    val rarity: String? = null,
    val attunement: JsonElement? = null,
    val grants: List<Grant> = emptyList(),
)

/** Skills, abilities, damage types, conditions, languages... */
@Serializable
@SerialName("reference")
data class ReferenceDef(
    override val id: String,
    override val name: String,
    override val ruleset: Ruleset,
    override val source: Source = Source(),
    override val description: String? = null,
    override val tags: List<String> = emptyList(),
    val kind: String? = null,
    val ability: Ability? = null,
) : Entity

@Serializable
enum class PatchOp {
    @SerialName("append")
    APPEND,

    @SerialName("replace")
    REPLACE,

    @SerialName("remove")
    REMOVE,
}

@Serializable
@SerialName("patch")
data class Patch(
    val target: String,
    val op: PatchOp,
    val path: String,
    val value: JsonElement? = null,
) : ContentItem
