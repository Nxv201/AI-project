package com.nxv.fundmate.feature.ledger

import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.payment.SampleCodes
import com.nxv.fundmate.core.qr.QrImageReader
import com.nxv.fundmate.core.qr.QrPictures
import com.nxv.fundmate.testing.MainDispatcherRule
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** Goes through real picture files, as compressed as the ones chat apps pass on. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QrImageViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    @get:Rule val folder = TemporaryFolder()

    private val viewModel = QrImageViewModel(QrImageReader(ApplicationProvider.getApplicationContext()))

    private fun resultOf(picture: File): QrImageUiState = runBlocking {
        viewModel.onPicked(Uri.fromFile(picture))
        viewModel.uiState.first { !it.isReading }
    }

    private fun resultOf(pixels: IntArray, size: Int = 400): QrImageUiState {
        val picture = folder.newFile()
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        picture.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 40, it) }
        return resultOf(picture)
    }

    private fun problemOf(code: String) = resultOf(QrPictures.draw(code)).problem

    @Test fun ac65_pictureOfAPaymentCode_opensTheForm() {
        val code = SampleCodes.TRANSFER_180K
        assertEquals(QrImageUiState(code = code), resultOf(QrPictures.draw(code)))
        viewModel.onHandled()
        assertEquals(QrImageUiState(), viewModel.uiState.value)
    }

    @Test fun ac66_shopCode_opensTheFormToo() {
        assertEquals(QrImageUiState(code = SampleCodes.shop()), resultOf(QrPictures.draw(SampleCodes.shop())))
    }

    @Test fun ac65_pictureWithoutACode_saysSo() {
        assertEquals(QrImageProblem.NO_CODE, resultOf(IntArray(400 * 400) { QrPictures.WHITE }).problem)
    }

    @Test fun ac66_otherAndDamagedCodes_sayWhy() {
        assertEquals(QrImageProblem.NOT_PAYMENT, problemOf("https://example.com/menu"))
        assertEquals(QrImageProblem.DAMAGED_CODE, problemOf(SampleCodes.TRANSFER_180K.dropLast(1)))
        assertEquals(QrImageProblem.DAMAGED_CODE, problemOf(SampleCodes.TRANSFER_180K.replace("180000", "980000")))
    }

    @Test fun fileThatIsNotAPicture_saysSo() {
        assertEquals(QrImageProblem.CANNOT_OPEN, resultOf(folder.newFile().apply { writeText("abc") }).problem)
        assertEquals(QrImageProblem.CANNOT_OPEN, resultOf(File(folder.root, "missing.jpg")).problem)
    }
}
