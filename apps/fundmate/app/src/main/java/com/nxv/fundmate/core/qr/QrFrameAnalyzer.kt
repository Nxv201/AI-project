package com.nxv.fundmate.core.qr

import android.graphics.Rect
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import kotlin.math.hypot
import zxingcpp.BarcodeReader

/**
 * Passes the text of the QR code in front of the camera to [onText], again for every frame that shows it. Reads with
 * zxing-cpp, which finds more of the codes that are far away, bent or out of focus than the ZXing of [QrDecoder].
 */
internal class QrFrameAnalyzer(private val onText: (String) -> Unit) : ImageAnalysis.Analyzer {
    private val reader = BarcodeReader(
        BarcodeReader.Options(
            formats = setOf(BarcodeReader.Format.QR_CODE),
            tryHarder = true,
            tryInvert = true,
            tryDownscale = true,
            textMode = BarcodeReader.TextMode.PLAIN
        )
    )

    override fun analyze(image: ImageProxy) {
        image.use {
            // Only the middle, which the screen shows. Of several codes on a counter, the most central one is meant.
            val side = minOf(it.width, it.height)
            val left = (it.width - side) / 2
            val top = (it.height - side) / 2
            it.setCropRect(Rect(left, top, left + side, top + side))
            reader.read(it).minByOrNull { code -> code.position.distanceTo(side / 2) }?.text?.let(onText)
        }
    }

    private fun BarcodeReader.Position.distanceTo(middle: Int): Float = hypot(
        (topLeft.x + bottomRight.x) / 2f - middle,
        (topLeft.y + bottomRight.y) / 2f - middle
    )
}
