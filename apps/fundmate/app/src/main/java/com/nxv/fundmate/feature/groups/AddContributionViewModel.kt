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
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddContributionUiState(
    val members: List<Member> = emptyList(),
    /** Selected member; empty means "me" (the default once members are loaded). */
    val memberId: String = "",
    val amountText: String = "",
    val date: LocalDate,
    val maxDate: LocalDate,
    val note: String = "",
    val showAmountError: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false
) {
    val selectedMember: Member? get() = members.find { it.id == memberId } ?: members.find { it.isMe }
    val amount: Long get() = amountText.toLongOrNull() ?: 0L
    val canSave: Boolean get() = selectedMember != null && amount > 0 && !isSaving && !saved

    /** Shown so the user knows "me" contributions also land in the personal ledger. */
    val writesPersonalEntry: Boolean get() = selectedMember?.isMe == true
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

    val uiState: StateFlow<AddContributionUiState> = combine(
        repository.observeMembers(groupId),
        savedStateHandle.getStateFlow(KEY_MEMBER, ""),
        savedStateHandle.getStateFlow(KEY_AMOUNT, ""),
        savedStateHandle.getStateFlow(KEY_DATE, today.toEpochDay()),
        combine(savedStateHandle.getStateFlow(KEY_NOTE, ""), progress, ::Pair)
    ) { members, memberId, amount, epochDay, (note, p) ->
        AddContributionUiState(
            members = members,
            memberId = memberId,
            amountText = amount,
            date = LocalDate.ofEpochDay(epochDay),
            maxDate = today,
            note = note,
            showAmountError = p.showAmountError,
            isSaving = p.isSaving,
            saved = p.saved
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AddContributionUiState(date = today, maxDate = today))

    fun onMemberChange(memberId: String) {
        savedStateHandle[KEY_MEMBER] = memberId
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
        val member = state.selectedMember
        when {
            state.isSaving || state.saved || member == null -> return
            state.amount <= 0 -> progress.update { it.copy(showAmountError = true) }
            else -> save(state, member)
        }
    }

    private fun save(state: AddContributionUiState, member: Member) {
        progress.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            repository.addContribution(NewContribution(groupId, member.id, state.amount, state.date, state.note))
            progress.update { it.copy(isSaving = false, saved = true) }
        }
    }

    private companion object {
        const val KEY_MEMBER = "memberId"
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
