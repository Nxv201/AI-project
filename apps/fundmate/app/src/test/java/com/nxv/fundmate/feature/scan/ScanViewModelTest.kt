package com.nxv.fundmate.feature.scan

import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.nxv.fundmate.core.payment.SampleCodes
import com.nxv.fundmate.core.qr.QrImageReader
import com.nxv.fundmate.core.qr.QrPictures
import com.nxv.fundmate.testing.MainDispatcherRule
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** Picked pictures go through real files, as compressed as the ones chat apps pass on. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScanViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    @get:Rule val folder = TemporaryFolder()

    private val viewModel = ScanViewModel(QrImageReader(ApplicationProvider.getApplicationContext()))

    private fun resultOf(picture: File): ScanUiState = runBlocking {
        viewModel.onPicked(Uri.fromFile(picture))
        viewModel.uiState.first { !it.isReading }
    }

    private fun resultOf(pixels: IntArray, size: Int = 400): ScanUiState {
        val picture = folder.newFile()
        val bitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        picture.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 40, it) }
        return resultOf(picture)
    }

    private fun problemOf(code: String) = resultOf(QrPictures.draw(code)).problem

    @Test fun ac63_codeSeenInEveryFrame_opensTheFormOnce() = runTest {
        viewModel.uiState.test {
            assertEquals(ScanUiState(), awaitItem())
            repeat(5) { viewModel.onSeen(SampleCodes.TRANSFER_180K) }
            assertEquals(ScanUiState(code = SampleCodes.TRANSFER_180K), awaitItem())

            // The camera moves on before the screen has closed.
            viewModel.onSeen(SampleCodes.shop())
            viewModel.onSeen("https://example.com/menu")
            expectNoEvents()
        }
    }

    @Test fun ac66_cameraSeesAnotherCode_saysWhy_untilARightOneShows() {
        viewModel.onSeen("https://example.com/menu")
        assertEquals(ScanUiState(problem = ScanProblem.NOT_PAYMENT), viewModel.uiState.value)

        viewModel.onSeen(SampleCodes.shop())
        assertEquals(ScanUiState(code = SampleCodes.shop()), viewModel.uiState.value)
    }

    @Test fun ac65_pictureOfAPaymentCode_opensTheForm() {
        val code = SampleCodes.TRANSFER_180K
        assertEquals(ScanUiState(code = code), resultOf(QrPictures.draw(code)))
    }

    @Test fun ac66_shopCode_opensTheFormToo() {
        assertEquals(ScanUiState(code = SampleCodes.shop()), resultOf(QrPictures.draw(SampleCodes.shop())))
    }

    @Test fun ac65_pictureWithoutACode_saysSo() {
        assertEquals(ScanProblem.NO_CODE, resultOf(IntArray(400 * 400) { QrPictures.WHITE }).problem)
    }

    @Test fun ac66_otherAndDamagedCodes_sayWhy() {
        assertEquals(ScanProblem.NOT_PAYMENT, problemOf("https://example.com/menu"))
        assertEquals(ScanProblem.DAMAGED_CODE, problemOf(SampleCodes.TRANSFER_180K.dropLast(1)))
        assertEquals(ScanProblem.DAMAGED_CODE, problemOf(SampleCodes.TRANSFER_180K.replace("180000", "980000")))
    }

    @Test fun fileThatIsNotAPicture_saysSo() {
        assertEquals(ScanProblem.CANNOT_OPEN, resultOf(folder.newFile().apply { writeText("abc") }).problem)
        assertEquals(ScanProblem.CANNOT_OPEN, resultOf(File(folder.root, "missing.jpg")).problem)
    }
}
