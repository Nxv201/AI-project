package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.payment.BankApp
import com.nxv.fundmate.core.payment.PaymentQr

/**
 * "Mở: MB": the bank app that opens after saving. Its list also has "Không mở app", for a payment made some other way.
 * Nothing is shown when there is no app to choose.
 */
@Composable
internal fun BankAppChip(apps: List<BankApp>, selected: BankApp?, onChange: (BankApp?) -> Unit) {
    if (apps.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    val none = stringResource(R.string.pay_no_app)
    Box {
        PillChip(
            text = selected?.let { stringResource(R.string.pay_app_chip, it.label) } ?: none,
            onClick = { open = true },
            trailingIcon = Icons.Filled.ArrowDropDown
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            (apps + null).forEach { app ->
                DropdownMenuItem(
                    text = { Text(app?.label ?: none) },
                    onClick = {
                        onChange(app)
                        open = false
                    }
                )
            }
        }
    }
}

/** What to do once [app] is open. Shown before it opens, because it then covers this screen. */
@Composable
internal fun bankAppHint(app: BankApp, state: AddTransactionUiState): String = when {
    state.payee is PaymentQr.Transfer -> stringResource(R.string.pay_hint_check, app.label)

    // The bank app reads the sum from the code; it only has to be typed when it isn't there.
    state.amount == 0L || state.amount == state.payee?.amount -> stringResource(R.string.pay_hint_rescan, app.label)

    else -> stringResource(R.string.pay_hint_rescan_amount, app.label, VndFormatter.format(state.amount))
}
