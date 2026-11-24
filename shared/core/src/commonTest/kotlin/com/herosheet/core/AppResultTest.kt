package com.herosheet.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppResultTest {
    @Test
    fun mapTransformsSuccess() {
        assertEquals(4, AppResult.Success(2).map { it * 2 }.getOrNull())
    }

    @Test
    fun mapKeepsFailure() {
        val failure: AppResult<Int> = AppResult.Failure(AppError("boom", entityId = "x"))
        assertNull(failure.map { it * 2 }.getOrNull())
    }
}
