package com.nxv.fundmate.feature.scan

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.payment.PaymentQr
import com.nxv.fundmate.core.qr.QrImageReader
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ScanProblem { NO_CODE, NOT_PAYMENT, DAMAGED_CODE, CANNOT_OPEN, NO_CAMERA }

data class ScanUiState(
    /** True while a picked picture is being read. */
    val isReading: Boolean = false,
    /** Text of a code to pay with: the add form opens with it. */
    val code: String? = null,
    /** Why the last code or picture can't be used. */
    val problem: ScanProblem? = null
)

/** Takes the QR code from the camera or from a picked picture, and checks that it is one to pay with. */
@HiltViewModel
class ScanViewModel @Inject constructor(private val reader: QrImageReader) : ViewModel() {
    private val _uiState = MutableStateFlow(ScanUiState())
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    /** The camera reports a code again for every frame that shows it. The first one to pay with is kept. */
    fun onSeen(text: String) = _uiState.update { if (it.code != null || it.isReading) it else stateFor(text) }

    fun onNoCamera() {
        _uiState.value = ScanUiState(problem = ScanProblem.NO_CAMERA)
    }

    fun onPicked(picture: Uri) {
        _uiState.value = ScanUiState(isReading = true)
        viewModelScope.launch {
            _uiState.value = try {
                stateFor(reader.read(picture))
            } catch (e: IOException) {
                Log.w(TAG, "Cannot open the picture", e)
                ScanUiState(problem = ScanProblem.CANNOT_OPEN)
            }
        }
    }

    private fun stateFor(text: String?): ScanUiState = when (text?.let { PaymentQr.parse(it) }) {
        is PaymentQr.Payable -> ScanUiState(code = text)
        PaymentQr.Unreadable(PaymentQr.Reason.NOT_PAYMENT) -> ScanUiState(problem = ScanProblem.NOT_PAYMENT)
        is PaymentQr.Unreadable -> ScanUiState(problem = ScanProblem.DAMAGED_CODE)
        null -> ScanUiState(problem = ScanProblem.NO_CODE)
    }

    private companion object {
        const val TAG = "Scan"
    }
}
