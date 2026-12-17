package com.nxv.fundmate.core.designsystem

object FormLimits {
    const val MAX_AMOUNT_DIGITS = 12
    const val MAX_NOTE_LENGTH = 200
    const val MAX_GROUP_NAME = 50
    const val MAX_MEMBER_NAME = 30
    const val MAX_TITLE = 100

    /** Keeps digits only, drops leading zeros, caps the length. */
    fun amountDigits(text: String): String = text.filter(Char::isDigit).trimStart('0').take(MAX_AMOUNT_DIGITS)
}
