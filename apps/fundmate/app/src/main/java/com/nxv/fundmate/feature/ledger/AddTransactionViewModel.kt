package com.nxv.fundmate.feature.ledger

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Add-entry form. The draft lives in [SavedStateHandle] as primitives so it survives
 * rotation and process death.
 */
@HiltViewModel
class AddTransactionViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: LedgerRepository,
    timeProvider: TimeProvider
) : ViewModel() {

    private val today = timeProvider.today()

    private val _uiState = MutableStateFlow(restore())
    val uiState: StateFlow<AddTransactionUiState> = _uiState.asStateFlow()

    fun onTypeChange(type: TransactionType) = edit {
        if (it.type == type) it else it.copy(type = type, category = Category.defaultFor(type))
    }

    fun onAmountChange(text: String) = edit {
        val digits = text.filter(Char::isDigit).trimStart('0').take(MAX_AMOUNT_DIGITS)
        it.copy(amountText = digits, showAmountError = false)
    }

    fun onCategoryChange(category: Category) = edit {
        if (category.type == it.type) it.copy(category = category) else it
    }

    fun onNoteChange(note: String) = edit { it.copy(note = note.take(MAX_NOTE_LENGTH)) }

    fun onDateChange(date: LocalDate) = edit { it.copy(date = minOf(date, today)) }

    fun onSave() {
        val state = _uiState.value
        if (state.isSaving || state.saved) return
        if (state.amount <= 0) {
            _uiState.update { it.copy(showAmountError = true) }
            return
        }
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            repository.add(NewTransaction(state.type, state.amount, state.category, state.note, state.date))
            _uiState.update { it.copy(isSaving = false, saved = true) }
        }
    }

    private fun edit(transform: (AddTransactionUiState) -> AddTransactionUiState) {
        _uiState.update(transform)
        persist(_uiState.value)
    }

    private fun restore(): AddTransactionUiState {
        val type = savedStateHandle.get<String>(KEY_TYPE)?.let(TransactionType::valueOf) ?: TransactionType.EXPENSE
        val category = savedStateHandle.get<String>(KEY_CATEGORY)?.let(Category::valueOf)
            ?.takeIf { it.type == type } ?: Category.defaultFor(type)
        return AddTransactionUiState(
            type = type,
            amountText = savedStateHandle[KEY_AMOUNT] ?: "",
            category = category,
            note = savedStateHandle[KEY_NOTE] ?: "",
            date = savedStateHandle.get<Long>(KEY_DATE)?.let(LocalDate::ofEpochDay) ?: today,
            maxDate = today
        )
    }

    private fun persist(state: AddTransactionUiState) {
        savedStateHandle[KEY_TYPE] = state.type.name
        savedStateHandle[KEY_AMOUNT] = state.amountText
        savedStateHandle[KEY_CATEGORY] = state.category.name
        savedStateHandle[KEY_NOTE] = state.note
        savedStateHandle[KEY_DATE] = state.date.toEpochDay()
    }

    companion object {
        const val MAX_AMOUNT_DIGITS = 12
        const val MAX_NOTE_LENGTH = 200
        private const val KEY_TYPE = "type"
        private const val KEY_AMOUNT = "amount"
        private const val KEY_CATEGORY = "category"
        private const val KEY_NOTE = "note"
        private const val KEY_DATE = "date"
    }
}
