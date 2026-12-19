package com.nxv.fundmate.feature.ledger

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.nxv.fundmate.core.designsystem.CategoryAvatar
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.MoneyText
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.model.BudgetLevel
import com.nxv.fundmate.core.model.BudgetStatus
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Transfer
import com.nxv.fundmate.feature.backup.BackupMessage
import com.nxv.fundmate.feature.backup.BackupViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun LedgerRoute(
    onAddClick: () -> Unit,
    onEditClick: (String) -> Unit,
    onBudgetsClick: () -> Unit,
    onWalletsClick: () -> Unit,
    onAdjustCashClick: () -> Unit = onWalletsClick,
    viewModel: LedgerViewModel = hiltViewModel(),
    backupViewModel: BackupViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lastDeleted by viewModel.lastDeleted.collectAsStateWithLifecycle()
    val lastDeletedTransfer by viewModel.lastDeletedTransfer.collectAsStateWithLifecycle()
    val transferDeletedMessage = stringResource(R.string.ledger_transfer_deleted)
    val backupMessage by backupViewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val deletedMessage = stringResource(R.string.ledger_deleted)
    val undoLabel = stringResource(R.string.ledger_undo)
    val backupText = backupMessage?.let { stringResource(it.textRes) }

    LaunchedEffect(lastDeleted) {
        if (lastDeleted == null) return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(deletedMessage, undoLabel, duration = SnackbarDuration.Short)
        if (result == SnackbarResult.ActionPerformed) viewModel.onUndoDelete() else viewModel.onUndoDismissed()
    }
    LaunchedEffect(lastDeletedTransfer) {
        if (lastDeletedTransfer == null) return@LaunchedEffect
        val result =
            snackbarHostState.showSnackbar(transferDeletedMessage, undoLabel, duration = SnackbarDuration.Short)
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.onUndoDeleteTransfer()
        } else {
            viewModel.onUndoTransferDismissed()
        }
    }
    LaunchedEffect(backupText) {
        if (backupText == null) return@LaunchedEffect
        snackbarHostState.showSnackbar(backupText, duration = SnackbarDuration.Long)
        backupViewModel.onMessageShown()
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME)) {
        if (it != null) backupViewModel.export(it)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) backupViewModel.import(it)
    }

    LedgerScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAddClick = onAddClick,
        onDelete = viewModel::onDelete,
        onEdit = { onEditClick(it.id) },
        onPreviousMonth = viewModel::onPreviousMonth,
        onNextMonth = viewModel::onNextMonth,
        onBudgets = onBudgetsClick,
        onWallets = onWalletsClick,
        onDeleteTransfer = viewModel::onDeleteTransfer,
        walletActions = LedgerWalletActions(
            onFilter = viewModel::onWalletFilter,
            onAdjustCash = onAdjustCashClick,
            onDismissHint = viewModel::onBalanceHintDismiss
        ),
        onExport = { exportLauncher.launch(backupViewModel.fileName()) },
        // Some file managers label .json files as text or octet-stream.
        onImport = { importLauncher.launch(arrayOf(BACKUP_MIME, "text/plain", "application/octet-stream")) }
    )
}

private const val BACKUP_MIME = "application/json"

/** Ledger callbacks about wallets: the filter chips and the one-time "check your cash" hint. */
data class LedgerWalletActions(
    val onFilter: (String?) -> Unit = {},
    val onAdjustCash: () -> Unit = {},
    val onDismissHint: () -> Unit = {}
)

private val BackupMessage.textRes: Int
    get() = when (this) {
        BackupMessage.EXPORTED -> R.string.backup_exported
        BackupMessage.EXPORT_FAILED -> R.string.backup_export_failed
        BackupMessage.IMPORTED -> R.string.backup_imported
        BackupMessage.IMPORT_FAILED -> R.string.backup_import_failed
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerScreen(
    uiState: LedgerUiState,
    onAddClick: () -> Unit,
    onDelete: (Transaction) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onEdit: (Transaction) -> Unit = {},
    onPreviousMonth: () -> Unit = {},
    onNextMonth: () -> Unit = {},
    onExport: () -> Unit = {},
    onImport: () -> Unit = {},
    onBudgets: () -> Unit = {},
    onWallets: () -> Unit = {},
    onDeleteTransfer: (Transfer) -> Unit = {},
    walletActions: LedgerWalletActions = LedgerWalletActions()
) {
    var confirmImport by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        modifier = modifier,
        topBar = {
            val success = uiState as? LedgerUiState.Success
            TopAppBar(
                title = {
                    Text(
                        if (success != null) {
                            stringResource(R.string.ledger_title, success.month.monthValue, success.month.year)
                        } else {
                            ""
                        }
                    )
                },
                actions = {
                    LedgerActions(
                        success = success,
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                        onBudgets = onBudgets,
                        onExport = onExport,
                        onImport = { confirmImport = true }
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

            is LedgerUiState.Success -> LedgerContent(
                state = uiState,
                onDelete = onDelete,
                onEdit = onEdit,
                onWallets = onWallets,
                onDeleteTransfer = onDeleteTransfer,
                walletActions = walletActions,
                modifier = Modifier.padding(padding)
            )
        }
    }

    if (confirmImport) {
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text(stringResource(R.string.backup_import_title)) },
            text = { Text(stringResource(R.string.backup_import_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmImport = false
                    onImport()
                }) { Text(stringResource(R.string.backup_import_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmImport = false }) { Text(stringResource(R.string.add_cancel)) }
            }
        )
    }
}

@Composable
private fun LedgerActions(
    success: LedgerUiState.Success?,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onBudgets: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    IconButton(onClick = onPreviousMonth, enabled = success != null) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.ledger_previous))
    }
    IconButton(onClick = onNextMonth, enabled = success?.canGoNext == true) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.ledger_next))
    }
    Box {
        IconButton(onClick = { menuOpen = true }) {
            Icon(Icons.Filled.MoreVert, stringResource(R.string.ledger_more))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            listOf(
                R.string.budget_title to onBudgets,
                R.string.backup_export to onExport,
                R.string.backup_import to onImport
            ).forEach { (label, action) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = {
                        menuOpen = false
                        action()
                    }
                )
            }
        }
    }
}

