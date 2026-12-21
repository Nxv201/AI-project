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

    /**
     * Tightest form, for a calendar day cell: "250k", "1,53tr", "11,3tr", "125tr", "1,2tỷ", and "500đ" below a
     * thousand. Keeps about three significant digits so it fits a seventh of the screen width. Rounded half-up,
     * trailing zeros dropped; a value that rounds up to 1000 moves to the next unit ("1tr", not "1000k").
     */
    fun compact(amount: Long): String {
        val abs = BigDecimal.valueOf(amount).abs()
        if (abs < BigDecimal.valueOf(THOUSAND)) return format(amount)
        var index = COMPACT_UNITS.indexOfFirst { (unit, _) -> abs >= BigDecimal.valueOf(unit) }
        var value = compactValue(abs, index)
        // 999.600đ rounds to "1000k": show it as "1tr". One step is enough, since "1" never rounds up again.
        if (value >= BigDecimal.valueOf(THOUSAND) && index > 0) {
            index--
            value = compactValue(abs, index)
        }
        val digits = value.stripTrailingZeros().toPlainString().replace('.', ',')
        val sign = if (amount < 0) MINUS.toString() else ""
        return sign + digits + COMPACT_UNITS[index].second
    }

    private fun compactValue(abs: BigDecimal, index: Int): BigDecimal {
        val (unit, suffix) = COMPACT_UNITS[index]
        val raw = abs.divide(BigDecimal.valueOf(unit), COMPACT_SCALE, RoundingMode.HALF_UP)
        return raw.setScale(compactDecimals(raw, suffix), RoundingMode.HALF_UP)
    }

    /** "1,5k" but "250k"; "1,53tr", "11,3tr" and "125tr". */
    private fun compactDecimals(value: BigDecimal, suffix: String): Int = when {
        value < BigDecimal.TEN -> if (suffix == "k") 1 else 2
        value < BigDecimal.valueOf(HUNDRED) && suffix != "k" -> 1
        else -> 0
    }

    private const val THOUSAND = 1_000L
    private const val HUNDRED = 100L
    private const val COMPACT_SCALE = 6
    private const val MILLION = 1_000_000L
    private const val BILLION = 1_000_000_000L

    /** Largest unit first, so the first one that fits is picked. */
    private val COMPACT_UNITS = listOf(BILLION to "tỷ", MILLION to "tr", THOUSAND to "k")

    private fun Long.absoluteValueAsString(): String = toString().removePrefix("-")
}
