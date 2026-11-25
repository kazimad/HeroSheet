package com.herosheet.presentation.sheet

import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityScoreGrant
import com.herosheet.domain.model.Grant
import com.herosheet.domain.model.ModifierGrant

/** Where an effect is listed in the UI. */
enum class CustomEffectGroup(
    val title: String,
) {
    STAT("Bonuses while equipped"),
    ABILITY_SCORE("Ability scores"),
    SKILL("Skills"),
}

/** One stat a custom item can change. [key] is the stable id used by both UIs and in `effects` maps. */
enum class CustomEffect(
    val key: String,
    val label: String,
    val group: CustomEffectGroup = CustomEffectGroup.STAT,
) {
    AC("ac", "Armor Class"),
    INITIATIVE("initiative", "Initiative"),
    SPEED("speed", "Speed (ft)"),
    HP_MAX("hp_max", "Hit point maximum"),
    ATTACK("attack", "Attack rolls"),
    DAMAGE("damage", "Damage rolls"),
    SPELL_DC("spell_dc", "Spell save DC"),
    SPELL_ATTACK("spell_attack", "Spell attack"),
    SAVES("saves", "All saving throws"),
    STR("str", "Strength score", CustomEffectGroup.ABILITY_SCORE),
    DEX("dex", "Dexterity score", CustomEffectGroup.ABILITY_SCORE),
    CON("con", "Constitution score", CustomEffectGroup.ABILITY_SCORE),
    INT("int", "Intelligence score", CustomEffectGroup.ABILITY_SCORE),
    WIS("wis", "Wisdom score", CustomEffectGroup.ABILITY_SCORE),
    CHA("cha", "Charisma score", CustomEffectGroup.ABILITY_SCORE),
    SKILL_ACROBATICS("skill:acrobatics", "Acrobatics (DEX)", CustomEffectGroup.SKILL),
    SKILL_ANIMAL_HANDLING("skill:animal-handling", "Animal Handling (WIS)", CustomEffectGroup.SKILL),
    SKILL_ARCANA("skill:arcana", "Arcana (INT)", CustomEffectGroup.SKILL),
    SKILL_ATHLETICS("skill:athletics", "Athletics (STR)", CustomEffectGroup.SKILL),
    SKILL_DECEPTION("skill:deception", "Deception (CHA)", CustomEffectGroup.SKILL),
    SKILL_HISTORY("skill:history", "History (INT)", CustomEffectGroup.SKILL),
    SKILL_INSIGHT("skill:insight", "Insight (WIS)", CustomEffectGroup.SKILL),
    SKILL_INTIMIDATION("skill:intimidation", "Intimidation (CHA)", CustomEffectGroup.SKILL),
    SKILL_INVESTIGATION("skill:investigation", "Investigation (INT)", CustomEffectGroup.SKILL),
    SKILL_MEDICINE("skill:medicine", "Medicine (WIS)", CustomEffectGroup.SKILL),
    SKILL_NATURE("skill:nature", "Nature (INT)", CustomEffectGroup.SKILL),
    SKILL_PERCEPTION("skill:perception", "Perception (WIS)", CustomEffectGroup.SKILL),
    SKILL_PERFORMANCE("skill:performance", "Performance (CHA)", CustomEffectGroup.SKILL),
    SKILL_PERSUASION("skill:persuasion", "Persuasion (CHA)", CustomEffectGroup.SKILL),
    SKILL_RELIGION("skill:religion", "Religion (INT)", CustomEffectGroup.SKILL),
    SKILL_SLEIGHT_OF_HAND("skill:sleight-of-hand", "Sleight of Hand (DEX)", CustomEffectGroup.SKILL),
    SKILL_STEALTH("skill:stealth", "Stealth (DEX)", CustomEffectGroup.SKILL),
    SKILL_SURVIVAL("skill:survival", "Survival (WIS)", CustomEffectGroup.SKILL),
    ;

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
fun customItemSummary(grants: List<Grant>): String {
    fun signed(n: Int) = if (n > 0) "+$n" else "$n"
    val parts = mutableListOf<String>()
    val saves = grants.filterIsInstance<ModifierGrant>().filter { it.target.startsWith("save:") }
    val allSaves =
        saves
            .map { it.value }
            .distinct()
            .singleOrNull()
            ?.takeIf { saves.size == Ability.entries.size }
    allSaves?.toIntOrNull()?.let { parts += "All saves ${signed(it)}" }
    for (g in grants) {
        when (g) {
            is ModifierGrant ->
                if (!(allSaves != null && g.target.startsWith("save:"))) {
                    val label =
                        CustomEffect.entries.firstOrNull { it.key == g.target }?.label ?: g.target.replace(":", " ")
                    parts += "$label ${signed(g.value.toIntOrNull() ?: 0)}"
                }
            is AbilityScoreGrant -> g.bonus.forEach { (ab, n) -> parts += "${ab.name} ${signed(n)}" }
            else -> Unit
        }
    }
    return parts.joinToString(", ")
}
