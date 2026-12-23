package com.nxv.fundmate.core.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/** Draws QR codes for tests. */
object QrPictures {
    const val BLACK = 0xFF000000.toInt()
    const val WHITE = -1
    const val CLEAR = 0

    /** A square picture of the code for [text], [size] pixels wide, as ARGB pixels row by row. */
    fun draw(text: String, size: Int = 400, dark: Int = BLACK, light: Int = WHITE): IntArray {
        val hints = mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
        val code = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
        return IntArray(size * size) { if (code[it % size, it / size]) dark else light }
    }

    fun gray(level: Int): Int = BLACK or (level shl 16) or (level shl 8) or level
}
