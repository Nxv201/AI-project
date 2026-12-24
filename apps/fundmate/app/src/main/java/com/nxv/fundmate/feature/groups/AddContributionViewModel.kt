package com.nxv.fundmate.feature.groups

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.designsystem.FormLimits
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.NewContribution
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddContributionUiState(
    /** Everyone taking part, and the person who paid in the contribution being edited, also when they left. */
    val members: List<Member> = emptyList(),
    /** Who pays in, each of them the same amount. Nobody is picked at first; exactly one person while editing. */
    val selectedIds: Set<String> = emptySet(),
    /** Members who already paid in during the month of [date]; nobody while editing. */
    val paidIds: Set<String> = emptySet(),
    val amountText: String = "",
    val date: LocalDate,
    val maxDate: LocalDate,
    val note: String = "",
    /** True when the form changes a saved contribution instead of adding new ones. */
    val isEditing: Boolean = false,
    /** True while the contribution being edited is read from the database. */
    val isLoading: Boolean = false,
    /** True when the contribution being edited has an entry in my personal ledger. */
    val hasPersonalEntry: Boolean = false,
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

    /** Saving, already saved, or still loading: the form ignores Save. */
    val isBusy: Boolean get() = isSaving || saved || isLoading
    val canSave: Boolean get() = selectedMembers.isNotEmpty() && amount > 0 && !isBusy

    /** Shown so the user knows "me" contributions also land in the personal ledger. */
    val writesPersonalEntry: Boolean get() = selectedMembers.any { it.isMe }

    /** My contribution is now someone else's, so saving takes its entry out of my personal ledger. */
    val removesPersonalEntry: Boolean
        get() = hasPersonalEntry && selectedMembers.isNotEmpty() && !writesPersonalEntry
}

/**
 * Form for money paid into a fund. With [KEY_CONTRIBUTION_ID] in the [SavedStateHandle] it loads that contribution
 * once, then works on a draft like the add form.
 */
@HiltViewModel
class AddContributionViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: GroupRepository,
    timeProvider: TimeProvider
) : ViewModel() {
    private val groupId: String = checkNotNull(savedStateHandle[KEY_GROUP_ID]) { "groupId missing" }
    private val editingId: String? = savedStateHandle[KEY_CONTRIBUTION_ID]
    private val today = timeProvider.today()
    private val progress = MutableStateFlow(FormProgress(isLoading = editingId != null))

    /** The contribution being edited, as it is saved. */
    private val original = MutableStateFlow<Contribution?>(null)
    private val selectedIds = savedStateHandle.getStateFlow(KEY_MEMBERS, arrayListOf<String>())
    private val epochDay = savedStateHandle.getStateFlow(KEY_DATE, today.toEpochDay())

    /**
     * Read once per month chosen and not followed, or saving would warn about the people just saved. Not read while
     * editing: that never pays in twice.
     */
    private val paidInMonth: Flow<PaidInMonth?> = if (editingId != null) {
        flowOf(null)
    } else {
        epochDay.map { YearMonth.from(LocalDate.ofEpochDay(it)) }
            .distinctUntilChanged()
            .map { month ->
                PaidInMonth(month, repository.observeContributions(groupId, month).first().map { it.memberId }.toSet())
            }
    }

    val uiState: StateFlow<AddContributionUiState> = combine(
        repository.observeMembers(groupId),
        selectedIds,
        combine(savedStateHandle.getStateFlow(KEY_AMOUNT, ""), savedStateHandle.getStateFlow(KEY_NOTE, ""), ::Pair),
        combine(epochDay, paidInMonth, ::Pair),
        combine(progress, original, ::Pair)
    ) { members, selected, (amount, note), (day, paid), (p, contribution) ->
        val date = LocalDate.ofEpochDay(day)
        AddContributionUiState(
            members = members.pickable(setOfNotNull(contribution?.memberId)),
            selectedIds = selected.toSet(),
            // Right after the date moves to another month, this is still about the previous one.
            paidIds = paid?.takeIf { it.month == YearMonth.from(date) }?.memberIds.orEmpty(),
            amountText = amount,
            date = date,
            maxDate = today,
            note = note,
            isEditing = editingId != null,
            isLoading = p.isLoading,
            hasPersonalEntry = contribution?.personal != null,
            showAmountError = p.showAmountError,
            isSaving = p.isSaving,
            saved = p.saved
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        AddContributionUiState(
            date = today,
            maxDate = today,
            isEditing = editingId != null,
            isLoading = editingId != null
        )
    )

    init {
        if (editingId != null) viewModelScope.launch { load(editingId) }
    }

    /** Several people can pay in at once, but a saved contribution is one person's: picking another replaces them. */
    fun onMemberToggle(memberId: String) {
        if (editingId != null) {
            savedStateHandle[KEY_MEMBERS] = arrayListOf(memberId)
            return
        }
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
            state.isBusy -> return
            state.amount <= 0 -> progress.update { it.copy(showAmountError = true) }
            state.canSave -> save(state)
        }
    }

    private fun save(state: AddContributionUiState) {
        progress.update { it.copy(isSaving = true) }
        val inputs = state.selectedMembers.map {
            NewContribution(groupId, it.id, state.amount, state.date, state.note)
        }
        viewModelScope.launch {
            if (editingId == null) {
                repository.addContributions(inputs)
            } else {
                repository.updateContribution(editingId, inputs.single())
            }
            progress.update { it.copy(isSaving = false, saved = true) }
        }
    }

    /**
     * Fills the form in the first time only: after the app was killed, the draft counts. The saved contribution itself
     * is read every time, because it may be gone; then there is nothing to edit and the form closes.
     */
    private suspend fun load(id: String) {
        val contribution = repository.getContribution(id)
        if (contribution != null && savedStateHandle.get<Boolean>(KEY_LOADED) != true) {
            savedStateHandle[KEY_MEMBERS] = arrayListOf(contribution.memberId)
            savedStateHandle[KEY_AMOUNT] = contribution.amount.toString()
            savedStateHandle[KEY_DATE] = contribution.date.toEpochDay()
            savedStateHandle[KEY_NOTE] = contribution.note
            savedStateHandle[KEY_LOADED] = true
        }
        original.value = contribution
        progress.update { it.copy(isLoading = false, saved = contribution == null) }
    }

    private data class PaidInMonth(val month: YearMonth, val memberIds: Set<String>)

    private companion object {
        const val KEY_MEMBERS = "memberIds"
        const val KEY_AMOUNT = "amount"
        const val KEY_DATE = "date"
        const val KEY_NOTE = "note"

        /** Route property of `AddContributionRoute`. */
        const val KEY_CONTRIBUTION_ID = "contributionId"
    }
}

/** True in the draft of a form that edits something saved, once the form has been filled in with it. */
internal const val KEY_LOADED = "loaded"

internal data class FormProgress(
    /** True while the entry being edited is read from the database. */
    val isLoading: Boolean = false,
    val showAmountError: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false
)
