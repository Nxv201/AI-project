package com.nxv.fundmate.feature.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.Transaction
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class LedgerViewModel @Inject constructor(private val repository: LedgerRepository, timeProvider: TimeProvider) :
    ViewModel() {

    private val month: YearMonth = YearMonth.from(timeProvider.today())

    val uiState: StateFlow<LedgerUiState> = repository.observeMonth(month)
        .map { items -> LedgerUiState.Success(month, MonthSummary.from(items), items) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LedgerUiState.Loading)

    /** The last deleted entry, shown in an "Undo" snackbar until consumed. */
    private val _lastDeleted = MutableStateFlow<Transaction?>(null)
    val lastDeleted: StateFlow<Transaction?> = _lastDeleted.asStateFlow()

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

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
