package com.herosheet.domain.usecase

import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityMethod

/** Ability score generation rules of the 2024 core rules (Standard Array, Point Buy). */
object AbilityScoreRules {
    val STANDARD_ARRAY: List<Int> = listOf(15, 14, 13, 12, 10, 8)
    const val POINT_BUY_BUDGET = 27
    const val POINT_BUY_MIN = 8
    const val POINT_BUY_MAX = 15

    private val POINT_COST = mapOf(8 to 0, 9 to 1, 10 to 2, 11 to 3, 12 to 4, 13 to 5, 14 to 7, 15 to 9)

    /** Starting scores for [method]: the standard array in order, all 8 for point buy, all 10 otherwise. */
    fun defaultScores(method: AbilityMethod): Map<Ability, Int> =
        when (method) {
            AbilityMethod.STANDARD_ARRAY -> Ability.entries.zip(STANDARD_ARRAY).toMap()
            AbilityMethod.POINT_BUY -> Ability.entries.associateWith { POINT_BUY_MIN }
            else -> Ability.entries.associateWith { 10 }
        }

    fun pointBuyCost(score: Int): Int? = POINT_COST[score]

    fun pointBuyTotal(scores: Map<Ability, Int>): Int? =
        Ability.entries.sumOf { pointBuyCost(scores[it] ?: return null) ?: return null }

    /** Null when valid, otherwise a message for the player. */
    fun validate(method: AbilityMethod, scores: Map<Ability, Int>): String? {
        if (Ability.entries.any { it !in scores }) return "Set all six ability scores."
        return when (method) {
            AbilityMethod.STANDARD_ARRAY ->
                if (scores.values.sortedDescending() != STANDARD_ARRAY) {
                    "Use each of ${STANDARD_ARRAY.joinToString(", ")} exactly once."
                } else {
                    null
                }
            AbilityMethod.POINT_BUY -> {
                val total = pointBuyTotal(scores)
                when {
                    total == null -> "Point Buy scores must be between $POINT_BUY_MIN and $POINT_BUY_MAX."
                    total > POINT_BUY_BUDGET -> "Point Buy costs $total points; the budget is $POINT_BUY_BUDGET."
                    else -> null
                }
            }
            AbilityMethod.ROLLED, AbilityMethod.MANUAL ->
                if (scores.values.any { it !in 1..30 }) "Scores must be between 1 and 30." else null
        }
    }
}
