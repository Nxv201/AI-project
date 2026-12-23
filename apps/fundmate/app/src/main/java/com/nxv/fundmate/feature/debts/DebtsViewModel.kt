package com.nxv.fundmate.feature.debts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.DebtRepository
import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.domain.MyGroupBalances
import com.nxv.fundmate.core.model.Debt
import com.nxv.fundmate.core.model.DebtTotals
import com.nxv.fundmate.core.model.MyGroupBalance
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DebtsUiState(
    val isLoading: Boolean = true,
    val totals: DebtTotals = DebtTotals(0, 0),
    val open: List<Debt> = emptyList(),
    /** Only groups where I owe or am owed something. */
    val groups: List<MyGroupBalance> = emptyList(),
    val settled: List<Debt> = emptyList(),
    /** The debt whose dialog (repay or delete) is open. */
    val selected: Debt? = null,
    /** Digits only: the repayment being typed. */
    val paymentText: String = "",
    val showPaymentError: Boolean = false,
    val confirmDelete: Boolean = false
)

/** Debts tab. The open dialog and its draft live in [SavedStateHandle]. */
@HiltViewModel
class DebtsViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: DebtRepository,
    groupRepository: GroupRepository,
    private val timeProvider: TimeProvider
) : ViewModel() {

    private val dialog = combine(
        savedStateHandle.getStateFlow<String?>(KEY_SELECTED, null),
        savedStateHandle.getStateFlow(KEY_PAYMENT, ""),
        savedStateHandle.getStateFlow(KEY_ERROR, false),
        savedStateHandle.getStateFlow(KEY_DELETE, false)
    ) { selected, payment, error, delete -> DialogDraft(selected, payment, error, delete) }

    val uiState: StateFlow<DebtsUiState> = combine(
        repository.observeDebts(),
        MyGroupBalances.observe(groupRepository),
        dialog
    ) { debts, groups, draft ->
        val withBalance = groups.filter { it.balance != 0L }
        DebtsUiState(
            isLoading = false,
            totals = DebtTotals.of(debts, withBalance),
            open = debts.filterNot { it.isSettled },
            groups = withBalance,
            settled = debts.filter { it.isSettled },
            selected = debts.find { it.id == draft.selectedId },
            paymentText = draft.paymentText,
            showPaymentError = draft.showError,
            confirmDelete = draft.confirmDelete
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DebtsUiState())

    /** Opens the dialog, with the remaining amount filled in as the repayment. */
    fun onSelect(debt: Debt) {
        savedStateHandle[KEY_SELECTED] = debt.id
        savedStateHandle[KEY_PAYMENT] = if (debt.isSettled) "" else debt.remaining.toString()
        savedStateHandle[KEY_ERROR] = false
        savedStateHandle[KEY_DELETE] = false
    }

    fun onPaymentChange(text: String) {
        savedStateHandle[KEY_PAYMENT] = text.filter(Char::isDigit).trimStart('0').take(MAX_AMOUNT_DIGITS)
        savedStateHandle[KEY_ERROR] = false
    }

    /** Empty, zero or more than what is still owed shows an error and saves nothing. */
    fun onRecordPayment() {
        val debt = uiState.value.selected ?: return
        val amount = uiState.value.paymentText.toLongOrNull() ?: 0L
        if (amount <= 0 || amount > debt.remaining) {
            savedStateHandle[KEY_ERROR] = true
            return
        }
        viewModelScope.launch {
            repository.addPayment(debt.id, amount, timeProvider.today())
            onDismiss()
        }
    }

    fun onDeleteRequest() {
        savedStateHandle[KEY_DELETE] = true
    }

    fun onDeleteConfirm() {
        val debt = uiState.value.selected ?: return
        viewModelScope.launch {
            repository.deleteDebt(debt.id)
            onDismiss()
        }
    }

    fun onDismiss() {
        savedStateHandle[KEY_SELECTED] = null
        savedStateHandle[KEY_PAYMENT] = ""
        savedStateHandle[KEY_ERROR] = false
        savedStateHandle[KEY_DELETE] = false
    }

    private data class DialogDraft(
        val selectedId: String?,
        val paymentText: String,
        val showError: Boolean,
        val confirmDelete: Boolean
    )

    private companion object {
        const val MAX_AMOUNT_DIGITS = 12
        const val STOP_TIMEOUT_MS = 5_000L
        const val KEY_SELECTED = "selected"
        const val KEY_PAYMENT = "payment"
        const val KEY_ERROR = "error"
        const val KEY_DELETE = "delete"
    }
}
