package com.nxv.fundmate.core.qr

import com.google.zxing.Binarizer
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.GrayscaleLuminanceSource
import com.google.zxing.LuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/** Finds the QR code in a picture with ZXing. No Android here, so it is tested on the JVM. */
internal object QrDecoder {
    private val hints = mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.CHARACTER_SET to "UTF-8")

    /**
     * The text of the QR code in a picture, or null when there is none that can be read.
     * [gray] holds the [brightness] of each pixel, row by row.
     */
    fun decode(gray: ByteArray, width: Int, height: Int): String? {
        val full = GrayscaleLuminanceSource(width, height, gray)
        val half = full.halved()
        // Smaller first: it's quick, and evening out blur and noise reads most photos. The full size is for a small
        // code in a big picture, the last two for faint codes and for light ones on a dark background.
        return sequenceOf<() -> Binarizer>(
            { HybridBinarizer(half.halved()) },
            { HybridBinarizer(half) },
            { HybridBinarizer(full) },
            { GlobalHistogramBinarizer(full) },
            { HybridBinarizer(full.invert()) }
        ).firstNotNullOfOrNull(::read)
    }

    /** ZXing throws when it finds no code, or only part of one. */
    private fun read(binarizer: () -> Binarizer): String? =
        runCatching { QRCodeReader().decode(BinaryBitmap(binarizer()), hints).text }.getOrNull()
}

private const val BYTE = 0xFF
private const val HALF_CLEAR = 128
private const val ALPHA = 24
private const val RED = 16
private const val GREEN = 8
private const val BLUE = 0

/** How bright an ARGB [pixel] is, 0 to 255. A code saved without a background is read as if on white paper. */
internal fun brightness(pixel: Int): Byte {
    fun channel(shift: Int) = pixel ushr shift and BYTE
    val greenHeavyAverage = (channel(RED) + 2 * channel(GREEN) + channel(BLUE)) shr 2
    return (if (channel(ALPHA) < HALF_CLEAR) BYTE else greenHeavyAverage).toByte()
}

/** Half the size, each pixel the average of four. */
private fun LuminanceSource.halved(): LuminanceSource {
    val gray = matrix
    val halfWidth = width / 2
    val halfHeight = height / 2
    fun at(index: Int) = gray[index].toInt() and BYTE
    val averages = ByteArray(halfWidth * halfHeight) {
        val corner = 2 * (it / halfWidth * width + it % halfWidth)
        ((at(corner) + at(corner + 1) + at(corner + width) + at(corner + width + 1)) shr 2).toByte()
    }
    return GrayscaleLuminanceSource(halfWidth, halfHeight, averages)
}
