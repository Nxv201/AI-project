package com.nxv.fundmate.feature.ledger

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.EmptyState
import com.nxv.fundmate.core.designsystem.FundMateTheme
import com.nxv.fundmate.core.designsystem.HeroBalanceCard
import com.nxv.fundmate.core.designsystem.RoundIconButton
import com.nxv.fundmate.core.designsystem.fundMateTopBarColors
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.CategoryIcon
import com.nxv.fundmate.core.model.DefaultCategory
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
    onAddOnDate: (LocalDate) -> Unit = { onAddClick() },
    onLoaded: () -> Unit = {},
    viewModel: LedgerViewModel = hiltViewModel(),
    backupViewModel: BackupViewModel = hiltViewModel(),
    balanceViewModel: BalanceVisibilityViewModel = hiltViewModel(),
    viewModeViewModel: LedgerViewModeViewModel = hiltViewModel()
) {
    val balanceHidden by balanceViewModel.balanceHidden.collectAsStateWithLifecycle()
    val viewMode by viewModeViewModel.viewMode.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val loaded = uiState is LedgerUiState.Success
    LaunchedEffect(loaded) { if (loaded) onLoaded() }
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
    val copiedTo by viewModel.copiedTo.collectAsStateWithLifecycle()
    val copiedMessage = copiedTo?.let { stringResource(R.string.ledger_copied, it.format(copiedDateFormatter)) }
    LaunchedEffect(copiedMessage) {
        if (copiedMessage == null) return@LaunchedEffect
        snackbarHostState.showSnackbar(copiedMessage, duration = SnackbarDuration.Short)
        viewModel.onCopiedShown()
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
        calendar = LedgerCalendarState(viewMode, viewModeViewModel::onChange, onAddOnDate),
        onEdit = { onEditClick(it.id) },
        onCopy = viewModel::onCopy,
        onPreviousMonth = viewModel::onPreviousMonth,
        onNextMonth = viewModel::onNextMonth,
        onBudgets = onBudgetsClick,
        onWallets = onWalletsClick,
        balance = BalanceCardState(balanceHidden, balanceViewModel::onToggle),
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
private val copiedDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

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
    walletActions: LedgerWalletActions = LedgerWalletActions(),
    balance: BalanceCardState = BalanceCardState(),
    onCopy: (Transaction, LocalDate) -> Unit = { _, _ -> },
    calendar: LedgerCalendarState = LedgerCalendarState()
) {
    var confirmImport by rememberSaveable { mutableStateOf(false) }
    val success = uiState as? LedgerUiState.Success
    // The day picked on the calendar; null until the person taps one, so the default follows the data.
    var pickedDay by rememberSaveable(success?.month) { mutableStateOf<Long?>(null) }
    val selectedDay = pickedDay?.let(LocalDate::ofEpochDay)
        ?: success?.let { defaultCalendarDay(it.month, it.items, it.today ?: LocalDate.now()) }
    Scaffold(
        modifier = modifier,
        topBar = {
            LedgerTopBar(
                success = success,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onBudgets = onBudgets,
                onExport = onExport,
                onImport = { confirmImport = true }
            )
        },
        floatingActionButton = { LedgerFab { calendar.add(selectedDay, onAddClick) } },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        when (uiState) {
            LedgerUiState.Loading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator()
            }

            is LedgerUiState.Success -> LedgerBody(
                state = uiState,
                calendar = calendar,
                selectedDay = selectedDay,
                onSelectDay = { pickedDay = it.toEpochDay() },
                rows = LedgerRowActions(onDelete, onEdit, onCopy),
                balance = balance,
                links = LedgerLinks(onWallets, onBudgets, onDeleteTransfer, walletActions),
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

/** "Xin chào" over the month in bold, with round white buttons for the previous/next month and the menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LedgerTopBar(
    success: LedgerUiState.Success?,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onBudgets: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    stringResource(R.string.ledger_greeting),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    if (success != null) {
                        stringResource(R.string.ledger_title, success.month.monthValue, success.month.year)
                    } else {
                        ""
                    },
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        colors = fundMateTopBarColors(),
        actions = {
            LedgerActions(
                success = success,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onBudgets = onBudgets,
                onExport = onExport,
                onImport = onImport
            )
        }
    )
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
    RoundIconButton(onClick = onPreviousMonth, enabled = success != null) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.ledger_previous))
    }
    RoundIconButton(onClick = onNextMonth, enabled = success?.canGoNext == true) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.ledger_next))
    }
    Box {
        RoundIconButton(onClick = { menuOpen = true }) {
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

/** Where the list's cards lead: wallets, budgets, deleting a transfer, and the wallet filter and hint. */
private data class LedgerLinks(
    val onWallets: () -> Unit,
    val onBudgets: () -> Unit,
    val onDeleteTransfer: (Transfer) -> Unit,
    val walletActions: LedgerWalletActions
)

/** The "Danh sách | Lịch" switch over the list or the calendar. */
@Composable
private fun LedgerBody(
    state: LedgerUiState.Success,
    calendar: LedgerCalendarState,
    selectedDay: LocalDate?,
    onSelectDay: (LocalDate) -> Unit,
    rows: LedgerRowActions,
    balance: BalanceCardState,
    links: LedgerLinks,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        LedgerViewSwitch(
            mode = calendar.mode,
            onChange = calendar.onModeChange,
            modifier = Modifier.padding(start = ScreenMargin, end = ScreenMargin, top = SwitchTopGap)
        )
        if (calendar.mode == LedgerViewMode.CALENDAR && selectedDay != null) {
            LedgerCalendarContent(state, selectedDay, onSelectDay, rows, links.walletActions)
        } else {
            LedgerContent(
                state = state,
                balance = balance,
                rows = rows,
                onWallets = links.onWallets,
                onBudgets = links.onBudgets,
                onDeleteTransfer = links.onDeleteTransfer,
                walletActions = links.walletActions
            )
        }
    }
}

/** "+" at the bottom right. */
@Composable
private fun LedgerFab(onClick: () -> Unit) {
    FloatingActionButton(
        onClick = onClick,
        shape = RoundedCornerShape(LedgerFabCorner),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.size(LedgerFabSize)
    ) {
        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.ledger_add))
    }
}

@Composable
private fun LedgerContent(
    state: LedgerUiState.Success,
    balance: BalanceCardState,
    rows: LedgerRowActions,
    onWallets: () -> Unit,
    onBudgets: () -> Unit,
    onDeleteTransfer: (Transfer) -> Unit,
    walletActions: LedgerWalletActions,
    modifier: Modifier = Modifier
) {
    val days = remember(state.items) { groupByDay(state.items) }
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag(LedgerTestTags.LIST),
        contentPadding = PaddingValues(start = ScreenMargin, end = ScreenMargin, top = SectionGap, bottom = 88.dp)
    ) {
        item(key = "hero") { LedgerHero(state, balance, onWallets) }
        if (state.showBalanceHint) {
            item(key = "hint") { BalanceHintCard(walletActions.onAdjustCash, walletActions.onDismissHint) }
        }
        if (state.filterWallets.isNotEmpty()) {
            item(key = "filter") { WalletFilterRow(state.filterWallets, state.walletFilter, walletActions.onFilter) }
        }
        if (state.summary.expenseByCategory.isNotEmpty()) {
            item(key = "categories") {
                CategoryTotalsCard(state.summary.expenseByCategory, Modifier.padding(bottom = SectionGap))
            }
        }
        if (state.budget != null) {
            item(key = "budgets") { BudgetsCard(state.budget, onBudgets, Modifier.padding(bottom = SectionGap)) }
        }
        transactionSection(state, days, rows.onDelete, rows.onEdit, rows.onCopy)
        transferSection(state.transfers, onDeleteTransfer)
    }
}

