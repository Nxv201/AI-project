package com.nxv.fundmate.feature.wallets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.AmountField
import com.nxv.fundmate.core.designsystem.DateButton
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletBalance
import com.nxv.fundmate.core.model.WalletRuleException.Reason
import com.nxv.fundmate.core.model.WalletType
import java.time.LocalDate

@Composable
fun WalletsRoute(onBack: () -> Unit, viewModel: WalletsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    WalletsScreen(uiState, onBack, viewModel)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WalletsScreen(uiState: WalletsUiState, onBack: () -> Unit, viewModel: WalletsViewModel) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.wallets_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.add_back))
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::onTransferClick, enabled = uiState.active.size >= 2) {
                        Icon(Icons.Outlined.SwapHoriz, stringResource(R.string.transfer_title))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::onAddClick) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.wallets_add))
            }
        }
    ) { padding ->
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
        } else {
            WalletList(uiState, viewModel::onSelect, Modifier.padding(padding))
        }
    }
    uiState.editor?.let { WalletDialog(it, viewModel) }
    uiState.adjusting?.let { AdjustDialog(it, uiState.adjust!!, viewModel) }
    uiState.transfer?.let { TransferDialog(it, uiState.active.map(WalletBalance::wallet), uiState.today, viewModel) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransferDialog(draft: TransferDraft, wallets: List<Wallet>, today: LocalDate, viewModel: WalletsViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::onTransferDismiss,
        title = { Text(stringResource(R.string.transfer_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WalletChoice(R.string.transfer_from, wallets, draft.fromWalletId, viewModel::onTransferFromChange)
                WalletChoice(R.string.transfer_to, wallets, draft.toWalletId, viewModel::onTransferToChange)
                if (draft.walletError) {
                    Text(stringResource(R.string.transfer_wallet_error), color = MaterialTheme.colorScheme.error)
                }
                AmountField(
                    digits = draft.amountDigits,
                    onDigitsChange = viewModel::onTransferAmountChange,
                    label = stringResource(R.string.add_amount),
                    errorText = if (draft.amountError) stringResource(R.string.add_amount_error) else null,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.note,
                    onValueChange = viewModel::onTransferNoteChange,
                    label = { Text(stringResource(R.string.add_note)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DateButton(date = draft.date, maxDate = today, onDateChange = viewModel::onTransferDateChange)
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::onTransferSave) { Text(stringResource(R.string.add_save)) }
        },
        dismissButton = {
            TextButton(onClick = viewModel::onTransferDismiss) { Text(stringResource(R.string.add_cancel)) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WalletChoice(label: Int, wallets: List<Wallet>, selectedId: String?, onSelect: (String) -> Unit) {
    Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        wallets.forEach { wallet ->
            FilterChip(
                selected = wallet.id == selectedId,
                onClick = { onSelect(wallet.id) },
                label = { Text(wallet.name) },
                leadingIcon = { Icon(wallet.type.icon, contentDescription = null) }
            )
        }
    }
}

@Composable
private fun WalletList(state: WalletsUiState, onSelect: (Wallet) -> Unit, modifier: Modifier) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
        item {
            Card(Modifier.fillMaxWidth().padding(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.wallets_total), style = MaterialTheme.typography.labelLarge)
                    MoneyText(state.total, style = MaterialTheme.typography.headlineMedium)
                }
            }
        }
        items(state.active, key = { it.wallet.id }) { WalletRow(it, state.today, onSelect) }
        if (state.archived.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.wallets_archived),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            items(state.archived, key = { it.wallet.id }) { WalletRow(it, state.today, onSelect) }
        }
    }
}

@Composable
private fun WalletRow(item: WalletBalance, today: LocalDate, onSelect: (Wallet) -> Unit) {
    val wallet = item.wallet
    ListItem(
        leadingContent = { Icon(wallet.type.icon, contentDescription = null) },
        headlineContent = { Text(wallet.name) },
        supportingContent = if (wallet.excludeFromTotal || wallet.creditCard != null) {
            {
                Column {
                    if (wallet.creditCard != null) CardSummary(item, today)
                    if (wallet.excludeFromTotal) Text(stringResource(R.string.wallets_excluded))
                }
            }
        } else {
            null
        },
        trailingContent = { MoneyText(item.balance) },
        modifier = Modifier
            .clickable(onClickLabel = stringResource(R.string.wallets_edit)) { onSelect(wallet) }
            .testTag(WalletsTestTags.wallet(wallet.id))
    )
    HorizontalDivider()
}

@Composable
private fun WalletDialog(editor: WalletEditor, viewModel: WalletsViewModel) {
    if (editor.confirmDelete) {
        AlertDialog(
            onDismissRequest = viewModel::onDismiss,
            title = { Text(stringResource(R.string.wallets_delete_title)) },
            text = { Text(stringResource(R.string.wallets_delete_text)) },
            confirmButton = {
                TextButton(onClick = viewModel::onDeleteConfirm) { Text(stringResource(R.string.group_delete)) }
            },
            dismissButton = { TextButton(onClick = viewModel::onDismiss) { Text(stringResource(R.string.add_cancel)) } }
        )
        return
    }
    AlertDialog(
        onDismissRequest = viewModel::onDismiss,
        title = { Text(stringResource(if (editor.isNew) R.string.wallets_add else R.string.wallets_edit)) },
        text = { WalletForm(editor, viewModel) },
        confirmButton = { TextButton(onClick = viewModel::onSave) { Text(stringResource(R.string.add_save)) } },
        dismissButton = { TextButton(onClick = viewModel::onDismiss) { Text(stringResource(R.string.add_cancel)) } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WalletForm(editor: WalletEditor, viewModel: WalletsViewModel) {
    Column(
        Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = editor.name,
            onValueChange = viewModel::onNameChange,
            label = { Text(stringResource(R.string.wallets_name)) },
            isError = editor.nameError,
            supportingText = if (editor.nameError) {
                { Text(stringResource(R.string.wallets_name_error)) }
            } else {
                null
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag(WalletsTestTags.NAME)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WalletType.entries.forEach { type ->
                FilterChip(
                    selected = editor.type == type,
                    onClick = { viewModel.onTypeChange(type) },
                    label = { Text(stringResource(type.label)) },
                    leadingIcon = { Icon(type.icon, contentDescription = null) }
                )
            }
        }
        if (editor.isCard) CardFields(editor, viewModel)
        AmountField(
            digits = editor.balanceDigits,
            onDigitsChange = viewModel::onBalanceChange,
            label = stringResource(balanceLabel(editor)),
            modifier = Modifier.fillMaxWidth()
        )
        SwitchRow(
            stringResource(if (editor.isCard) R.string.card_overpaid else R.string.wallets_negative),
            editor.negative,
            viewModel::onNegativeChange
        )
        SwitchRow(stringResource(R.string.wallets_exclude), editor.excludeFromTotal, viewModel::onExcludeChange)
        editor.error?.let {
            Text(stringResource(it.message), color = MaterialTheme.colorScheme.error)
        }
        if (!editor.isNew && !editor.archived) {
            TextButton(onClick = viewModel::onAdjustClick) { Text(stringResource(R.string.wallets_adjust)) }
            if (editor.isCard) {
                TextButton(onClick = viewModel::onPayCardClick) { Text(stringResource(R.string.card_pay)) }
            }
        }
        if (!editor.isNew) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = viewModel::onArchiveToggle) {
                    Text(stringResource(if (editor.archived) R.string.wallets_unarchive else R.string.wallets_archive))
                }
                TextButton(onClick = viewModel::onDeleteRequest) { Text(stringResource(R.string.wallets_delete)) }
            }
        }
    }
}

@Composable
private fun AdjustDialog(wallet: WalletBalance, draft: AdjustDraft, viewModel: WalletsViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::onAdjustDismiss,
        title = { Text(stringResource(R.string.wallets_adjust) + ": " + wallet.wallet.name) },
        text = {
            val isCard = wallet.wallet.creditCard != null
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (isCard) {
                        stringResource(R.string.card_adjust_now, VndFormatter.format(-wallet.balance))
                    } else {
                        stringResource(R.string.wallets_adjust_now, VndFormatter.format(wallet.balance))
                    }
                )
                AmountField(
                    digits = draft.balanceDigits,
                    onDigitsChange = viewModel::onAdjustBalanceChange,
                    label = stringResource(if (isCard) R.string.card_adjust_actual else R.string.wallets_adjust_actual),
                    modifier = Modifier.fillMaxWidth().testTag(WalletsTestTags.ADJUST)
                )
                SwitchRow(
                    stringResource(if (isCard) R.string.card_overpaid else R.string.wallets_negative),
                    draft.negative,
                    viewModel::onAdjustNegativeChange
                )
            }
        },
        confirmButton = { TextButton(onClick = viewModel::onAdjustSave) { Text(stringResource(R.string.add_save)) } },
        dismissButton = {
            TextButton(onClick = viewModel::onAdjustDismiss) { Text(stringResource(R.string.add_cancel)) }
        }
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private val WalletType.icon: ImageVector
    get() = when (this) {
        WalletType.CASH -> Icons.Outlined.Payments
        WalletType.BANK -> Icons.Outlined.AccountBalance
        WalletType.E_WALLET -> Icons.Outlined.PhoneAndroid
        WalletType.OTHER -> Icons.Outlined.AccountBalanceWallet
        WalletType.CREDIT_CARD -> Icons.Outlined.CreditCard
    }

private val WalletType.label: Int
    get() = when (this) {
        WalletType.CASH -> R.string.wallet_type_cash
        WalletType.BANK -> R.string.wallet_type_bank
        WalletType.E_WALLET -> R.string.wallet_type_e_wallet
        WalletType.OTHER -> R.string.wallet_type_other
        WalletType.CREDIT_CARD -> R.string.wallet_type_credit_card
    }

private val Reason.message: Int
    get() = when (this) {
        Reason.NAME_TAKEN -> R.string.wallets_error_name_taken
        Reason.LAST_WALLET -> R.string.wallets_error_last
        Reason.HAS_ENTRIES -> R.string.wallets_error_has_entries
    }

object WalletsTestTags {
    const val NAME = "wallet_name"
    const val ADJUST = "wallet_adjust"
    const val LIMIT = "wallet_card_limit"

    fun wallet(id: String) = "wallets_row_$id"
}
