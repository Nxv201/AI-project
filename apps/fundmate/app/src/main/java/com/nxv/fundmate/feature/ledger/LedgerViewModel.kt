package com.nxv.fundmate.feature.ledger

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.data.WalletRepository
import com.nxv.fundmate.core.domain.BudgetAlerts
import com.nxv.fundmate.core.model.BudgetOverview
import com.nxv.fundmate.core.model.BudgetPeriod
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Transfer
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletBalance
import com.nxv.fundmate.core.preferences.BudgetSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LedgerViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: LedgerRepository,
    private val walletRepository: WalletRepository,
    private val budgetSettings: BudgetSettings,
    private val budgetAlerts: BudgetAlerts,
    timeProvider: TimeProvider
) : ViewModel() {

    private val today: LocalDate = timeProvider.today()
    private val currentMonth: YearMonth = YearMonth.from(today)

    /** The month on screen, kept as "yyyy-MM" so it survives process death. */
    private val month = savedStateHandle.getStateFlow(KEY_MONTH, currentMonth.toString())

    /** The wallet the ledger is narrowed to; null shows every wallet. */
    private val walletFilter = savedStateHandle.getStateFlow<String?>(KEY_WALLET, null)

    val uiState: StateFlow<LedgerUiState> = combine(month.map(YearMonth::parse), walletFilter, ::Pair)
        .flatMapLatest { (month, filter) ->
            combine(
                repository.observeMonth(month),
                budgetCard(month, filter),
                walletRepository.observeBalances(),
                walletRepository.observeTransfers(month)
            ) { allItems, budget, wallets, allTransfers ->
                // A filter on a wallet that no longer exists shows everything.
                val walletId = filter?.takeIf { id -> wallets.any { it.wallet.id == id } }
                val items = if (walletId == null) allItems else allItems.filter { it.walletId == walletId }
                val transfers = if (walletId == null) {
                    allTransfers
                } else {
                    allTransfers.filter { it.fromWalletId == walletId || it.toWalletId == walletId }
                }
                val summary = MonthSummary.from(items)
                val names = wallets.associate { it.wallet.id to it.wallet.name }
                val onlyCash = wallets.singleOrNull()
                LedgerUiState.Success(
                    month = month,
                    summary = summary,
                    items = items,
                    canGoNext = month < currentMonth,
                    // Budgets cover every wallet, so they only make sense on the unfiltered ledger.
                    // A filter on a wallet shows that wallet's own limits.
                    budget = budget.takeIf { walletId == filter },
                    walletsTotal = WalletBalance.total(wallets),
                    transfers = transfers.map {
                        TransferRow(it, names[it.fromWalletId].orEmpty(), names[it.toWalletId].orEmpty())
                    },
                    walletFilter = walletId,
                    filterWallets = wallets.map { it.wallet }
                        .filter { !it.archived || it.id == walletId }
                        .takeIf { it.size > 1 }
                        .orEmpty(),
                    walletNames = if (wallets.size > 1) names else emptyMap(),
                    today = today,
                    showBalanceHint = onlyCash != null && onlyCash.wallet.needsBalanceCheck && allItems.isNotEmpty()
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LedgerUiState.Loading)

    /**
     * The budget card for the ledger month [month]. On this month it shows the budget month that today is in,
     * which differs from the calendar month when budget months start on a later day. [walletId] picks the limits
     * of one wallet and only its spending.
     */
    private fun budgetCard(month: YearMonth, walletId: String?) = budgetSettings.startDay.flatMapLatest { startDay ->
        val budgetMonth = if (month == currentMonth) BudgetPeriod.budgetMonthOf(today, startDay) else month
        val period = BudgetPeriod.month(budgetMonth, startDay)
        combine(
            repository.observeBudgets(budgetMonth, walletId, startDay),
            repository.observeBetween(period.start, period.end)
        ) { budgets, all ->
            val items = if (walletId == null) all else all.filter { it.walletId == walletId }
            BudgetOverview.of(budgets, MonthSummary.from(items), budgetMonth, today, startDay)
                .takeUnless { it.isEmpty }
        }
    }

    /** The last deleted entry, shown in an "Undo" snackbar until consumed. */
    private val _lastDeleted = MutableStateFlow<Transaction?>(null)
    val lastDeleted: StateFlow<Transaction?> = _lastDeleted.asStateFlow()

    /** The last deleted transfer, shown in an "Undo" snackbar until consumed. */
    private val _lastDeletedTransfer = MutableStateFlow<Transfer?>(null)
    val lastDeletedTransfer: StateFlow<Transfer?> = _lastDeletedTransfer.asStateFlow()

    fun onDeleteTransfer(transfer: Transfer) {
        viewModelScope.launch {
            walletRepository.deleteTransfer(transfer.id)
            _lastDeletedTransfer.value = transfer
        }
    }

    fun onUndoDeleteTransfer() {
        val transfer = _lastDeletedTransfer.value ?: return
        _lastDeletedTransfer.value = null
        viewModelScope.launch { walletRepository.restoreTransfer(transfer) }
    }

    fun onUndoTransferDismissed() {
        _lastDeletedTransfer.value = null
    }

    /** Narrows the ledger to one wallet, or shows every wallet for null. */
    fun onWalletFilter(walletId: String?) {
        savedStateHandle[KEY_WALLET] = walletId
    }

    fun onBalanceHintDismiss() {
        viewModelScope.launch { walletRepository.markBalanceChecked(Wallet.DEFAULT_ID) }
    }

    fun onPreviousMonth() = showMonth(YearMonth.parse(month.value).minusMonths(1))

    fun onNextMonth() = showMonth(YearMonth.parse(month.value).plusMonths(1))

    fun onDelete(transaction: Transaction) {
        if (transaction.isLinkedToGroup) return
        viewModelScope.launch {
            repository.delete(transaction.id)
            _lastDeleted.value = transaction
        }
    }

    /** The day the last copy went to, shown in a snackbar until consumed. */
    private val _copiedTo = MutableStateFlow<LocalDate?>(null)
    val copiedTo: StateFlow<LocalDate?> = _copiedTo.asStateFlow()

    /**
     * Adds a copy of [transaction] on [date] (not after today). A copy of an entry in an archived wallet goes to
     * the default wallet, since nothing new may be written to an archived one.
     */
    fun onCopy(transaction: Transaction, date: LocalDate) {
        if (!transaction.isEditable) return
        val day = minOf(date, today)
        viewModelScope.launch {
            val archived = walletRepository.observeBalances().first()
                .any { it.wallet.id == transaction.walletId && it.wallet.archived }
            val walletId = if (archived) walletRepository.defaultWalletId() else transaction.walletId
            val copy =
                NewTransaction(
                    transaction.type,
                    transaction.amount,
                    transaction.category,
                    transaction.note,
                    day,
                    walletId
                )
            if (copy.type == TransactionType.EXPENSE) {
                budgetAlerts.watch(day, walletId) { repository.add(copy) }
            } else {
                repository.add(copy)
            }
            _copiedTo.value = day
        }
    }

    fun onCopiedShown() {
        _copiedTo.value = null
    }

    fun onUndoDelete() {
        val transaction = _lastDeleted.value ?: return
        _lastDeleted.value = null
        viewModelScope.launch { repository.restore(transaction) }
    }

    fun onUndoDismissed() {
        _lastDeleted.value = null
    }

    private fun showMonth(target: YearMonth) {
        savedStateHandle[KEY_MONTH] = minOf(target, currentMonth).toString()
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val KEY_MONTH = "month"
        const val KEY_WALLET = "walletFilter"
    }
}
