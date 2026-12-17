package com.nxv.fundmate.core.designsystem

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

    private fun Long.absoluteValueAsString(): String = toString().removePrefix("-")
}
