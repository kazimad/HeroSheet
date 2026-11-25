package com.herosheet.presentation.builder

import com.herosheet.domain.model.AbilityMethod
import com.herosheet.domain.usecase.AbilityScoreRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Regression: a new draft showed Standard Array as selected but had no scores, so the step was empty and Next blocked. */
class BuilderDefaultsTest {
    @Test
    fun newDraftStartsWithAValidStandardArray() {
        val draft = BuilderUiState().draft
        assertEquals(AbilityMethod.STANDARD_ARRAY, draft.method)
        assertEquals(6, draft.scores.size)
        assertNull(AbilityScoreRules.validate(draft.method, draft.scores))
    }

    @Test
    fun everyMethodHasValidDefaults() {
        for (method in AbilityMethod.entries) {
            assertNull(AbilityScoreRules.validate(method, AbilityScoreRules.defaultScores(method)), method.name)
        }
    }
}
