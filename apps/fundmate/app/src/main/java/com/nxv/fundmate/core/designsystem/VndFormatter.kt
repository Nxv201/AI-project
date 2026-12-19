package com.nxv.fundmate.core.designsystem

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/** Formats VND đồng as "1.234.567đ", independent of the device locale. Negative uses U+2212. */
object VndFormatter {
    const val MINUS = '\u2212'
    private const val GROUP_SIZE = 3

    fun format(amount: Long): String {
        val sign = if (amount < 0) MINUS.toString() else ""
        return sign + groupThousands(amount.absoluteValueAsString()) + "đ"
    }

    /** "1234567" -> "1.234.567". Input must be digits only. */
    fun groupThousands(digits: String): String = digits.reversed().chunked(GROUP_SIZE).joinToString(".").reversed()

    /**
     * Short form for tight spots such as the middle of a chart: "2,61 tr" from a million, "1,5 tỷ" from a billion,
     * otherwise the same as [format]. Rounded half-up to two decimals, trailing zeros dropped.
     */
    fun short(amount: Long): String {
        val abs = abs(amount)
        val (unit, suffix) = when {
            abs >= BILLION -> BILLION to "tỷ"
            abs >= MILLION -> MILLION to "tr"
            else -> return format(amount)
        }
        val value = BigDecimal.valueOf(abs)
            .divide(BigDecimal.valueOf(unit), 2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
            .replace('.', ',')
        val sign = if (amount < 0) MINUS.toString() else ""
        return "$sign$value $suffix"
    }

    private const val MILLION = 1_000_000L
    private const val BILLION = 1_000_000_000L

    private fun Long.absoluteValueAsString(): String = toString().removePrefix("-")
}
