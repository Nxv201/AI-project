package com.nxv.fundmate.core.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads the QR code in a picture the person picked. The picture is only looked at: not kept, not sent anywhere. */
class QrImageReader @Inject constructor(@ApplicationContext context: Context) {
    private val resolver = context.contentResolver

    /** The text of the code, or null when the picture has none. Throws [IOException] when it can't be opened. */
    suspend fun read(uri: Uri): String? = withContext(Dispatchers.IO) {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        load(uri, size)
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(size.outWidth, size.outHeight) }
        val picture = load(uri, options) ?: throw IOException("Not a picture: $uri")
        QrDecoder.decode(picture.toGray(), picture.width, picture.height)
    }

    private fun load(uri: Uri, options: BitmapFactory.Options): Bitmap? =
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }

    /** Row by row, so a big photo takes a byte a pixel here instead of five. */
    private fun Bitmap.toGray(): ByteArray {
        val gray = ByteArray(width * height)
        val row = IntArray(width)
        for (y in 0 until height) {
            getPixels(row, 0, width, 0, y, width, 1)
            for (x in 0 until width) gray[y * width + x] = brightness(row[x])
        }
        return gray
    }
}

private const val MAX_PIXELS = 16_000_000L

/** Reads 1 pixel in [sampleSize] each way: a 12-megapixel photo whole, a 50-megapixel one at half its size. */
internal fun sampleSize(width: Int, height: Int): Int =
    generateSequence(1) { it * 2 }.first { width.toLong() * height / (it * it) <= MAX_PIXELS }
