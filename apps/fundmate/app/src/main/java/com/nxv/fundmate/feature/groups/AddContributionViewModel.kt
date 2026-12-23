package com.nxv.fundmate.feature.groups

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.designsystem.FormLimits
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.NewContribution
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddContributionUiState(
    val members: List<Member> = emptyList(),
    /** Who pays in, each of them the same amount. Nobody is picked at first. */
    val selectedIds: Set<String> = emptySet(),
    /** Members who already paid in during the month of [date]. */
    val paidIds: Set<String> = emptySet(),
    val amountText: String = "",
    val date: LocalDate,
    val maxDate: LocalDate,
    val note: String = "",
    val showAmountError: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false
) {
    val selectedMembers: List<Member> get() = members.filter { it.id in selectedIds }
    val allSelected: Boolean get() = members.isNotEmpty() && selectedMembers.size == members.size
    val paidMembers: List<Member> get() = members.filter { it.id in paidIds }

    /** Picked although they already paid in that month: worth a warning, not an error. */
    val payingAgain: List<Member> get() = selectedMembers.filter { it.id in paidIds }

    /** What each of [selectedMembers] pays. */
    val amount: Long get() = amountText.toLongOrNull() ?: 0L
    val total: Long get() = amount * selectedMembers.size
    val canSave: Boolean get() = selectedMembers.isNotEmpty() && amount > 0 && !isSaving && !saved

    /** Shown so the user knows "me" contributions also land in the personal ledger. */
    val writesPersonalEntry: Boolean get() = selectedMembers.any { it.isMe }
}

@HiltViewModel
class AddContributionViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: GroupRepository,
    timeProvider: TimeProvider
) : ViewModel() {
    private val groupId: String = checkNotNull(savedStateHandle[KEY_GROUP_ID]) { "groupId missing" }
    private val today = timeProvider.today()
    private val progress = MutableStateFlow(FormProgress())
    private val selectedIds = savedStateHandle.getStateFlow(KEY_MEMBERS, arrayListOf<String>())
    private val epochDay = savedStateHandle.getStateFlow(KEY_DATE, today.toEpochDay())

    /** Read once per month chosen and not followed, or saving would warn about the people just saved. */
    private val paidInMonth = epochDay.map { YearMonth.from(LocalDate.ofEpochDay(it)) }
        .distinctUntilChanged()
        .map { month ->
            PaidInMonth(month, repository.observeContributions(groupId, month).first().map { it.memberId }.toSet())
        }

    val uiState: StateFlow<AddContributionUiState> = combine(
        repository.observeMembers(groupId),
        selectedIds,
        savedStateHandle.getStateFlow(KEY_AMOUNT, ""),
        epochDay,
        combine(savedStateHandle.getStateFlow(KEY_NOTE, ""), paidInMonth, progress, ::Triple)
    ) { members, selected, amount, day, (note, paid, p) ->
        val date = LocalDate.ofEpochDay(day)
        AddContributionUiState(
            members = members,
            selectedIds = selected.toSet(),
            // Right after the date moves to another month, this is still about the previous one.
            paidIds = if (paid.month == YearMonth.from(date)) paid.memberIds else emptySet(),
            amountText = amount,
            date = date,
            maxDate = today,
            note = note,
            showAmountError = p.showAmountError,
            isSaving = p.isSaving,
            saved = p.saved
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AddContributionUiState(date = today, maxDate = today))

    fun onMemberToggle(memberId: String) {
        val picked = selectedIds.value.toMutableSet()
        if (!picked.add(memberId)) picked.remove(memberId)
        savedStateHandle[KEY_MEMBERS] = ArrayList(picked)
    }

    /** Picks everyone, or nobody when everyone is picked already. */
    fun onToggleAll() {
        val state = uiState.value
        val picked = if (state.allSelected) emptyList() else state.members.map { it.id }
        savedStateHandle[KEY_MEMBERS] = ArrayList(picked)
    }

    /** Leaves out the people who already paid in that month. */
    fun onSkipPaid() {
        val paid = uiState.value.paidIds
        savedStateHandle[KEY_MEMBERS] = ArrayList(selectedIds.value.filterNot { it in paid })
    }

    fun onAmountChange(text: String) {
        savedStateHandle[KEY_AMOUNT] = FormLimits.amountDigits(text)
        progress.update { it.copy(showAmountError = false) }
    }

    fun onDateChange(date: LocalDate) {
        savedStateHandle[KEY_DATE] = minOf(date, today).toEpochDay()
    }

    fun onNoteChange(note: String) {
        savedStateHandle[KEY_NOTE] = note.take(FormLimits.MAX_NOTE_LENGTH)
    }

    fun onSave() {
        val state = uiState.value
        when {
            state.isSaving || state.saved -> return
            state.amount <= 0 -> progress.update { it.copy(showAmountError = true) }
            state.canSave -> save(state)
        }
    }

    private fun save(state: AddContributionUiState) {
        progress.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            repository.addContributions(
                state.selectedMembers.map { NewContribution(groupId, it.id, state.amount, state.date, state.note) }
            )
            progress.update { it.copy(isSaving = false, saved = true) }
        }
    }

    private data class PaidInMonth(val month: YearMonth, val memberIds: Set<String>)

    private companion object {
        const val KEY_MEMBERS = "memberIds"
        const val KEY_AMOUNT = "amount"
        const val KEY_DATE = "date"
        const val KEY_NOTE = "note"
    }
}

internal data class FormProgress(
    val showAmountError: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false
)
