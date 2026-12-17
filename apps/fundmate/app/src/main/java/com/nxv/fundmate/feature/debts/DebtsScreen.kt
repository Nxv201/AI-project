package com.nxv.fundmate.feature.debts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.AmountField
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.model.Debt
import com.nxv.fundmate.core.model.DebtDirection
import com.nxv.fundmate.core.model.MyGroupBalance

@Composable
fun DebtsRoute(onAddClick: () -> Unit, viewModel: DebtsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DebtsScreen(
        uiState = uiState,
        onAddClick = onAddClick,
        onSelect = viewModel::onSelect,
        actions = DebtDialogActions(
            onPaymentChange = viewModel::onPaymentChange,
            onRecordPayment = viewModel::onRecordPayment,
            onDeleteRequest = viewModel::onDeleteRequest,
            onDeleteConfirm = viewModel::onDeleteConfirm,
            onDismiss = viewModel::onDismiss
        )
    )
}

/** Callbacks of the repay/delete dialog. */
data class DebtDialogActions(
    val onPaymentChange: (String) -> Unit = {},
    val onRecordPayment: () -> Unit = {},
    val onDeleteRequest: () -> Unit = {},
    val onDeleteConfirm: () -> Unit = {},
    val onDismiss: () -> Unit = {}
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtsScreen(
    uiState: DebtsUiState,
    onAddClick: () -> Unit,
    onSelect: (Debt) -> Unit,
    modifier: Modifier = Modifier,
    actions: DebtDialogActions = DebtDialogActions()
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.debts_title)) }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.debts_add))
            }
        }
    ) { padding ->
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
        } else {
            DebtsContent(uiState, onSelect, Modifier.padding(padding))
        }
    }

    val selected = uiState.selected
    if (selected != null) DebtDialog(selected, uiState, actions)
}

@Composable
private fun DebtsContent(state: DebtsUiState, onSelect: (Debt) -> Unit, modifier: Modifier) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
        item { TotalsCard(state) }
        val empty = state.open.isEmpty() && state.groups.isEmpty() && state.settled.isEmpty()
        if (empty) {
            item {
                Text(
                    stringResource(R.string.debts_empty),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth().padding(32.dp).testTag(DebtsTestTags.EMPTY)
                )
            }
        }
        debtSection(R.string.debts_open, state.open, onSelect)
        if (state.groups.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.debts_groups)) }
            items(state.groups, key = { "group-${it.group.id}" }) { GroupRow(it) }
        }
        debtSection(R.string.debts_settled, state.settled, onSelect)
    }
}

private fun LazyListScope.debtSection(title: Int, debts: List<Debt>, onSelect: (Debt) -> Unit) {
    if (debts.isEmpty()) return
    item { SectionTitle(stringResource(title)) }
    items(debts, key = { it.id }) { debt ->
        DebtRow(debt, onSelect)
        HorizontalDivider()
    }
}

@Composable
private fun TotalsCard(state: DebtsUiState) {
    Card(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column {
                Text(stringResource(R.string.debts_owed_to_me), style = MaterialTheme.typography.labelMedium)
                MoneyText(state.totals.owedToMe, modifier = Modifier.testTag(DebtsTestTags.OWED_TO_ME))
            }
            Column {
                Text(stringResource(R.string.debts_i_owe), style = MaterialTheme.typography.labelMedium)
                MoneyText(-state.totals.iOwe, modifier = Modifier.testTag(DebtsTestTags.I_OWE))
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
    )
}

@Composable
private fun DebtRow(debt: Debt, onSelect: (Debt) -> Unit) {
    val headline = stringResource(
        if (debt.direction == DebtDirection.LENT) R.string.debts_they_owe_me else R.string.debts_i_owe_them,
        debt.person
    )
    val progress = stringResource(
        R.string.debts_paid_of,
        VndFormatter.format(debt.paid),
        VndFormatter.format(debt.amount)
    )
    ListItem(
        headlineContent = { Text(headline) },
        supportingContent = { Text(listOf(progress, debt.note).filter { it.isNotBlank() }.joinToString(" · ")) },
        trailingContent = {
            if (debt.isSettled) {
                Text(stringResource(R.string.debts_done), style = MaterialTheme.typography.labelLarge)
            } else {
                MoneyText(if (debt.direction == DebtDirection.LENT) debt.remaining else -debt.remaining)
            }
        },
        modifier = Modifier.clickable(onClickLabel = stringResource(R.string.debts_open_dialog)) { onSelect(debt) }
    )
}

@Composable
private fun GroupRow(balance: MyGroupBalance) {
    ListItem(
        headlineContent = {
            Text(
                stringResource(
                    if (balance.balance < 0) R.string.debts_i_owe_group else R.string.debts_group_holds,
                    balance.group.name
                )
            )
        },
        trailingContent = { MoneyText(balance.balance) }
    )
}

@Composable
private fun DebtDialog(debt: Debt, state: DebtsUiState, actions: DebtDialogActions) {
    if (state.confirmDelete) {
        AlertDialog(
            onDismissRequest = actions.onDismiss,
            title = { Text(stringResource(R.string.debts_delete_title)) },
            text = { Text(stringResource(R.string.debts_delete_text)) },
            confirmButton = {
                TextButton(onClick = actions.onDeleteConfirm) { Text(stringResource(R.string.group_delete)) }
            },
            dismissButton = { TextButton(onClick = actions.onDismiss) { Text(stringResource(R.string.add_cancel)) } }
        )
        return
    }
    AlertDialog(
        onDismissRequest = actions.onDismiss,
        title = { Text(debt.person) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.debts_remaining, VndFormatter.format(debt.remaining.coerceAtLeast(0))))
                if (!debt.isSettled) {
                    AmountField(
                        digits = state.paymentText,
                        onDigitsChange = actions.onPaymentChange,
                        label = stringResource(R.string.debts_payment),
                        errorText = if (state.showPaymentError) stringResource(R.string.debts_payment_error) else null,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                TextButton(onClick = actions.onDeleteRequest) { Text(stringResource(R.string.debts_delete)) }
            }
        },
        confirmButton = {
            if (!debt.isSettled) {
                TextButton(onClick = actions.onRecordPayment) { Text(stringResource(R.string.debts_record_payment)) }
            }
        },
        dismissButton = { TextButton(onClick = actions.onDismiss) { Text(stringResource(R.string.add_cancel)) } }
    )
}

object DebtsTestTags {
    const val EMPTY = "debts_empty"
    const val OWED_TO_ME = "debts_owed_to_me"
    const val I_OWE = "debts_i_owe"
}
