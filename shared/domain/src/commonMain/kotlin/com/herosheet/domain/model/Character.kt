package com.herosheet.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Character(
    val id: String,
    val schemaVersion: Int = 1,
    val name: String,
    val ruleset: Ruleset,
    val packs: List<String> = emptyList(),
    val build: CharacterBuild,
    val state: CharacterState = CharacterState(),
    val profile: CharacterProfile = CharacterProfile(),
    val overrides: List<ManualOverride> = emptyList(),
)

@Serializable
enum class AbilityMethod {
    @SerialName("standard_array")
    STANDARD_ARRAY,

    @SerialName("point_buy")
    POINT_BUY,

    @SerialName("rolled")
    ROLLED,

    @SerialName("manual")
    MANUAL,
}

@Serializable
data class AbilityScoresBuild(
    val method: AbilityMethod,
    val base: Map<Ability, Int>,
)

@Serializable
data class ClassLevel(
    val classId: String,
    val subclassId: String? = null,
    val level: Int,
    /** Hit point rolls by class level (index 0 = level 1); missing entries use the average. */
    val hpRolls: List<Int> = emptyList(),
)

@Serializable
data class FeatSelection(
    val id: String,
    val sourceKey: String,
)

@Serializable
data class CharacterBuild(
    val abilityScores: AbilityScoresBuild,
    val speciesId: String,
    val backgroundId: String,
    val classes: List<ClassLevel>,
    /** Key: `<featureId>#<choiceId>`. */
    val choices: Map<String, List<String>> = emptyMap(),
    val feats: List<FeatSelection> = emptyList(),
)

@Serializable
data class Hp(
    val current: Int,
    val temp: Int = 0,
)

@Serializable
data class DeathSaves(
    val success: Int = 0,
    val failure: Int = 0,
)

@Serializable
data class InventoryEntry(
    val id: String? = null,
    val name: String? = null,
    val qty: Int = 1,
    val equipped: Boolean = false,
    val attuned: Boolean = false,
    val notes: String? = null,
    /**
     * Place the player gave the item by hand among the equipped (or the not equipped) items; null means no such place,
     * and the item is listed by name.
     */
    val sortIndex: Int? = null,
    /** Effects of a custom item (bonuses to AC, saves, ability scores...); applied while the item is equipped. */
    val grants: List<Grant> = emptyList(),
)

@Serializable
data class Currency(
    val cp: Int = 0,
    val sp: Int = 0,
    val ep: Int = 0,
    val gp: Int = 0,
    val pp: Int = 0,
) {
    fun amount(unit: CoinUnit): Int =
        when (unit) {
            CoinUnit.CP -> cp
            CoinUnit.SP -> sp
            CoinUnit.EP -> ep
            CoinUnit.GP -> gp
            CoinUnit.PP -> pp
        }

    /** Adds [delta] of one coin type; the amount never goes below zero. */
    fun adjusted(unit: CoinUnit, delta: Int): Currency {
        val value = (amount(unit) + delta).coerceAtLeast(0)
        return when (unit) {
            CoinUnit.CP -> copy(cp = value)
            CoinUnit.SP -> copy(sp = value)
            CoinUnit.EP -> copy(ep = value)
            CoinUnit.GP -> copy(gp = value)
            CoinUnit.PP -> copy(pp = value)
        }
    }
}

enum class CoinUnit(
    val label: String,
) {
    CP("Copper"),
    SP("Silver"),
    EP("Electrum"),
    GP("Gold"),
    PP("Platinum"),
}

@Serializable
data class CharacterState(
    val hp: Hp = Hp(current = 0),
    /** Hit dice spent, by die size, e.g. `"d10": 1`. */
    val hitDiceUsed: Map<String, Int> = emptyMap(),
    val deathSaves: DeathSaves = DeathSaves(),
    /** Index 0 = 1st-level slots. */
    val spellSlotsUsed: List<Int> = emptyList(),
    val resourcesUsed: Map<String, Int> = emptyMap(),
    val preparedSpells: List<String> = emptyList(),
    val conditions: List<String> = emptyList(),
    val exhaustion: Int = 0,
    val inspiration: Boolean = false,
    val inventory: List<InventoryEntry> = emptyList(),
    val currency: Currency = Currency(),
)

@Serializable
data class CharacterProfile(
    val alignment: String? = null,
    val age: String? = null,
    val appearance: String? = null,
    val personality: String? = null,
    val backstory: String? = null,
    val notes: String? = null,
    val portrait: String? = null,
)

@Serializable
data class ManualOverride(
    val target: String,
    val value: Int,
    val note: String? = null,
)
