package com.herosheet.domain.usecase

/** Stable codes of [com.herosheet.core.AppError]s a player can run into; the UI translates them (ADR-029). */
object ErrorCodes {
    /** args: max. */
    const val CANTRIPS_MAX = "spells.cantrips_max"

    /** args: max. */
    const val CANTRIPS_MAX_MULTI = "spells.cantrips_max_multi"

    /** args: max. */
    const val PREPARED_MAX = "spells.prepared_max"
    const val PREPARED_CLASS_LIMIT = "spells.prepared_class_limit"
    const val NOT_A_CASTER = "spells.not_a_caster"

    /** args: spell name, spell level, highest slot level. */
    const val SPELL_LEVEL_TOO_HIGH = "spells.level_too_high"

    /** args: spell name. */
    const val SPELL_NOT_ON_LIST = "spells.not_on_list"

    /** args: max uses. */
    const val NOT_ENOUGH_USES = "resource.not_enough"
    const val RESTORE_TOO_MUCH = "resource.restore_too_much"

    /** args: die ("d8"). */
    const val NO_HIT_DICE = "rest.no_hit_dice"

    /** args: max level. */
    const val MAX_LEVEL = "level.max"

    /** args: one per unmet requirement, "class name|ability id|minimum" ("Wizard|int|13"). */
    const val MULTICLASS_REQUIREMENTS = "level.multiclass_requirements"

    /** Something the character refers to is not in its enabled packs. args: the id. */
    const val CONTENT_MISSING = "content.missing"

    /** A formula in the content could not be evaluated. args: the message. */
    const val FORMULA_ERROR = "content.formula"

    /** args: die size. */
    const val HP_ROLL_RANGE = "level.hp_roll_range"

    /** args: pending prompts, joined. */
    const val NEEDS_DECISION = "build.needs_decision"
    const val NAME_MISSING = "build.name_missing"
    const val CLASS_MISSING = "build.class_missing"
    const val SPECIES_MISSING = "build.species_missing"
    const val BACKGROUND_MISSING = "build.background_missing"
}