@Composable
private fun LedgerContent(
    state: LedgerUiState.Success,
    onDelete: (Transaction) -> Unit,
    onEdit: (Transaction) -> Unit,
    onWallets: () -> Unit,
    onDeleteTransfer: (Transfer) -> Unit,
    walletActions: LedgerWalletActions,
    modifier: Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag(LedgerTestTags.LIST),
        contentPadding = PaddingValues(bottom = 88.dp)
    ) {
        item { WalletsTotalRow(state.walletsTotal, onWallets) }
        if (state.showBalanceHint) {
            item { BalanceHintCard(walletActions.onAdjustCash, walletActions.onDismissHint) }
        }
        if (state.filterWallets.isNotEmpty()) {
            item { WalletFilterRow(state.filterWallets, state.walletFilter, walletActions.onFilter) }
        }
        item { SummaryCard(state.summary) }
        if (state.budgets.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.budget_section)) }
            items(state.budgets, key = { "budget-${it.budget.category.id}" }) { BudgetRow(it) }
            item { HorizontalDivider() }
        }
        if (state.summary.expenseByCategory.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.ledger_by_category)) }
            items(state.summary.expenseByCategory, key = { "total-${it.category.id}" }) { total ->
                ListItem(
                    headlineContent = { Text(categoryLabel(total.category)) },
                    leadingContent = { CategoryAvatar(total.category) },
                    trailingContent = { MoneyText(-total.amount) },
                    modifier = Modifier.testTag(LedgerTestTags.CATEGORY_TOTAL)
                )
            }
            item { HorizontalDivider() }
        }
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
            TransactionRow(transaction, state.walletNames[transaction.walletId], onDelete, onEdit)
            HorizontalDivider()
        }
        if (state.transfers.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.ledger_transfers)) }
            items(state.transfers, key = { "transfer-${it.transfer.id}" }) { row ->
                TransferRowItem(row, onDeleteTransfer)
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
    )
}

/** "Ăn uống  800.000đ / 1.000.000đ", a progress bar and, when needed, "gần vượt" or "vượt ngân sách X". */
@Composable
private fun BudgetRow(status: BudgetStatus) {
    val warning = when (status.level) {
        BudgetLevel.OK -> null
        BudgetLevel.NEAR -> stringResource(R.string.budget_near)
        BudgetLevel.OVER -> stringResource(R.string.budget_over, VndFormatter.format(status.overBy))
    }
    val color = if (status.level == BudgetLevel.OK) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.error
    }
    ListItem(
        headlineContent = { Text(categoryLabel(status.budget.category)) },
        leadingContent = { CategoryAvatar(status.budget.category) },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(
                    progress = { status.progress },
                    color = color,
                    modifier = Modifier.fillMaxWidth()
                )
                if (warning != null) Text(warning, color = color, style = MaterialTheme.typography.labelMedium)
            }
        },
        trailingContent = {
            Text(
                stringResource(
                    R.string.budget_spent_of,
                    VndFormatter.format(status.spent),
                    VndFormatter.format(status.budget.amount)
                ),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        modifier = Modifier.testTag(LedgerTestTags.BUDGET)
    )
}

/** "Tổng các ví 12.500.000đ  >": opens the wallets screen. */
@Composable
private fun WalletsTotalRow(total: Long, onWallets: () -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.wallets_total)) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MoneyText(total, style = MaterialTheme.typography.titleMedium)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        },
        modifier = Modifier
            .clickable(onClickLabel = stringResource(R.string.wallets_open), onClick = onWallets)
            .testTag(LedgerTestTags.WALLETS_TOTAL)
    )
}

@Composable
private fun SummaryCard(summary: MonthSummary) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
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
private fun TransactionRow(
    transaction: Transaction,
    walletName: String?,
    onDelete: (Transaction) -> Unit,
    onEdit: (Transaction) -> Unit
) {
    val signed = if (transaction.type == TransactionType.EXPENSE) -transaction.amount else transaction.amount
    val categoryLabel = categoryLabel(transaction.category)
    ListItem(
        headlineContent = { Text(categoryLabel) },
        leadingContent = { CategoryAvatar(transaction.category) },
        supportingContent = {
            val linked = if (transaction.isLinkedToGroup) " · " + stringResource(R.string.ledger_linked) else ""
            Text(
                listOfNotNull(transaction.date.format(dayFormatter), walletName, transaction.note)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ") + linked
            )
        },
        modifier = if (!transaction.isEditable) {
            Modifier
        } else {
            Modifier.clickable(onClickLabel = stringResource(R.string.edit_title)) { onEdit(transaction) }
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
    const val CATEGORY_NAME = "category_name"
    const val CATEGORY_TOTAL = "category_total"
    const val BUDGET = "budget"
    const val WALLETS_TOTAL = "wallets_total"
    const val TRANSFER = "transfer"
    const val WALLET_FILTER = "wallet_filter"
    const val BALANCE_HINT = "balance_hint"

    fun wallet(id: String) = "wallet_$id"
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
