package com.herosheet.presentation.sheet

import com.herosheet.domain.model.Hp

enum class HpChangeMode { Damage, Heal, Temp }

/** What an HP change would do, shown in the keypad before it is applied. */
data class HpPreview(
    val after: Hp,
    /** Damage taken by temporary HP first. */
    val absorbedByTemp: Int = 0,
    /** Damage takes the character from above 0 to 0 HP. */
    val dropsToZero: Boolean = false,
    /** 2024 rules: damage left after reaching 0 HP is at least the HP maximum. */
    val instantDeath: Boolean = false,
)

/**
 * Same arithmetic as the ChangeHp / SetTempHp use cases (damage hits temp HP first, healing is capped at the maximum),
 * plus the temporary HP rule: a new value does not stack, the character keeps the higher one.
 */
fun previewHpChange(hp: Hp, hpMax: Int, mode: HpChangeMode, amount: Int): HpPreview {
    val n = maxOf(0, amount)
    return when (mode) {
        HpChangeMode.Heal -> HpPreview(hp.copy(current = minOf(hpMax, hp.current + n)))
        HpChangeMode.Temp -> HpPreview(hp.copy(temp = maxOf(hp.temp, n)))
        HpChangeMode.Damage -> {
            val absorbed = minOf(hp.temp, n)
            val toHp = n - absorbed
            val current = maxOf(0, hp.current - toHp)
            HpPreview(
                after = hp.copy(temp = hp.temp - absorbed, current = current),
                absorbedByTemp = absorbed,
                dropsToZero = hp.current > 0 && current == 0,
                instantDeath = hpMax > 0 && toHp - hp.current >= hpMax,
            )
        }
    }
}

/** New temporary HP value to store: temporary HP never stacks. */
fun tempHpAfter(currentTemp: Int, amount: Int): Int = maxOf(currentTemp, amount)
