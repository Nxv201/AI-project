package com.nxv.fundmate.core.designsystem

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * A sum typed on the calculator keypad, such as "120000+35000×2". Holds digits and the operators
 * [PLUS], [MINUS], [TIMES] and [DIVIDE]; × and ÷ go before + and −, as on a phone calculator.
 * All functions are pure so they can be tested without Compose.
 */
object AmountExpression {
    const val PLUS = '+'
    const val MINUS = '\u2212'
    const val TIMES = '\u00D7'
    const val DIVIDE = '\u00F7'
    const val TRIPLE_ZERO = "000"

    /** The largest amount the app stores: twelve digits. */
    val MAX_AMOUNT: Long = "9".repeat(FormLimits.MAX_AMOUNT_DIGITS).toLong()

    private val operators = setOf(PLUS, MINUS, TIMES, DIVIDE)
    private val operatorRegex = Regex("[$PLUS$MINUS$TIMES$DIVIDE]")

    fun isOperator(c: Char): Boolean = c in operators

    fun hasOperator(expression: String): Boolean = expression.any(::isOperator)

    /**
     * [expression] after pressing [key]: a digit, [TRIPLE_ZERO] or an operator. Numbers drop leading zeros and stop at
     * twelve digits; an operator replaces one typed just before it and is ignored at the start.
     */
    fun input(expression: String, key: String): String = when {
        key.length == 1 && isOperator(key[0]) -> when {
            expression.isEmpty() -> expression
            isOperator(expression.last()) -> expression.dropLast(1) + key
            else -> expression + key
        }

        key.any { !it.isDigit() } -> expression

        else -> {
            val head = expression.dropLastWhile { it.isDigit() }
            val number = (expression.takeLastWhile { it.isDigit() } + key).trimStart('0')
            head + number.take(FormLimits.MAX_AMOUNT_DIGITS)
        }
    }

    /** [expression] with its last character removed. */
    fun delete(expression: String): String = expression.dropLast(1)

    /**
     * The value of [expression] in đồng, rounded half-up after each division; a trailing operator is ignored.
     * Null when it is empty, divides by zero, or the result is negative or more than [MAX_AMOUNT].
     */
    fun evaluate(expression: String): Long? {
        val trimmed = expression.trimEnd(::isOperator)
        val numbers = trimmed.split(operatorRegex).map { it.toBigDecimalOrNull() }
        val ops = trimmed.filter(::isOperator).toList()
        val result = if (trimmed.isEmpty() || null in numbers) null else sumTerms(numbers.filterNotNull(), ops)
        return result?.takeIf { it.signum() >= 0 && it <= BigDecimal.valueOf(MAX_AMOUNT) }?.toLong()
    }

    /** Folds × and ÷ into terms first, then adds and subtracts the terms. */
    private fun sumTerms(numbers: List<BigDecimal>, ops: List<Char>): BigDecimal? {
        val terms = mutableListOf(numbers[0])
        val signs = mutableListOf<Char>()
        ops.forEachIndexed { i, op ->
            val next = numbers[i + 1]
            when (op) {
                TIMES -> terms[terms.lastIndex] = terms.last() * next

                DIVIDE -> {
                    if (next.signum() == 0) return null
                    terms[terms.lastIndex] = terms.last().divide(next, 0, RoundingMode.HALF_UP)
                }

                else -> {
                    signs += op
                    terms += next
                }
            }
        }
        var total = terms[0]
        signs.forEachIndexed { i, sign -> total = if (sign == PLUS) total + terms[i + 1] else total - terms[i + 1] }
        return total
    }

    /** Raw digits of the result ("" when there is none), the form the view models store. */
    fun resultDigits(expression: String): String = evaluate(expression)?.takeIf { it > 0 }?.toString().orEmpty()

    /** "120.000 + 35.000 × 2": numbers with thousands separators and spaced operators, for display. */
    fun pretty(expression: String): String = buildString {
        var number = StringBuilder()
        fun flush() {
            if (number.isNotEmpty()) append(VndFormatter.groupThousands(number.toString()))
            number = StringBuilder()
        }
        for (c in expression) {
            if (isOperator(c)) {
                flush()
                append(' ').append(c).append(' ')
            } else {
                number.append(c)
            }
        }
        flush()
    }.trim()
}
