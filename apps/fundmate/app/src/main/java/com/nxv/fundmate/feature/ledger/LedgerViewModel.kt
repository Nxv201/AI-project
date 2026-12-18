package com.nxv.fundmate.feature.ledger

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.data.WalletRepository
import com.nxv.fundmate.core.model.BudgetStatus
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.WalletBalance
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LedgerViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: LedgerRepository,
    walletRepository: WalletRepository,
    timeProvider: TimeProvider
) : ViewModel() {

    private val currentMonth: YearMonth = YearMonth.from(timeProvider.today())

    /** The month on screen, kept as "yyyy-MM" so it survives process death. */
    private val month = savedStateHandle.getStateFlow(KEY_MONTH, currentMonth.toString())

    val uiState: StateFlow<LedgerUiState> = month
        .map(YearMonth::parse)
        .flatMapLatest { month ->
            combine(
                repository.observeMonth(month),
                repository.observeBudgets(),
                walletRepository.observeBalances()
            ) { items, budgets, wallets ->
                val summary = MonthSummary.from(items)
                LedgerUiState.Success(
                    month = month,
                    summary = summary,
                    items = items,
                    canGoNext = month < currentMonth,
                    budgets = BudgetStatus.of(budgets, summary),
                    walletsTotal = WalletBalance.total(wallets)
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LedgerUiState.Loading)

    /** The last deleted entry, shown in an "Undo" snackbar until consumed. */
    private val _lastDeleted = MutableStateFlow<Transaction?>(null)
    val lastDeleted: StateFlow<Transaction?> = _lastDeleted.asStateFlow()

    fun onPreviousMonth() = showMonth(YearMonth.parse(month.value).minusMonths(1))

    fun onNextMonth() = showMonth(YearMonth.parse(month.value).plusMonths(1))

    fun onDelete(transaction: Transaction) {
        if (transaction.isLinkedToGroup) return
        viewModelScope.launch {
            repository.delete(transaction.id)
            _lastDeleted.value = transaction
        }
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
    }
}