/**
 * List or calendar, how to switch, and what "+" does on the calendar: [onAddOnDate] opens the add form on the
 * selected day; null keeps "+" on today.
 */
data class LedgerCalendarState(
    val mode: LedgerViewMode = LedgerViewMode.LIST,
    val onModeChange: (LedgerViewMode) -> Unit = {},
    val onAddOnDate: ((LocalDate) -> Unit)? = null
) {
    /** "+": on the calendar, the add form opens on [selectedDay]; otherwise [onAddClick] (today). */
    fun add(selectedDay: LocalDate?, onAddClick: () -> Unit) {
        if (mode == LedgerViewMode.CALENDAR && selectedDay != null && onAddOnDate != null) {
            onAddOnDate(selectedDay)
        } else {
            onAddClick()
        }
    }
}

/** The balance card's "eye" state, hoisted out of the screen so it can be stored or faked in tests. */
data class BalanceCardState(val hidden: Boolean = false, val onToggle: () -> Unit = {})

private val ScreenMargin = 16.dp
private val SwitchTopGap = 8.dp
private val LedgerFabSize = 60.dp
private val LedgerFabCorner = 20.dp

object LedgerTestTags {
    const val LIST = "ledger_list"
    const val EMPTY = "ledger_empty"
    const val CATEGORY_NAME = "category_name"
    const val CATEGORY_DELETE = "category_delete"
    const val CATEGORY_TOTAL = "category_total"
    const val BUDGET = "budget"
    const val WALLETS_TOTAL = "wallets_total"
    const val TRANSFER = "transfer"
    const val WALLET_FILTER = "wallet_filter"
    const val BALANCE_HINT = "balance_hint"
    const val ACTIONS = "ledger_actions"
    const val VIEW_LIST = "ledger_view_list"
    const val VIEW_CALENDAR = "ledger_view_calendar"
    const val CALENDAR = "ledger_calendar"
    const val CALENDAR_EMPTY_DAY = "ledger_calendar_empty_day"

    fun calendarDay(date: LocalDate) = "calendar_day_$date"

    fun wallet(id: String) = "wallet_$id"

    fun row(id: String) = "ledger_row_$id"

    fun categoryIcon(icon: CategoryIcon) = "category_icon_${icon.name}"
}

private val SampleDate: LocalDate = LocalDate.of(2026, 12, 17)
private val SampleItems = listOf(
    Transaction("1", TransactionType.EXPENSE, 50_000, Category.FOOD, "Phở", SampleDate, 2),
    Transaction("3", TransactionType.EXPENSE, 120_000, Category.of(DefaultCategory.TRANSPORT), "", SampleDate, 1),
    Transaction("2", TransactionType.INCOME, 15_000_000, Category.SALARY, "", SampleDate.minusDays(7), 1)
)
private const val SAMPLE_WALLETS_TOTAL = 12_500_000L

@Composable
private fun LedgerScreenSamples(darkTheme: Boolean) {
    val today = SampleDate
    val items = SampleItems
    FundMateTheme(darkTheme = darkTheme, dynamicColor = false) {
        LedgerScreen(
            uiState = LedgerUiState.Success(
                month = YearMonth.from(today),
                summary = MonthSummary.from(items),
                items = items,
                walletsTotal = SAMPLE_WALLETS_TOTAL
            ),
            onAddClick = {},
            onDelete = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LedgerScreenLightPreview() = LedgerScreenSamples(darkTheme = false)

@Preview(showBackground = true, backgroundColor = 0xFF0F1412)
@Composable
private fun LedgerScreenDarkPreview() = LedgerScreenSamples(darkTheme = true)
