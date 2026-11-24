package com.herosheet.domain.formula

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FormulaTest {
    private val ctx =
        FormulaContext(
            variables = mapOf("level" to 5.0, "class_level" to 5.0, "prof" to 3.0, "cha_mod" to 3.0, "dex_mod" to -1.0),
            columns = mapOf("channel_divinity" to 2.0, "empty" to null),
        )

    private fun eval(f: String) = Formulas.evaluate(f, ctx, "test:entity")

    @Test
    fun arithmeticAndPrecedence() {
        assertEquals(7.0, eval("1 + 2 * 3"))
        assertEquals(9.0, eval("(1 + 2) * 3"))
        assertEquals(-4.0, eval("-(1 + 3)"))
        assertEquals(2.5, eval("5 / 2"))
        assertEquals(1.0, eval("10 - 4 - 5"))
    }

    @Test
    fun variablesColumnsAndFunctions() {
        assertEquals(25.0, eval("5 * class_level"))
        assertEquals(3.0, eval("max(1, cha_mod)"))
        assertEquals(1.0, eval("max(1, dex_mod)"))
        assertEquals(-1.0, eval("min(1, dex_mod, 4)"))
        assertEquals(2.0, eval("col:channel_divinity"))
        assertEquals(0.0, eval("col:empty"))
        assertEquals(3.0, eval("ceil(5 / 2)"))
        assertEquals(2.0, eval("floor(5 / 2)"))
        assertEquals(9.0, eval("8 + 1"))
        assertEquals(2, Formulas.evaluateInt("5 / 2", ctx))
        assertEquals(-1, Formulas.evaluateInt("-1 / 2", ctx))
    }

    @Test
    fun errorsNameTheEntity() {
        val e = assertFailsWith<FormulaException> { eval("1 +") }
        assertEquals("test:entity", e.entityId)
        assertTrue(e.message!!.contains("test:entity"))
        listOf(
            "",
            "foo",
            "col:",
            "col:nope",
            "1 / 0",
            "(1 + 2",
            "1 2",
            "sqrt(4)",
            "floor(1, 2)",
            "max(",
            "1 $ 2",
            "1..2",
            "__import__('os')",
            "*3",
            "max 3",
        ).forEach { bad -> assertFailsWith<FormulaException>(bad) { eval(bad) } }
    }

    @Test
    fun columnWithoutClassContextFails() {
        assertFailsWith<FormulaException> { Formulas.evaluate("col:x", FormulaContext(emptyMap())) }
    }

    @Test
    fun overlongFormulaRejected() {
        assertFailsWith<FormulaException> { Formulas.evaluate("1+".repeat(200) + "1", ctx) }
    }
}
