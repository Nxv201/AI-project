package com.nxv.fundmate.feature.groups

import android.content.res.Resources
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.AmountField
import com.nxv.fundmate.core.designsystem.DateButton
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.designsystem.rememberHapticConfirm
import com.nxv.fundmate.core.model.PersonalEntry
import java.time.LocalDate

@Composable
fun PayoutRoute(onBack: () -> Unit, viewModel: PayoutViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = rememberHapticConfirm()
    LaunchedEffect(uiState.saved) {
        if (uiState.saved) {
            haptic()
            onBack()
        }
    }
    PayoutScreen(
        uiState = uiState,
        onBack = onBack,
        onAmountChange = viewModel::onAmountChange,
        onDateChange = viewModel::onDateChange,
        onNoteChange = viewModel::onNoteChange,
        onPersonalChange = viewModel::onPersonalChange,
        onSave = viewModel::onSave
    )
}

@Composable
fun PayoutScreen(
    uiState: PayoutUiState,
    onBack: () -> Unit,
    onAmountChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onNoteChange: (String) -> Unit,
    onPersonalChange: (PersonalEntry) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val resources = LocalResources.current
    val title = stringResource(if (uiState.isEditing) R.string.payout_edit_title else R.string.payout_title)
    FormScaffold(title = title, onBack = onBack, modifier = modifier) {
        uiState.member?.let {
            val balance = memberChipLabel(it) + " " + balanceText(resources, uiState.info.balance)
            Text(
                if (uiState.isEditing) stringResource(R.string.payout_without_this, balance) else balance,
                style = MaterialTheme.typography.titleMedium
            )
        }
        AmountField(
            digits = uiState.amountText,
            onDigitsChange = onAmountChange,
            label = stringResource(R.string.payout_amount),
            modifier = Modifier.fillMaxWidth()
        )
        payoutWarning(resources, uiState)?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = FundMateTheme.colors.warningText)
        }
        if (uiState.member?.isMe == true) {
            val question = stringResource(R.string.payout_wallet)
            PersonalWalletPicker(question, uiState.wallets, uiState.personal, onPersonalChange)
        }
        ownMoneyText(resources, uiState)?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        OutlinedTextField(
            value = uiState.note,
            onValueChange = onNoteChange,
            label = { Text(stringResource(R.string.add_note)) },
            modifier = Modifier.fillMaxWidth()
        )
        DateButton(date = uiState.date, maxDate = uiState.maxDate, onDateChange = onDateChange)
        Button(onClick = onSave, enabled = uiState.canSave, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.add_save))
        }
    }
}

/** More than is theirs, or than the fund holds: worth a warning, not an error. */
internal fun payoutWarning(resources: Resources, uiState: PayoutUiState): String? {
    val member = uiState.member ?: return null
    val (balance, fund) = uiState.info
    val amount = uiState.amount
    val owes = if (amount > balance) {
        resources.getString(R.string.payout_over_balance, member.name, VndFormatter.format(amount - balance))
    } else {
        null
    }
    val short = if (amount > fund) resources.getString(R.string.payout_over_fund, VndFormatter.format(fund)) else null
    return listOfNotNull(owes, short).joinToString(" ").takeIf { amount > 0 && it.isNotEmpty() }
}

/** Why my personal ledger gets less than the whole amount; null when it gets all of it, or was not to get any. */
internal fun ownMoneyText(resources: Resources, uiState: PayoutUiState): String? {
    val wallet = uiState.wallet
    val own = uiState.ownMoney
    val amount = VndFormatter.format(uiState.amount)
    return when {
        wallet == null || own == 0L -> null

        own == uiState.amount -> resources.getString(R.string.payout_all_own_money, amount)

        else -> {
            val rest = VndFormatter.format(uiState.amount - own)
            resources.getString(R.string.payout_own_money, amount, VndFormatter.format(own), rest, wallet.name)
        }
    }
}
