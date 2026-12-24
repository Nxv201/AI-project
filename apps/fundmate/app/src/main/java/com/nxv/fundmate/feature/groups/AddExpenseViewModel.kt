package com.nxv.fundmate.feature.groups

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.designsystem.FormLimits
import com.nxv.fundmate.core.domain.SplitCalculator
import com.nxv.fundmate.core.model.ExpenseShare
import com.nxv.fundmate.core.model.GuestPayment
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
    /** Everyone taking part, and the people in the expense being edited, also when they left. */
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
    /** Guests of this session, in the order entered. */
    val guestNames: List<String> = emptyList(),
    /** True when the form changes a saved expense instead of adding one. */
    val isEditing: Boolean = false,
    /** True while the expense being edited is read from the database. */
    val isLoading: Boolean = false,
    val showAmountError: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false
) {
    val amount: Long get() = amountText.toLongOrNull() ?: 0L

    /** Participants in member order, which decides who carries the extra đồng. */
    val participants: List<Member> get() = members.filter { selectedIds == null || it.id in selectedIds }

    val allSelected: Boolean get() = members.isNotEmpty() && participants.size == members.size

    /** Members, then guests; at least one is needed. */
    val headCount: Int get() = participants.size + guestNames.size

    /** Indexes of guest names that are blank or repeat an earlier guest (case and spaces ignored). */
    val guestErrors: Set<Int>
        get() {
            val seen = mutableSetOf<String>()
            return guestNames.indices.filterTo(mutableSetOf()) { i ->
                val key = guestNames[i].trim().lowercase()
                key.isEmpty() || !seen.add(key)
            }
        }

    private val parts: List<Long>
        get() = if (amount > 0 && headCount > 0) SplitCalculator.amounts(amount, headCount) else emptyList()

    val preview: List<ExpenseShare>
        get() = parts.take(participants.size).mapIndexed { i, share -> ExpenseShare(participants[i].id, share) }

    val guestPreview: List<GuestPayment>
        get() = parts.drop(participants.size).mapIndexed { i, share -> GuestPayment(guestNames[i], share) }

    val canAddGuest: Boolean get() = guestNames.size < NewGroupExpense.MAX_GUESTS

    /** Saving, already saved, or still loading: the form ignores Save. */
    val isBusy: Boolean get() = isSaving || saved || isLoading

    val canSave: Boolean
        get() = title.isNotBlank() && amount > 0 && headCount > 0 && guestErrors.isEmpty() && !isBusy
}

/**
 * Form for a group expense. With [KEY_EXPENSE_ID] in the [SavedStateHandle] it loads that expense once, then works on
 * a draft like the add form.
 */
