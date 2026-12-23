package com.nxv.fundmate.feature.ledger

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import kotlinx.coroutines.launch

/**
 * The scan button's action: pick a picture of a QR code with the system photo picker, which needs no permission.
 * A code to pay with goes to [onCode]; otherwise [snackbarHostState] says what is wrong.
 */
@Composable
internal fun rememberQrImagePicker(
    snackbarHostState: SnackbarHostState,
    onCode: (String) -> Unit,
    viewModel: QrImageViewModel = hiltViewModel()
): LedgerScanState {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val problem = uiState.problem?.let { stringResource(it.textRes) }
    LaunchedEffect(uiState.code) {
        val code = uiState.code ?: return@LaunchedEffect
        viewModel.onHandled()
        onCode(code)
    }
    val messages = rememberCoroutineScope()
    LaunchedEffect(problem) {
        if (problem == null) return@LaunchedEffect
        // First, so that someone who goes on to "+" while the message shows isn't told again on the way back.
        viewModel.onHandled()
        messages.launch { snackbarHostState.showSnackbar(problem) }
    }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { if (it != null) viewModel.onPicked(it) }
    return LedgerScanState(
        isReading = uiState.isReading,
        onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
    )
}

private val QrImageProblem.textRes: Int
    get() = when (this) {
        QrImageProblem.NO_CODE -> R.string.qr_no_code
        QrImageProblem.NOT_PAYMENT -> R.string.qr_not_payment
        QrImageProblem.DAMAGED_CODE -> R.string.qr_damaged
        QrImageProblem.CANNOT_OPEN -> R.string.qr_cannot_open
    }
