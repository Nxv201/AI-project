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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.AmountField
import com.nxv.fundmate.core.designsystem.EmptyState
import com.nxv.fundmate.core.designsystem.FabCorner
import com.nxv.fundmate.core.designsystem.GroupedCard
import com.nxv.fundmate.core.designsystem.InitialAvatar
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.SectionHeader
import com.nxv.fundmate.core.designsystem.TABULAR_NUMBERS
import com.nxv.fundmate.core.designsystem.TopLevelTitle
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.designsystem.fundMateTopBarColors
import com.nxv.fundmate.core.model.Debt
import com.nxv.fundmate.core.model.DebtDirection
import com.nxv.fundmate.core.model.MyGroupBalance
import kotlin.math.abs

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
        topBar = {
            TopAppBar(title = { TopLevelTitle(stringResource(R.string.debts_title)) }, colors = fundMateTopBarColors())
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick, shape = RoundedCornerShape(FabCorner)) {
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
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { TotalsCards(state) }
        val empty = state.open.isEmpty() && state.groups.isEmpty() && state.settled.isEmpty()
        if (empty) {
            item {
                EmptyState(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = stringResource(R.string.debts_empty_title),
                    message = stringResource(R.string.debts_empty_message),
                    modifier = Modifier.testTag(DebtsTestTags.EMPTY)
                )
            }
        }
        // Money owed to me and money I owe get their own sections, in the same order as the two total cards.
        val (lent, borrowed) = state.open.partition { it.direction == DebtDirection.LENT }
        debtSection(R.string.debts_open_lent, lent, onSelect)
        debtSection(R.string.debts_open, borrowed, onSelect)
        if (state.groups.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.debts_groups)) }
            item {
                GroupedCard {
                    state.groups.forEach { key(it.group.id) { GroupRow(it) } }
                }
            }
        }
        debtSection(R.string.debts_settled, state.settled, onSelect)
    }
}

private fun LazyListScope.debtSection(title: Int, debts: List<Debt>, onSelect: (Debt) -> Unit) {
    if (debts.isEmpty()) return
    item { SectionHeader(stringResource(title)) }
    item {
        GroupedCard {
            debts.forEach { debt -> key(debt.id) { DebtRow(debt, onSelect) } }
        }
    }
}

@Composable
private fun TotalsCards(state: DebtsUiState) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TotalCard(
            label = R.string.debts_lending,
            amount = state.totals.owedToMe,
            tag = DebtsTestTags.OWED_TO_ME,
            modifier = Modifier.weight(1f)
        )
        TotalCard(
            label = R.string.debts_borrowing,
            amount = -state.totals.iOwe,
            tag = DebtsTestTags.I_OWE,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TotalCard(label: Int, amount: Long, tag: String, modifier: Modifier) {
    GroupedCard(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // Two cards share the width, so from one million the big figure is written short ("6,46 tr", "1,5 tỷ")
            // and the exact amount goes on a small line under it. A full "−6.455.555đ" no longer fits on one line.
            val short = abs(amount) >= SHORT_FROM
            MoneyText(
                amount,
                style = MaterialTheme.typography.titleLarge,
                showArrow = true,
                short = short,
                modifier = Modifier.testTag(tag)
            )
            if (short) {
                Text(
                    VndFormatter.format(abs(amount)),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = TABULAR_NUMBERS),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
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
    Row(
        Modifier.fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.debts_open_dialog)) { onSelect(debt) }
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InitialAvatar(debt.person)
        Column(Modifier.weight(1f)) {
            Text(headline, style = MaterialTheme.typography.bodyLarge)
            Text(
                listOf(progress, debt.note).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (debt.isSettled) {
            Text(stringResource(R.string.debts_done), style = MaterialTheme.typography.labelLarge)
        } else {
            MoneyText(if (debt.direction == DebtDirection.LENT) debt.remaining else -debt.remaining)
        }
    }
}

@Composable
private fun GroupRow(balance: MyGroupBalance) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InitialAvatar(balance.group.name)
        Text(
            stringResource(
                if (balance.balance < 0) R.string.debts_i_owe_group else R.string.debts_group_holds,
                balance.group.name
            ),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge
        )
        MoneyText(balance.balance)
    }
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

private const val SHORT_FROM = 1_000_000L

object DebtsTestTags {
    const val EMPTY = "debts_empty"
    const val OWED_TO_ME = "debts_owed_to_me"
    const val I_OWE = "debts_i_owe"
}
