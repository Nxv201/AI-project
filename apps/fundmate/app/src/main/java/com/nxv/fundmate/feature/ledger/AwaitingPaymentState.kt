package com.nxv.fundmate.feature.ledger

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.payment.BankApp

/** The question over the ledger, if there is one, and what its answers do. */
data class AwaitingPaymentState(
    val payment: AwaitingPayment? = null,
    val onSeen: (Transaction) -> Unit = {},
    val onPaid: (Transaction) -> Unit = {},
    val onOpenAgain: (BankApp, Transaction) -> Unit = { _, _ -> },
    val onCopyAccount: (String) -> Unit = {}
)

@Composable
internal fun awaitingPaymentState(viewModel: AwaitingPaymentViewModel = hiltViewModel()): AwaitingPaymentState {
    val payment by viewModel.payment.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    return AwaitingPaymentState(
        payment = payment,
        onSeen = viewModel::onSeen,
        onPaid = viewModel::onPaid,
        onOpenAgain = { app, transaction ->
            if (!viewModel.openAgain(app, transaction)) {
                val message = resources.getString(R.string.pay_open_failed, app.label)
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        },
        onCopyAccount = { number ->
            context.copyText(number)
            // Newer versions of Android show what was copied by themselves.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                Toast.makeText(context, R.string.pay_account_copied, Toast.LENGTH_SHORT).show()
            }
        }
    )
}

private fun Context.copyText(text: String) {
    getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(null, text))
}
