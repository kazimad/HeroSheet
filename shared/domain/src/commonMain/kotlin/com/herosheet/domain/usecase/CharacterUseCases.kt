package com.herosheet.domain.usecase

import com.herosheet.core.AppError
import com.herosheet.core.AppResult
import com.herosheet.domain.engine.CharacterEngine
import com.herosheet.domain.engine.CharacterSheet
import com.herosheet.domain.engine.ChoiceOption
import com.herosheet.domain.engine.ChoiceOptions
import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.formula.FormulaException
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.ChoiceGrant
import com.herosheet.domain.model.Recharge
import com.herosheet.domain.repository.ContentRepository

class ComputeCharacterSheet(
    private val content: ContentRepository,
) {
    suspend operator fun invoke(character: Character): AppResult<CharacterSheet> =
        try {
            AppResult.Success(CharacterEngine(content.loadIndex(character.packs)).compute(character))
        } catch (e: FormulaException) {
            AppResult.Failure(
                AppError(
                    e.message ?: "Invalid formula",
                    e.entityId,
                    e,
                    ErrorCodes.FORMULA_ERROR,
                    listOf(
                        e.message ?: e.entityId.orEmpty(),
                    ),
                ),
            )
        }
}

class GetAvailableOptions {
    operator fun invoke(choice: ChoiceGrant, index: ContentIndex): List<ChoiceOption> =
        ChoiceOptions.forChoice(choice, index)
}

/** Stores the player's picks for a choice (key = `<featureId>#<choiceId>`); empty picks clear it. */
class ApplyChoice {
    operator fun invoke(character: Character, choiceKey: String, picks: List<String>): Character {
        val choices = character.build.choices.toMutableMap()
        if (picks.isEmpty()) choices.remove(choiceKey) else choices[choiceKey] = picks
        return character.copy(build = character.build.copy(choices = choices))
    }
}

/** Negative [delta] = damage (temporary HP absorb first), positive = healing (capped at max HP). */
class ChangeHp {
    operator fun invoke(character: Character, delta: Int, hpMax: Int): Character {
        val hp = character.state.hp
        val updated =
            if (delta >= 0) {
                hp.copy(current = minOf(hpMax, hp.current + delta))
            } else {
                val damage = -delta
                val absorbed = minOf(hp.temp, damage)
                hp.copy(temp = hp.temp - absorbed, current = maxOf(0, hp.current - (damage - absorbed)))
            }
        return character.copy(state = character.state.copy(hp = updated))
    }
}

/** Sets temporary HP (they never go below 0; whether to keep the higher pool is the player's call). */
class SetTempHp {
    operator fun invoke(character: Character, temp: Int): Character =
        character.copy(state = character.state.copy(hp = character.state.hp.copy(temp = maxOf(0, temp))))
}

class SpendResource {
    operator fun invoke(
        character: Character,
        sheet: CharacterSheet,
        resourceId: String,
        amount: Int = 1,
    ): AppResult<Character> {
        val max =
            sheet.resourcesMax[resourceId]
                ?: return AppResult.Failure(
                    AppError(
                        "Unknown resource",
                        resourceId,
                        code = ErrorCodes.CONTENT_MISSING,
                        args = listOf(resourceId),
                    ),
                )
        val used = character.state.resourcesUsed[resourceId] ?: 0
        if (amount < 0 &&
            used + amount < 0
        ) {
            return AppResult.Failure(
                AppError("Cannot restore more than was spent", resourceId, code = ErrorCodes.RESTORE_TOO_MUCH),
            )
        }
        if (used + amount >
            max
        ) {
            return AppResult.Failure(
                AppError(
                    "Not enough uses left ($max max)",
                    resourceId,
                    code = ErrorCodes.NOT_ENOUGH_USES,
                    args = listOf("$max"),
                ),
            )
        }
        val state = character.state.copy(resourcesUsed = character.state.resourcesUsed + (resourceId to used + amount))
        return AppResult.Success(character.copy(state = state))
    }
}

class TakeLongRest {
    operator fun invoke(character: Character, sheet: CharacterSheet): Character {
        val s = character.state
        // Regain spent Hit Dice up to half of the total (minimum 1), largest dice first.
        var budget = maxOf(1, sheet.hitDice.values.sum() / 2)
        val used = s.hitDiceUsed.toMutableMap()
        for (die in sheet.hitDice.keys.sortedDescending()) {
            val key = "d$die"
            val spent = used[key] ?: 0
            val back = minOf(spent, budget)
            budget -= back
            if (spent - back > 0) used[key] = spent - back else used.remove(key)
        }
        return character.copy(
            state =
                s.copy(
                    hp = s.hp.copy(current = sheet.hpMax),
                    hitDiceUsed = used,
                    deathSaves =
                        com.herosheet.domain.model
                            .DeathSaves(),
                    spellSlotsUsed = emptyList(),
                    resourcesUsed = emptyMap(),
                    exhaustion = maxOf(0, s.exhaustion - 1),
                ),
        )
    }
}

/** One Hit Die spent during a short rest: the die size and the rolled value. */
data class HitDieRoll(
    val die: Int,
    val roll: Int,
)

class TakeShortRest {
    operator fun invoke(
        character: Character,
        sheet: CharacterSheet,
        rolls: List<HitDieRoll> = emptyList(),
    ): AppResult<Character> {
        val s = character.state
        val used = s.hitDiceUsed.toMutableMap()
        var healed = 0
        val conMod = sheet.abilityMods.getValue(Ability.CON)
        for (r in rolls) {
            val key = "d${r.die}"
            val total = sheet.hitDice[r.die] ?: 0
            if ((used[key] ?: 0) >=
                total
            ) {
                return AppResult.Failure(
                    AppError("No $key Hit Dice left", code = ErrorCodes.NO_HIT_DICE, args = listOf(key)),
                )
            }
            used[key] = (used[key] ?: 0) + 1
            healed += maxOf(0, r.roll + conMod)
        }
        val shortRest =
            sheet.resources
                .filter { it.recharge == Recharge.SHORT_REST }
                .map { it.id }
                .toSet()
        return AppResult.Success(
            character.copy(
                state =
                    s.copy(
                        hp = s.hp.copy(current = minOf(sheet.hpMax, s.hp.current + healed)),
                        hitDiceUsed = used,
                        resourcesUsed = s.resourcesUsed.filterKeys { it !in shortRest },
                    ),
            ),
        )
    }
}
