package com.nxv.fundmate.core.payment

private const val POLYNOMIAL = 0x1021
private const val START = 0xFFFF
private const val TOP_BIT = 0x8000
private const val WORD = 0xFFFF
private const val BYTE = 0xFF
private const val BITS_PER_BYTE = 8
private const val HEX = 16
private const val HEX_DIGITS = 4

/** CRC-16/CCITT-FALSE of [text] as four hex digits: the checksum at the end of every EMVCo payment code. */
internal fun crc16(text: String): String {
    var crc = START
    for (byte in text.encodeToByteArray()) {
        crc = crc xor ((byte.toInt() and BYTE) shl BITS_PER_BYTE)
        repeat(BITS_PER_BYTE) {
            crc = (if (crc and TOP_BIT != 0) (crc shl 1) xor POLYNOMIAL else crc shl 1) and WORD
        }
    }
    return crc.toString(HEX).uppercase().padStart(HEX_DIGITS, '0')
}
