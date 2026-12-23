package com.nxv.fundmate.feature.ledger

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
import kotlinx.coroutines.launch

enum class QrImageProblem { NO_CODE, NOT_PAYMENT, DAMAGED_CODE, CANNOT_OPEN }

data class QrImageUiState(
    val isReading: Boolean = false,
    /** Text of a code to pay with, until the add form opens with it. */
    val code: String? = null,
    /** Why the picture can't be used, until the person is told. */
    val problem: QrImageProblem? = null
)

/** Reads the QR code in a picture picked on the ledger, and checks that it is one to pay with. */
@HiltViewModel
class QrImageViewModel @Inject constructor(private val reader: QrImageReader) : ViewModel() {
    private val _uiState = MutableStateFlow(QrImageUiState())
    val uiState: StateFlow<QrImageUiState> = _uiState.asStateFlow()

    fun onPicked(picture: Uri) {
        _uiState.value = QrImageUiState(isReading = true)
        viewModelScope.launch {
            _uiState.value = try {
                stateFor(reader.read(picture))
            } catch (e: IOException) {
                Log.w(TAG, "Cannot open the picture", e)
                QrImageUiState(problem = QrImageProblem.CANNOT_OPEN)
            }
        }
    }

    fun onHandled() {
        _uiState.value = QrImageUiState()
    }

    private fun stateFor(text: String?): QrImageUiState = when (text?.let { PaymentQr.parse(it) }) {
        is PaymentQr.Payable -> QrImageUiState(code = text)
        PaymentQr.Unreadable(PaymentQr.Reason.NOT_PAYMENT) -> QrImageUiState(problem = QrImageProblem.NOT_PAYMENT)
        is PaymentQr.Unreadable -> QrImageUiState(problem = QrImageProblem.DAMAGED_CODE)
        null -> QrImageUiState(problem = QrImageProblem.NO_CODE)
    }

    private companion object {
        const val TAG = "QrImage"
    }
}
