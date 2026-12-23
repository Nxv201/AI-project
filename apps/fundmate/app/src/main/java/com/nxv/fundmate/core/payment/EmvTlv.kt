package com.nxv.fundmate.core.payment

private const val TAG_LENGTH = 2
private const val HEADER_LENGTH = 4
private val HEADER = Regex("[0-9]{$HEADER_LENGTH}")

/**
 * The fields of an EMVCo payment code, by tag: each is a two-digit tag, a two-digit length, then that many characters.
 * A value can hold fields of its own. Null when the lengths don't add up to exactly [text]; never throws.
 */
internal fun parseTlv(text: String): Map<String, String>? {
    val fields = generateSequence(fieldAt(text, 0)) { fieldAt(text, it.end) }.toList()
    return fields.takeIf { it.lastOrNull()?.end == text.length }?.associate { it.tag to it.value }
}

/** One field as it is written in a code: what [parseTlv] reads. */
internal fun tlv(tag: String, value: String): String =
    tag + value.length.toString().padStart(HEADER_LENGTH - TAG_LENGTH, '0') + value

private class Field(val tag: String, val value: String, val end: Int)

private fun fieldAt(text: String, start: Int): Field? {
    val header = HEADER.matchAt(text, start)?.value ?: return null
    val valueStart = start + HEADER_LENGTH
    val end = valueStart + header.drop(TAG_LENGTH).toInt()
    return if (end <= text.length) Field(header.take(TAG_LENGTH), text.substring(valueStart, end), end) else null
}
