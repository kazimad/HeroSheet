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

    /** Null when valid, otherwise an English message for the player (see [problem]). */
    fun validate(method: AbilityMethod, scores: Map<Ability, Int>, rolled: List<Int> = emptyList()): String? =
        problem(method, scores, rolled)?.message

    /**
     * Null when valid, otherwise what is wrong. For [AbilityMethod.ROLLED], [rolled] are the six dice results and the
     * scores must use exactly those values (2024: roll six times, then assign the results).
     */
    fun problem(
        method: AbilityMethod,
        scores: Map<Ability, Int>,
        rolled: List<Int> = emptyList(),
    ): AbilityScoreProblem? {
        if (method == AbilityMethod.ROLLED &&
            rolled.size != Ability.entries.size
        ) {
            return AbilityScoreProblem.NotRolled
        }
        if (Ability.entries.any { it !in scores }) return AbilityScoreProblem.Incomplete
        return when (method) {
            AbilityMethod.STANDARD_ARRAY ->
                if (scores.values.sortedDescending() != STANDARD_ARRAY) {
                    AbilityScoreProblem.StandardArrayUnused(STANDARD_ARRAY)
                } else {
                    null
                }
            AbilityMethod.POINT_BUY -> {
                val total = pointBuyTotal(scores)
                when {
                    total == null -> AbilityScoreProblem.OutOfRange(POINT_BUY_MIN, POINT_BUY_MAX, pointBuy = true)
                    total > POINT_BUY_BUDGET -> AbilityScoreProblem.OverBudget(total, POINT_BUY_BUDGET)
                    else -> null
                }
            }
            AbilityMethod.ROLLED ->
                when {
                    rolled.any { it !in ROLLED_MIN..ROLLED_MAX } -> AbilityScoreProblem.BadRoll(ROLLED_MIN, ROLLED_MAX)
                    scores.values.sorted() != rolled.sorted() ->
                        AbilityScoreProblem.RolledUnused(rolled.sortedDescending())
                    else -> null
                }
            // Older characters entered by hand: only the range of a 4d6-drop-lowest roll is checked.
            AbilityMethod.MANUAL ->
                if (scores.values.any { it !in ROLLED_MIN..ROLLED_MAX }) {
                    AbilityScoreProblem.OutOfRange(ROLLED_MIN, ROLLED_MAX, pointBuy = false)
                } else {
                    null
                }
        }
    }
}

/** Why a set of ability scores is not valid yet; [message] is the English text, the UI translates by type. */
sealed class AbilityScoreProblem(
    val message: String,
) {
    data object NotRolled : AbilityScoreProblem("Roll your ability scores first.")

    data object Incomplete : AbilityScoreProblem("Set all six ability scores.")

    data class StandardArrayUnused(
        val values: List<Int>,
    ) : AbilityScoreProblem("Use each of ${values.joinToString(", ")} exactly once.")

    data class OutOfRange(
        val min: Int,
        val max: Int,
        val pointBuy: Boolean,
    ) : AbilityScoreProblem(
            "${if (pointBuy) "Point Buy scores" else "Scores"} must be between $min and $max.",
        )

    data class OverBudget(
        val total: Int,
        val budget: Int,
    ) : AbilityScoreProblem("Point Buy costs $total points; the budget is $budget.")

    data class BadRoll(
        val min: Int,
        val max: Int,
    ) : AbilityScoreProblem("Rolled scores must be between $min and $max (4d6, drop the lowest).")

    data class RolledUnused(
        val values: List<Int>,
    ) : AbilityScoreProblem("Assign each rolled value (${values.joinToString(", ")}) exactly once.")
}
