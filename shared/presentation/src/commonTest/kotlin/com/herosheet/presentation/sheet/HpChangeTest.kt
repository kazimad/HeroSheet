package com.herosheet.presentation.sheet

import com.herosheet.domain.model.Hp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HpChangeTest {
    @Test
    fun damageHitsTempHpFirst() {
        val p = previewHpChange(Hp(current = 27, temp = 5), hpMax = 32, mode = HpChangeMode.Damage, amount = 9)
        assertEquals(Hp(current = 23, temp = 0), p.after)
        assertEquals(5, p.absorbedByTemp)
        assertFalse(p.dropsToZero)
    }

    @Test
    fun damageToZeroAndInstantDeath() {
        val down = previewHpChange(Hp(current = 7), hpMax = 10, mode = HpChangeMode.Damage, amount = 12)
        assertEquals(0, down.after.current)
        assertTrue(down.dropsToZero)
        assertFalse(down.instantDeath) // 5 left over < 10
        val dead = previewHpChange(Hp(current = 7), hpMax = 10, mode = HpChangeMode.Damage, amount = 17)
        assertTrue(dead.instantDeath) // 10 left over >= 10
        val alreadyDown = previewHpChange(Hp(current = 0), hpMax = 10, mode = HpChangeMode.Damage, amount = 3)
        assertFalse(alreadyDown.dropsToZero)
    }

    @Test
    fun healIsCappedAndTempDoesNotStack() {
        assertEquals(10, previewHpChange(Hp(current = 7), 10, HpChangeMode.Heal, 9).after.current)
        assertEquals(8, previewHpChange(Hp(current = 1, temp = 8), 10, HpChangeMode.Temp, 5).after.temp)
        assertEquals(6, previewHpChange(Hp(current = 1, temp = 2), 10, HpChangeMode.Temp, 6).after.temp)
        assertEquals(8, tempHpAfter(8, 5))
    }
}
