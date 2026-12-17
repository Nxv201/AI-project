package com.nxv.fundmate.feature.debts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.DebtRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.model.DebtDirection
import com.nxv.fundmate.core.model.NewDebt
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddDebtUiState(
    val direction: DebtDirection = DebtDirection.LENT,
    val person: String = "",
    /** Digits only. */
    val amountText: String = "",
    val note: String = "",
    val date: LocalDate,
    val maxDate: LocalDate,
    val showErrors: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false
) {
    val amount: Long get() = amountText.toLongOrNull() ?: 0L
    val personError: Boolean get() = showErrors && person.isBlank()
    val amountError: Boolean get() = showErrors && amount <= 0
}

/** Form for a new debt or loan; the draft survives rotation and process death. */
@HiltViewModel
class AddDebtViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: DebtRepository,
    timeProvider: TimeProvider
) : ViewModel() {
    private val today = timeProvider.today()

    private val _uiState = MutableStateFlow(
        AddDebtUiState(
            direction = savedStateHandle.get<String>(KEY_DIRECTION)?.let(DebtDirection::valueOf) ?: DebtDirection.LENT,
            person = savedStateHandle[KEY_PERSON] ?: "",
            amountText = savedStateHandle[KEY_AMOUNT] ?: "",
            note = savedStateHandle[KEY_NOTE] ?: "",
            date = savedStateHandle.get<Long>(KEY_DATE)?.let(LocalDate::ofEpochDay) ?: today,
            maxDate = today
        )
    )
    val uiState: StateFlow<AddDebtUiState> = _uiState.asStateFlow()

    fun onDirectionChange(direction: DebtDirection) = edit { it.copy(direction = direction) }

    fun onPersonChange(person: String) = edit { it.copy(person = person.take(NewDebt.MAX_PERSON_LENGTH)) }

    fun onAmountChange(text: String) =
        edit { it.copy(amountText = text.filter(Char::isDigit).trimStart('0').take(MAX_AMOUNT_DIGITS)) }

    fun onNoteChange(note: String) = edit { it.copy(note = note.take(MAX_NOTE_LENGTH)) }

    fun onDateChange(date: LocalDate) = edit { it.copy(date = minOf(date, today)) }

    /** A blank name or an empty/zero amount shows errors and saves nothing. */
    fun onSave() {
        val state = _uiState.value
        if (state.isSaving || state.saved) return
        if (state.person.isBlank() || state.amount <= 0) {
            _uiState.update { it.copy(showErrors = true) }
            return
        }
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            repository.addDebt(NewDebt(state.person, state.direction, state.amount, state.date, state.note))
            _uiState.update { it.copy(isSaving = false, saved = true) }
        }
    }

    private fun edit(transform: (AddDebtUiState) -> AddDebtUiState) {
        _uiState.update(transform)
        val state = _uiState.value
        savedStateHandle[KEY_DIRECTION] = state.direction.name
        savedStateHandle[KEY_PERSON] = state.person
        savedStateHandle[KEY_AMOUNT] = state.amountText
        savedStateHandle[KEY_NOTE] = state.note
        savedStateHandle[KEY_DATE] = state.date.toEpochDay()
    }

    private companion object {
        const val MAX_AMOUNT_DIGITS = 12
        const val MAX_NOTE_LENGTH = 200
        const val KEY_DIRECTION = "direction"
        const val KEY_PERSON = "person"
        const val KEY_AMOUNT = "amount"
        const val KEY_NOTE = "note"
        const val KEY_DATE = "date"
    }
}
