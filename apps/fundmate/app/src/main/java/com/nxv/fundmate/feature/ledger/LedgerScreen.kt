package com.nxv.fundmate.feature.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun LedgerRoute(onAddClick: () -> Unit, viewModel: LedgerViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lastDeleted by viewModel.lastDeleted.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val deletedMessage = stringResource(R.string.ledger_deleted)
    val undoLabel = stringResource(R.string.ledger_undo)

    LaunchedEffect(lastDeleted) {
        if (lastDeleted == null) return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(deletedMessage, undoLabel, duration = SnackbarDuration.Short)
        if (result == SnackbarResult.ActionPerformed) viewModel.onUndoDelete() else viewModel.onUndoDismissed()
    }

    LedgerScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAddClick = onAddClick,
        onDelete = viewModel::onDelete
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerScreen(
    uiState: LedgerUiState,
    onAddClick: () -> Unit,
    onDelete: (Transaction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            val month = (uiState as? LedgerUiState.Success)?.month
            TopAppBar(
                title = {
                    Text(
                        if (month != null) {
                            stringResource(R.string.ledger_title, month.monthValue, month.year)
                        } else {
                            ""
                        }
                    )
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.ledger_add))
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        when (uiState) {
            LedgerUiState.Loading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator()
            }

            is LedgerUiState.Success -> LedgerContent(uiState, onDelete, Modifier.padding(padding))
        }
    }
}

@Composable
private fun LedgerContent(state: LedgerUiState.Success, onDelete: (Transaction) -> Unit, modifier: Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag(LedgerTestTags.LIST),
        contentPadding = PaddingValues(bottom = 88.dp)
    ) {
        item { SummaryCard(state.summary) }
        if (state.items.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.ledger_empty),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth().padding(32.dp).testTag(LedgerTestTags.EMPTY)
                )
            }
        }
        items(state.items, key = { it.id }) { transaction ->
            TransactionRow(transaction, onDelete)
            HorizontalDivider()
        }
    }
}

@Composable
private fun SummaryCard(summary: MonthSummary) {
    Card(Modifier.fillMaxWidth().padding(16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.ledger_balance), style = MaterialTheme.typography.labelLarge)
            MoneyText(summary.balance, style = MaterialTheme.typography.headlineMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column {
                    Text(stringResource(R.string.ledger_income), style = MaterialTheme.typography.labelMedium)
                    MoneyText(summary.income)
                }
                Column {
                    Text(stringResource(R.string.ledger_expense), style = MaterialTheme.typography.labelMedium)
                    MoneyText(-summary.expense)
                }
            }
        }
    }
}

private val dayFormatter = DateTimeFormatter.ofPattern("dd/MM")

@Composable
private fun TransactionRow(transaction: Transaction, onDelete: (Transaction) -> Unit) {
    val signed = if (transaction.type == TransactionType.EXPENSE) -transaction.amount else transaction.amount
    val categoryLabel = stringResource(transaction.category.labelRes)
    ListItem(
        headlineContent = { Text(categoryLabel) },
        supportingContent = {
            val linked = if (transaction.isLinkedToGroup) " · " + stringResource(R.string.ledger_linked) else ""
            Text(
                listOf(transaction.date.format(dayFormatter), transaction.note).filter { it.isNotBlank() }
                    .joinToString(" · ") + linked
            )
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MoneyText(signed)
                if (!transaction.isLinkedToGroup) {
                    IconButton(onClick = { onDelete(transaction) }) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.ledger_delete) + " " + categoryLabel
                        )
                    }
                }
            }
        }
    )
}

object LedgerTestTags {
    const val LIST = "ledger_list"
    const val EMPTY = "ledger_empty"
}

@Preview(showBackground = true)
@Composable
private fun LedgerScreenPreview() {
    val today = LocalDate.of(2026, 12, 17)
    val items = listOf(
        Transaction("1", TransactionType.EXPENSE, 50_000, Category.FOOD, "Phở", today, 2),
        Transaction("2", TransactionType.INCOME, 15_000_000, Category.SALARY, "", today.minusDays(7), 1)
    )
    FundMateTheme(dynamicColor = false) {
        LedgerScreen(
            uiState = LedgerUiState.Success(YearMonth.from(today), MonthSummary.from(items), items),
            onAddClick = {},
            onDelete = {}
        )
    }
}
