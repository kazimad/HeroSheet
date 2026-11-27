package com.herosheet.domain.formula

import kotlin.math.ceil
import kotlin.math.floor

/** Thrown for any malformed formula or unknown variable; always names the owning entity when known. */
class FormulaException(
    val entityId: String?,
    val formula: String,
    detail: String,
) : RuntimeException("Formula \"$formula\"${entityId?.let { " in $it" } ?: ""}: $detail")

/** Variables and class-table columns visible to a formula. */
class FormulaContext(
    val variables: Map<String, Double>,
    /** Column name -> value at the relevant class level (null cell = 0). Null map = no class context. */
    val columns: Map<String, Double?>? = null,
) {
    fun withVariable(name: String, value: Double) = FormulaContext(variables + (name to value), columns)
}

/**
 * Safe formula language (docs/data-model/README.md §6): numbers, variables, `col:name`,
 * `+ - * /`, parentheses and `max/min/floor/ceil`. A hand-written parser; nothing is ever evaluated as code.
 */
object Formulas {
    private const val MAX_LENGTH = 200
    private val FUNCTIONS = setOf("max", "min", "floor", "ceil")

    fun evaluate(formula: String, context: FormulaContext, entityId: String? = null): Double {
        if (formula.length > MAX_LENGTH) throw FormulaException(entityId, formula.take(30) + "…", "too long")
        return try {
            val parser = Parser(tokenize(formula), context)
            parser.parseAll()
        } catch (e: FormulaError) {
            throw FormulaException(entityId, formula, e.message ?: "invalid")
        }
    }

    /** Evaluates and rounds down, which is how 5e rounds derived numbers unless stated otherwise. */
    fun evaluateInt(formula: String, context: FormulaContext, entityId: String? = null): Int =
        floor(evaluate(formula, context, entityId)).toInt()

    private class FormulaError(
        message: String,
    ) : Exception(message)

    private sealed interface Token {
        data class Num(
            val value: Double,
        ) : Token

        data class Ident(
            val name: String,
        ) : Token

        data class Col(
            val name: String,
        ) : Token

        data class Op(
            val ch: Char,
        ) : Token
    }

    private fun tokenize(src: String): List<Token> {
        val out = mutableListOf<Token>()
        var i = 0
        while (i < src.length) {
            val c = src[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || c == '.' -> {
                    val start = i
                    while (i < src.length && (src[i].isDigit() || src[i] == '.')) i++
                    val text = src.substring(start, i)
                    out += Token.Num(text.toDoubleOrNull() ?: throw FormulaError("bad number '$text'"))
                }
                c.isLetter() || c == '_' -> {
                    val start = i
                    while (i < src.length && (src[i].isLetterOrDigit() || src[i] == '_')) i++
                    val name = src.substring(start, i)
                    if (name == "col" && i < src.length && src[i] == ':') {
                        i++
                        val s = i
                        while (i < src.length && (src[i].isLetterOrDigit() || src[i] == '_')) i++
                        if (s == i) throw FormulaError("missing column name after 'col:'")
                        out += Token.Col(src.substring(s, i))
                    } else {
                        out += Token.Ident(name)
                    }
                }
                c in "+-*/()," -> {
                    out += Token.Op(c)
                    i++
                }
                else -> throw FormulaError("unexpected character '$c'")
            }
        }
        return out
    }

    private class Parser(
        private val tokens: List<Token>,
        private val ctx: FormulaContext,
    ) {
        private var pos = 0

        fun parseAll(): Double {
            if (tokens.isEmpty()) throw FormulaError("empty formula")
            val v = expr()
            if (pos != tokens.size) throw FormulaError("unexpected token ${describe(tokens[pos])}")
            return v
        }

        private fun peekOp(): Char? = (tokens.getOrNull(pos) as? Token.Op)?.ch

        private fun expr(): Double {
            var v = term()
            while (true) {
                when (peekOp()) {
                    '+' -> {
                        pos++
                        v += term()
                    }
                    '-' -> {
                        pos++
                        v -= term()
                    }
                    else -> return v
                }
            }
        }

        private fun term(): Double {
            var v = unary()
            while (true) {
                when (peekOp()) {
                    '*' -> {
                        pos++
                        v *= unary()
                    }
                    '/' -> {
                        pos++
                        val d = unary()
                        if (d == 0.0) throw FormulaError("division by zero")
                        v /= d
                    }
                    else -> return v
                }
            }
        }

        private fun unary(): Double {
            if (peekOp() == '-') {
                pos++
                return -unary()
            }
            return primary()
        }

        private fun primary(): Double {
            val t = tokens.getOrNull(pos) ?: throw FormulaError("unexpected end")
            pos++
            return when (t) {
                is Token.Num -> t.value
                is Token.Col -> column(t.name)
                is Token.Ident -> if (peekOp() == '(') call(t.name) else variable(t.name)
                is Token.Op ->
                    if (t.ch == '(') {
                        val v = expr()
                        expect(')')
                        v
                    } else {
                        throw FormulaError("unexpected '${t.ch}'")
                    }
            }
        }

        private fun call(name: String): Double {
            if (name !in FUNCTIONS) throw FormulaError("unknown function '$name'")
            expect('(')
            val args = mutableListOf(expr())
            while (peekOp() == ',') {
                pos++
                args += expr()
            }
            expect(')')
            return when (name) {
                "max" -> args.max()
                "min" -> args.min()
                else -> {
                    if (args.size != 1) throw FormulaError("$name() takes one argument")
                    if (name == "floor") floor(args[0]) else ceil(args[0])
                }
            }
        }

        private fun variable(name: String): Double =
            ctx.variables[name] ?: throw FormulaError("unknown variable '$name'")

        private fun column(name: String): Double {
            val cols = ctx.columns ?: throw FormulaError("'col:$name' used without a class context")
            if (name !in cols) throw FormulaError("unknown column 'col:$name'")
            return cols[name] ?: 0.0
        }

        private fun expect(ch: Char) {
            if (peekOp() != ch) throw FormulaError("expected '$ch'")
            pos++
        }

        private fun describe(t: Token) =
            when (t) {
                is Token.Num -> t.value.toString()
                is Token.Ident -> t.name
                is Token.Col -> "col:${t.name}"
                is Token.Op -> t.ch.toString()
            }
    }
}
