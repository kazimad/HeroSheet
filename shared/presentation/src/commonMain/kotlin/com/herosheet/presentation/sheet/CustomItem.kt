package com.herosheet.presentation.sheet

import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityScoreGrant
import com.herosheet.domain.model.Grant
import com.herosheet.domain.model.ModifierGrant
import com.herosheet.presentation.i18n.Strings
import com.herosheet.presentation.i18n.signed

/** Where an effect is listed in the UI; titles come from [com.herosheet.presentation.i18n.Strings.customEffectGroup]. */
enum class CustomEffectGroup { STAT, ABILITY_SCORE, SKILL }

/**
 * One stat a custom item can change. [key] is the stable id used by both UIs and in `effects` maps; labels come from
 * [com.herosheet.presentation.i18n.Strings.customEffect].
 */
enum class CustomEffect(
    val key: String,
    val group: CustomEffectGroup = CustomEffectGroup.STAT,
    /** The ability of a skill effect. */
    val skillAbility: Ability? = null,
) {
    AC("ac"),
    INITIATIVE("initiative"),
    SPEED("speed"),
    HP_MAX("hp_max"),
    ATTACK("attack"),
    DAMAGE("damage"),
    SPELL_DC("spell_dc"),
    SPELL_ATTACK("spell_attack"),
    SAVES("saves"),
    STR("str", CustomEffectGroup.ABILITY_SCORE),
    DEX("dex", CustomEffectGroup.ABILITY_SCORE),
    CON("con", CustomEffectGroup.ABILITY_SCORE),
    INT("int", CustomEffectGroup.ABILITY_SCORE),
    WIS("wis", CustomEffectGroup.ABILITY_SCORE),
    CHA("cha", CustomEffectGroup.ABILITY_SCORE),
    SKILL_ACROBATICS("skill:acrobatics", CustomEffectGroup.SKILL, Ability.DEX),
    SKILL_ANIMAL_HANDLING("skill:animal-handling", CustomEffectGroup.SKILL, Ability.WIS),
    SKILL_ARCANA("skill:arcana", CustomEffectGroup.SKILL, Ability.INT),
    SKILL_ATHLETICS("skill:athletics", CustomEffectGroup.SKILL, Ability.STR),
    SKILL_DECEPTION("skill:deception", CustomEffectGroup.SKILL, Ability.CHA),
    SKILL_HISTORY("skill:history", CustomEffectGroup.SKILL, Ability.INT),
    SKILL_INSIGHT("skill:insight", CustomEffectGroup.SKILL, Ability.WIS),
    SKILL_INTIMIDATION("skill:intimidation", CustomEffectGroup.SKILL, Ability.CHA),
    SKILL_INVESTIGATION("skill:investigation", CustomEffectGroup.SKILL, Ability.INT),
    SKILL_MEDICINE("skill:medicine", CustomEffectGroup.SKILL, Ability.WIS),
    SKILL_NATURE("skill:nature", CustomEffectGroup.SKILL, Ability.INT),
    SKILL_PERCEPTION("skill:perception", CustomEffectGroup.SKILL, Ability.WIS),
    SKILL_PERFORMANCE("skill:performance", CustomEffectGroup.SKILL, Ability.CHA),
    SKILL_PERSUASION("skill:persuasion", CustomEffectGroup.SKILL, Ability.CHA),
    SKILL_RELIGION("skill:religion", CustomEffectGroup.SKILL, Ability.INT),
    SKILL_SLEIGHT_OF_HAND("skill:sleight-of-hand", CustomEffectGroup.SKILL, Ability.DEX),
    SKILL_STEALTH("skill:stealth", CustomEffectGroup.SKILL, Ability.DEX),
    SKILL_SURVIVAL("skill:survival", CustomEffectGroup.SKILL, Ability.WIS),
    ;

    /** The ability of an ability-score effect. */
    val ability: Ability? get() = if (isAbilityScore) Ability.fromId(key) else null

    /** "sleight-of-hand" for a skill effect. */
    val skillSlug: String? get() = if (group == CustomEffectGroup.SKILL) key.removePrefix("skill:") else null

    fun label(strings: Strings): String = strings.customEffect(this)

    val isAbilityScore: Boolean get() = group == CustomEffectGroup.ABILITY_SCORE

    companion object {
        const val MIN = -20
        const val MAX = 30
    }
}

/** Turns `key -> bonus` pairs into the grants stored on an inventory entry. Zero bonuses are dropped. */
fun customItemGrants(effects: Map<String, Int>): List<Grant> {
    val grants = mutableListOf<Grant>()
    val scores = mutableMapOf<Ability, Int>()
    for (effect in CustomEffect.entries) {
        val value = (effects[effect.key] ?: 0).coerceIn(CustomEffect.MIN, CustomEffect.MAX)
        if (value == 0) continue
        when {
            effect == CustomEffect.SAVES ->
                Ability.entries.forEach { grants += ModifierGrant("save:${it.id}", value.toString()) }
            effect.isAbilityScore -> Ability.entries.first { it.id == effect.key }.let { scores[it] = value }
            else -> grants += ModifierGrant(effect.key, value.toString())
        }
    }
    if (scores.isNotEmpty()) grants += AbilityScoreGrant(bonus = scores)
    return grants
}

/** "AC +1, All saves +1, STR +2" for the inventory row; empty when there are no effects. */
fun customItemSummary(grants: List<Grant>, strings: Strings): String {
    val parts = mutableListOf<String>()
    val saves = grants.filterIsInstance<ModifierGrant>().filter { it.target.startsWith("save:") }
    val allSaves =
        saves
            .map { it.value }
            .distinct()
            .singleOrNull()
            ?.takeIf { saves.size == Ability.entries.size }
    allSaves?.toIntOrNull()?.let { parts += "${strings.allSaves} ${signed(it)}" }
    for (g in grants) {
        when (g) {
            is ModifierGrant ->
                if (!(allSaves != null && g.target.startsWith("save:"))) {
                    val label =
                        CustomEffect.entries.firstOrNull { it.key == g.target }?.label(strings)
                            ?: g.target.replace(":", " ")
                    parts += "$label ${signed(g.value.toIntOrNull() ?: 0)}"
                }
            is AbilityScoreGrant -> g.bonus.forEach { (ab, n) -> parts += "${strings.abilityAbbr(ab)} ${signed(n)}" }
            else -> Unit
        }
    }
    return parts.joinToString(", ")
}
