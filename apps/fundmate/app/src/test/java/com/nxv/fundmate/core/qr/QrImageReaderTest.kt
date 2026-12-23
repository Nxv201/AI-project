package com.nxv.fundmate.core.qr

import org.junit.Assert.assertEquals
import org.junit.Test

class QrImageReaderTest {
    @Test fun hugePhotosAreReadAtASmallerSize() {
        assertEquals(1, sampleSize(1080, 2400))
        assertEquals(1, sampleSize(4000, 3000))
        assertEquals(2, sampleSize(8160, 6120))
        assertEquals(4, sampleSize(16320, 12240))
        // BitmapFactory's answer for a file that isn't a picture.
        assertEquals(1, sampleSize(-1, -1))
    }
}