@HiltViewModel
class AddExpenseViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: GroupRepository,
    timeProvider: TimeProvider
) : ViewModel() {
    private val groupId: String = checkNotNull(savedStateHandle[KEY_GROUP_ID]) { "groupId missing" }
    private val editingId: String? = savedStateHandle[KEY_EXPENSE_ID]
    private val today = timeProvider.today()
    private val progress = MutableStateFlow(FormProgress(isLoading = editingId != null))

    /** Who paid for or shared the expense being edited, as it is saved. */
    private val originalIds = MutableStateFlow<Set<String>>(emptySet())

    private val text = combine(
        savedStateHandle.getStateFlow(KEY_TITLE, ""),
        savedStateHandle.getStateFlow(KEY_AMOUNT, ""),
        savedStateHandle.getStateFlow(KEY_NOTE, "")
    ) { title, amount, note -> Triple(title, amount, note) }

    val uiState: StateFlow<AddExpenseUiState> = combine(
        combine(repository.observeMembers(groupId), originalIds) { members, ids -> members.pickable(ids) },
        text,
        savedStateHandle.getStateFlow(KEY_PAYER, ""),
        combine(
            savedStateHandle.getStateFlow<ArrayList<String>?>(KEY_PARTICIPANTS, null),
            savedStateHandle.getStateFlow(KEY_DATE, today.toEpochDay()),
            savedStateHandle.getStateFlow(KEY_GUESTS, arrayListOf<String>()),
            ::Triple
        ),
        progress
    ) { members, (title, amount, note), payer, (participants, epochDay, guests), p ->
        AddExpenseUiState(
            members = members,
            title = title,
            amountText = amount,
            payerId = payer.ifEmpty { null },
            selectedIds = participants?.toSet(),
            date = LocalDate.ofEpochDay(epochDay),
            maxDate = today,
            note = note,
            guestNames = guests,
            isEditing = editingId != null,
            isLoading = p.isLoading,
            showAmountError = p.showAmountError,
            isSaving = p.isSaving,
            saved = p.saved
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        AddExpenseUiState(
            date = today,
            maxDate = today,
            isEditing = editingId != null,
            isLoading = editingId != null
        )
    )

    init {
        if (editingId != null) viewModelScope.launch { load(editingId) }
    }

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

    /** Picks everyone, or nobody when everyone is picked already. */
    fun onToggleAll() {
        val state = uiState.value
        val picked = if (state.allSelected) emptyList() else state.members.map { it.id }
        savedStateHandle[KEY_PARTICIPANTS] = ArrayList(picked)
    }

    fun onAddGuest() {
        if (uiState.value.canAddGuest) editGuests { it.add("") }
    }

    fun onGuestNameChange(index: Int, value: String) = editGuests {
        if (index in it.indices) it[index] = value.take(FormLimits.MAX_MEMBER_NAME)
    }

    fun onRemoveGuest(index: Int) = editGuests {
        if (index in it.indices) it.removeAt(index)
    }

    private fun editGuests(block: (ArrayList<String>) -> Unit) {
        val current = savedStateHandle.get<ArrayList<String>>(KEY_GUESTS) ?: arrayListOf()
        savedStateHandle[KEY_GUESTS] = ArrayList(current).also(block)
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
            state.isBusy -> return
            state.amount <= 0 -> progress.update { it.copy(showAmountError = true) }
            state.canSave -> save(state)
        }
    }

    private fun save(state: AddExpenseUiState) {
        progress.update { it.copy(isSaving = true) }
        val input = NewGroupExpense(
            groupId = groupId,
            title = state.title,
            amount = state.amount,
            paidByMemberId = state.payerId,
            participantIds = state.participants.map { it.id },
            date = state.date,
            note = state.note,
            guestNames = state.guestNames.map { it.trim() }
        )
        viewModelScope.launch {
            if (editingId == null) repository.addExpense(input) else repository.updateExpense(editingId, input)
            progress.update { it.copy(isSaving = false, saved = true) }
        }
    }

    /**
     * Fills the form in the first time only: after the app was killed, the draft counts. The saved expense itself is
     * read every time, because it may be gone; then there is nothing to edit and the form closes.
     */
    private suspend fun load(id: String) {
        val expense = repository.getExpense(id)
        if (expense != null && savedStateHandle.get<Boolean>(KEY_LOADED) != true) {
            savedStateHandle[KEY_TITLE] = expense.title
            savedStateHandle[KEY_AMOUNT] = expense.amount.toString()
            savedStateHandle[KEY_PAYER] = expense.paidByMemberId.orEmpty()
            savedStateHandle[KEY_PARTICIPANTS] = ArrayList(expense.shares.map { it.memberId })
            savedStateHandle[KEY_GUESTS] = ArrayList(expense.guests.map { it.name })
            savedStateHandle[KEY_DATE] = expense.date.toEpochDay()
            savedStateHandle[KEY_NOTE] = expense.note
            savedStateHandle[KEY_LOADED] = true
        }
        // Not from the draft: somebody who left can be picked again after they were left out.
        if (expense != null) {
            originalIds.value = expense.shares.map { it.memberId }.toSet() + setOfNotNull(expense.paidByMemberId)
        }
        progress.update { it.copy(isLoading = false, saved = expense == null) }
    }

    private companion object {
        const val KEY_TITLE = "title"
        const val KEY_AMOUNT = "amount"
        const val KEY_PAYER = "payer"
        const val KEY_PARTICIPANTS = "participants"
        const val KEY_DATE = "date"
        const val KEY_NOTE = "note"
        const val KEY_GUESTS = "guests"

        /** Route property of `AddExpenseRoute`. */
        const val KEY_EXPENSE_ID = "expenseId"
    }
}
