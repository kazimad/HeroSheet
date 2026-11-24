package com.herosheet.pipeline

import com.herosheet.domain.model.ProficiencyGrant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PipelineTest {
    private val report = Report()
    private val cleaner = TextCleaner(sequenceOf("You regain expended uses. Bludgeoning damage."), report)

    @Test
    fun rejoinsBrokenWordsOnlyWhenTheWordExistsElsewhere() {
        assertEquals("regain expended uses", cleaner.clean("regain ex- pended uses"))
        assertEquals("Bludgeoning", cleaner.clean("Blud- geoning"))
        // Unknown joined form: left alone, and reported.
        assertEquals("two- handed", cleaner.clean("two- handed"))
        assertEquals(1, report.notes()["Unrepaired broken words"]?.size)
    }

    @Test
    fun repairsMojibakeAndIndentation() {
        assertEquals("artisan’s tools\nnext", cleaner.clean("artisanâ€™s tools\n  next"))
    }

    @Test
    fun mapsProficiencyIndexesToRefs() {
        val grants =
            ProficiencyMapper(
                Report(),
            ).grants("Test", listOf("all-armor", "shields", "martial-weapons", "skill-arcana", "weird"))
        val armor = grants.filterIsInstance<ProficiencyGrant>().first { it.kind == "armor" }
        assertEquals(listOf("ref:armor/light", "ref:armor/medium", "ref:armor/heavy", "ref:armor/shield"), armor.ids)
        assertEquals(
            listOf("ref:skill/arcana"),
            grants.filterIsInstance<ProficiencyGrant>().first { it.kind == "skill" }.ids,
        )
        assertNull(grants.filterIsInstance<ProficiencyGrant>().firstOrNull { it.kind == "tool" })
    }
}
