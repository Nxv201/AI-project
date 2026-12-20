package com.nxv.fundmate.feature.budget

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One expense category and its monthly limit, or null when it has none. */
data class BudgetRowState(val category: Category, val amount: Long?)

data class BudgetUiState(
    val rows: List<BudgetRowState> = emptyList(),
    /** The category whose limit is being edited in the dialog, if any. */
    val editing: BudgetRowState? = null,
    /** Digits only. */
    val amountText: String = "",
    val showAmountError: Boolean = false
)

/**
 * Budgets screen: lists expense categories and edits one limit at a time. The open dialog and its
 * draft live in [SavedStateHandle], so they survive rotation and process death.
 */
@HiltViewModel
class BudgetViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: LedgerRepository,
    timeProvider: TimeProvider
) : ViewModel() {

    /** Limits set here apply from this month on. */
    private val month: YearMonth = YearMonth.from(timeProvider.today())

    val uiState: StateFlow<BudgetUiState> = combine(
        repository.observeCategories(),
        repository.observeBudgets(month),
        savedStateHandle.getStateFlow<String?>(KEY_EDITING, null),
        savedStateHandle.getStateFlow(KEY_AMOUNT, ""),
        savedStateHandle.getStateFlow(KEY_ERROR, false)
    ) { categories, budgets, editingId, amountText, showError ->
        val limits = budgets.categories.associate { it.category.id to it.amount }
        val rows = categories.filter { it.type == TransactionType.EXPENSE }
            .map { BudgetRowState(it, limits[it.id]) }
        BudgetUiState(rows, rows.find { it.category.id == editingId }, amountText, showError)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, BudgetUiState())

    fun onEdit(row: BudgetRowState) {
        savedStateHandle[KEY_EDITING] = row.category.id
        savedStateHandle[KEY_AMOUNT] = row.amount?.toString().orEmpty()
        savedStateHandle[KEY_ERROR] = false
    }

    fun onAmountChange(text: String) {
        savedStateHandle[KEY_AMOUNT] = text.filter(Char::isDigit).trimStart('0').take(MAX_AMOUNT_DIGITS)
        savedStateHandle[KEY_ERROR] = false
    }

    /** Saves the limit; an empty or zero amount shows an error and saves nothing. */
    fun onSave() {
        val editing = uiState.value.editing ?: return
        val amount = uiState.value.amountText.toLongOrNull() ?: 0L
        if (amount <= 0) {
            savedStateHandle[KEY_ERROR] = true
            return
        }
        viewModelScope.launch {
            repository.setBudget(editing.category.id, amount, month)
            onDismiss()
        }
    }

    fun onRemove() {
        val editing = uiState.value.editing ?: return
        viewModelScope.launch {
            repository.removeBudget(editing.category.id, month)
            onDismiss()
        }
    }

    fun onDismiss() {
        savedStateHandle[KEY_EDITING] = null
        savedStateHandle[KEY_AMOUNT] = ""
        savedStateHandle[KEY_ERROR] = false
    }

    private companion object {
        const val MAX_AMOUNT_DIGITS = 12
        const val KEY_EDITING = "editing"
        const val KEY_AMOUNT = "amount"
        const val KEY_ERROR = "error"
    }
}
