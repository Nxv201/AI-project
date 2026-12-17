package com.nxv.fundmate.feature.groups

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.designsystem.FormLimits
import com.nxv.fundmate.core.domain.SplitCalculator
import com.nxv.fundmate.core.model.ExpenseShare
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.NewGroupExpense
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddExpenseUiState(
    val members: List<Member> = emptyList(),
    val title: String = "",
    val amountText: String = "",
    /** Null = paid from the fund. */
    val payerId: String? = null,
    /** Participant ids; null means "everyone" (the default). */
    val selectedIds: Set<String>? = null,
    val date: LocalDate,
    val maxDate: LocalDate,
    val note: String = "",
    val showAmountError: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false
) {
    val amount: Long get() = amountText.toLongOrNull() ?: 0L

    /** Participants in member order, which decides who carries the extra đồng. */
    val participants: List<Member> get() = members.filter { selectedIds == null || it.id in selectedIds }

    val preview: List<ExpenseShare>
        get() = if (amount > 0 && participants.isNotEmpty()) {
            SplitCalculator.split(amount, participants.map { it.id })
        } else {
            emptyList()
        }

    val canSave: Boolean
        get() = title.isNotBlank() && amount > 0 && participants.isNotEmpty() && !isSaving && !saved
}

@HiltViewModel
class AddExpenseViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: GroupRepository,
    timeProvider: TimeProvider
) : ViewModel() {
    private val groupId: String = checkNotNull(savedStateHandle[KEY_GROUP_ID]) { "groupId missing" }
    private val today = timeProvider.today()
    private val progress = MutableStateFlow(FormProgress())

    private val text = combine(
        savedStateHandle.getStateFlow(KEY_TITLE, ""),
        savedStateHandle.getStateFlow(KEY_AMOUNT, ""),
        savedStateHandle.getStateFlow(KEY_NOTE, "")
    ) { title, amount, note -> Triple(title, amount, note) }

    val uiState: StateFlow<AddExpenseUiState> = combine(
        repository.observeMembers(groupId),
        text,
        savedStateHandle.getStateFlow(KEY_PAYER, ""),
        combine(
            savedStateHandle.getStateFlow<ArrayList<String>?>(KEY_PARTICIPANTS, null),
            savedStateHandle.getStateFlow(KEY_DATE, today.toEpochDay()),
            ::Pair
        ),
        progress
    ) { members, (title, amount, note), payer, (participants, epochDay), p ->
        AddExpenseUiState(
            members = members,
            title = title,
            amountText = amount,
            payerId = payer.ifEmpty { null },
            selectedIds = participants?.toSet(),
            date = LocalDate.ofEpochDay(epochDay),
            maxDate = today,
            note = note,
            showAmountError = p.showAmountError,
            isSaving = p.isSaving,
            saved = p.saved
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AddExpenseUiState(date = today, maxDate = today))

    fun onTitleChange(value: String) {
        savedStateHandle[KEY_TITLE] = value.take(FormLimits.MAX_TITLE)
    }

    fun onAmountChange(value: String) {
        savedStateHandle[KEY_AMOUNT] = FormLimits.amountDigits(value)
        progress.update { it.copy(showAmountError = false) }
    }

    /** Null = paid from the fund. */
    fun onPayerChange(memberId: String?) {
        savedStateHandle[KEY_PAYER] = memberId.orEmpty()
    }

    fun onParticipantToggle(memberId: String) {
        val state = uiState.value
        val current = state.participants.map { it.id }.toMutableSet()
        if (!current.add(memberId)) current.remove(memberId)
        savedStateHandle[KEY_PARTICIPANTS] = ArrayList(state.members.map { it.id }.filter { it in current })
    }

    fun onDateChange(date: LocalDate) {
        savedStateHandle[KEY_DATE] = minOf(date, today).toEpochDay()
    }

    fun onNoteChange(value: String) {
        savedStateHandle[KEY_NOTE] = value.take(FormLimits.MAX_NOTE_LENGTH)
    }

    fun onSave() {
        val state = uiState.value
        when {
            state.isSaving || state.saved -> return
            state.amount <= 0 -> progress.update { it.copy(showAmountError = true) }
            state.canSave -> save(state)
        }
    }

    private fun save(state: AddExpenseUiState) {
        progress.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            repository.addExpense(
                NewGroupExpense(
                    groupId = groupId,
                    title = state.title,
                    amount = state.amount,
                    paidByMemberId = state.payerId,
                    participantIds = state.participants.map { it.id },
                    date = state.date,
                    note = state.note
                )
            )
            progress.update { it.copy(isSaving = false, saved = true) }
        }
    }

    private companion object {
        const val KEY_TITLE = "title"
        const val KEY_AMOUNT = "amount"
        const val KEY_PAYER = "payer"
        const val KEY_PARTICIPANTS = "participants"
        const val KEY_DATE = "date"
        const val KEY_NOTE = "note"
    }
}
