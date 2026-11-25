package com.herosheet.domain.usecase

import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityMethod
import kotlin.random.Random

/** Ability score generation rules of the 2024 core rules (Standard Array, Point Buy, rolling 4d6). */
object AbilityScoreRules {
    val STANDARD_ARRAY: List<Int> = listOf(15, 14, 13, 12, 10, 8)
    const val POINT_BUY_BUDGET = 27
    const val POINT_BUY_MIN = 8
    const val POINT_BUY_MAX = 15

    /** Rolled scores: 4d6, drop the lowest die. */
    const val ROLLED_MIN = 3
    const val ROLLED_MAX = 18

    /** Background and Ability Score Improvement increases can't raise a score above this (epic boons go to 30). */
    const val INCREASE_CAP = 20

    private val POINT_COST = mapOf(8 to 0, 9 to 1, 10 to 2, 11 to 3, 12 to 4, 13 to 5, 14 to 7, 15 to 9)

    /**
     * Starting scores for [method]: the standard array in order, all 8 for point buy. Rolled has none until the dice
     * are rolled (see [roll4d6DropLowest]).
     */
    fun defaultScores(method: AbilityMethod): Map<Ability, Int> =
        when (method) {
            AbilityMethod.STANDARD_ARRAY -> Ability.entries.zip(STANDARD_ARRAY).toMap()
            AbilityMethod.POINT_BUY -> Ability.entries.associateWith { POINT_BUY_MIN }
            AbilityMethod.ROLLED -> emptyMap()
            AbilityMethod.MANUAL -> Ability.entries.associateWith { 10 }
        }

    /** One ability score rolled as 4d6, dropping the lowest die (3..18). */
    fun roll4d6DropLowest(random: Random = Random.Default): Int =
        List(4) { random.nextInt(1, 7) }
            .sorted()
            .drop(1)
            .sum()

    fun pointBuyCost(score: Int): Int? = POINT_COST[score]

    fun pointBuyTotal(scores: Map<Ability, Int>): Int? =
        Ability.entries.sumOf { pointBuyCost(scores[it] ?: return null) ?: return null }

    /**
     * Null when valid, otherwise a message for the player. For [AbilityMethod.ROLLED], [rolled] are the six dice
     * results and the scores must use exactly those values (2024: roll six times, then assign the results).
     */
    fun validate(method: AbilityMethod, scores: Map<Ability, Int>, rolled: List<Int> = emptyList()): String? {
        if (method == AbilityMethod.ROLLED &&
            rolled.size != Ability.entries.size
        ) {
            return "Roll your ability scores first."
        }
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
            AbilityMethod.ROLLED ->
                when {
                    rolled.any { it !in ROLLED_MIN..ROLLED_MAX } ->
                        "Rolled scores must be between $ROLLED_MIN and $ROLLED_MAX (4d6, drop the lowest)."
                    scores.values.sorted() != rolled.sorted() ->
                        "Assign each rolled value (${rolled.sortedDescending().joinToString(", ")}) exactly once."
                    else -> null
                }
            // Older characters entered by hand: only the range of a 4d6-drop-lowest roll is checked.
            AbilityMethod.MANUAL ->
                if (scores.values.any { it !in ROLLED_MIN..ROLLED_MAX }) {
                    "Scores must be between $ROLLED_MIN and $ROLLED_MAX."
                } else {
                    null
                }
        }
    }
}
