package com.herosheet.domain.usecase

import com.herosheet.core.AppError

/** What one spellcasting class may hold: its list and its limits (`null` prepared = no limit). */
data class CasterLimit(
    val classId: String,
    val spellList: Set<String>,
    val cantrips: Int,
    val prepared: Int?,
)

/** A chosen spell with its level (0 = cantrip). */
data class PickedSpell(
    val id: String,
    val level: Int,
)

/** Counts for the "Cantrips 2/3 · Prepared 4/5" line; [preparedMax] is null when nothing limits it. */
data class SpellCounts(
    val cantrips: Int,
    val cantripsMax: Int,
    val prepared: Int,
    val preparedMax: Int?,
)

/**
 * Limits on chosen spells, per class. A spell on several classes' lists may be assigned to any of them, so the check is
 * Hall's condition: for every set of classes, the spells that fit *only* those classes must fit their combined limits.
 * Cantrips and spells of level 1+ are checked separately. Always-prepared spells must not be passed in.
 */
object SpellSelectionRules {
    fun counts(picked: List<PickedSpell>, casters: List<CasterLimit>) =
        SpellCounts(
            cantrips = picked.count { it.level == 0 },
            cantripsMax = casters.sumOf { it.cantrips },
            prepared = picked.count { it.level > 0 },
            preparedMax =
                casters
                    .takeIf { c ->
                        c.isNotEmpty() && c.all { it.prepared != null }
                    }?.sumOf { it.prepared ?: 0 },
        )

    /** An English error message when [picked] exceeds the limits, otherwise null. */
    fun violation(picked: List<PickedSpell>, casters: List<CasterLimit>): String? =
        violationError(picked, casters)?.message

    /** The error when [picked] exceeds the limits (with a code the UI translates), otherwise null. */
    fun violationError(picked: List<PickedSpell>, casters: List<CasterLimit>): AppError? {
        val distinct = picked.distinctBy { it.id }
        if (!fits(distinct.filter { it.level == 0 }, casters) { it.cantrips }) {
            val max = casters.sumOf { it.cantrips }
            return if (casters.size > 1) {
                AppError(
                    "You know at most $max cantrips across your classes.",
                    code = ErrorCodes.CANTRIPS_MAX_MULTI,
                    args = listOf("$max"),
                )
            } else {
                AppError("You know at most $max cantrips.", code = ErrorCodes.CANTRIPS_MAX, args = listOf("$max"))
            }
        }
        if (!fits(distinct.filter { it.level > 0 }, casters) { it.prepared }) {
            val max = counts(distinct, casters).preparedMax
            return if (max != null) {
                AppError("You can prepare at most $max spells.", code = ErrorCodes.PREPARED_MAX, args = listOf("$max"))
            } else {
                AppError("Too many spells for one of your classes.", code = ErrorCodes.PREPARED_CLASS_LIMIT)
            }
        }
        return null
    }

    /** True when adding [spell] to [picked] keeps every limit satisfied. */
    fun canAdd(picked: List<PickedSpell>, spell: PickedSpell, casters: List<CasterLimit>): Boolean =
        violation(picked + spell, casters) == null

    private fun fits(spells: List<PickedSpell>, casters: List<CasterLimit>, limit: (CasterLimit) -> Int?): Boolean {
        if (spells.isEmpty()) return true
        // Casters that can hold each spell, as a bit set over `casters`.
        val masks =
            spells.map { s ->
                casters.indices.fold(0) { m, i ->
                    if (s.id in
                        casters[i].spellList
                    ) {
                        m or (1 shl i)
                    } else {
                        m
                    }
                }
            }
        if (masks.any { it == 0 }) return false
        for (subset in 1 until (1 shl casters.size)) {
            val inside = masks.count { it and subset.inv() == 0 }
            if (inside == 0) continue
            val capacity =
                casters.indices
                    .filter { subset and (1 shl it) != 0 }
                    .fold(0L) { acc, i -> limit(casters[i])?.let { acc + it } ?: return@fold acc + Int.MAX_VALUE }
            if (inside > capacity) return false
        }
        return true
    }
}
