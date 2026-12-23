package com.nxv.fundmate.core.qr

import com.nxv.fundmate.core.payment.PaymentQr
import com.nxv.fundmate.core.payment.SampleCodes
import com.nxv.fundmate.core.qr.QrPictures.BLACK
import com.nxv.fundmate.core.qr.QrPictures.CLEAR
import com.nxv.fundmate.core.qr.QrPictures.WHITE
import com.nxv.fundmate.core.qr.QrPictures.draw
import com.nxv.fundmate.core.qr.QrPictures.gray
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrDecoderTest {
    private val code = SampleCodes.TRANSFER_180K

    /** Reads a square picture. */
    private fun decode(pixels: IntArray): String? {
        val size = sqrt(pixels.size.toDouble()).toInt()
        return QrDecoder.decode(ByteArray(pixels.size) { brightness(pixels[it]) }, size, size)
    }

    /** Makes each pixel up to [amount] darker or brighter, the same way on every run. */
    private fun IntArray.withNoise(amount: Int): IntArray {
        val random = Random(1)
        return IntArray(size) { gray(((this[it] and 0xFF) + random.nextInt(-amount, amount + 1)).coerceIn(0, 255)) }
    }

    @Test fun ac65_codeInAPicture_isRead() {
        val text = decode(draw(code))
        assertEquals(code, text)
        assertEquals(180_000L, (PaymentQr.parse(text.orEmpty()) as PaymentQr.Transfer).amount)
    }

    @Test fun ac65_pictureWithoutACode_givesNull() {
        val blank = IntArray(400 * 400) { WHITE }
        assertNull(decode(blank))
        assertNull(decode(blank.withNoise(255)))
        assertNull(decode(intArrayOf(BLACK)))
    }

    @Test fun ac65_grainyPicture_isRead() {
        assertEquals(code, decode(draw(code).withNoise(120)))
    }

    @Test fun ac65_bigPhotoInTheDark_isRead() {
        assertEquals(code, decode(draw(code, size = 800, dark = gray(90), light = gray(150)).withNoise(40)))
    }

    @Test fun ac65_smallCode_isRead() {
        assertEquals(code, decode(draw(code, size = 120)))
    }

    @Test fun ac65_faintCode_isRead() {
        assertEquals(code, decode(draw(code, dark = gray(110), light = gray(140))))
    }

    @Test fun ac65_lightCodeOnDark_isRead() {
        assertEquals(code, decode(draw(code, dark = WHITE, light = BLACK)))
    }

    @Test fun ac65_codeWithoutABackground_isRead() {
        assertEquals(code, decode(draw(code, light = CLEAR)))
    }

    @Test fun accentsAreRead() {
        assertEquals("Cơm tấm Cô Ba, 45.000đ", decode(draw("Cơm tấm Cô Ba, 45.000đ")))
    }
}
