package com.nxv.fundmate.feature.groups

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.designsystem.FormLimits
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewMember
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CreateGroupUiState(
    val name: String = "",
    /** Index 0 is always "me". */
    val memberNames: List<String> = listOf(CreateGroupViewModel.DEFAULT_ME_NAME),
    val treasurerIndex: Int = 0,
    val isSaving: Boolean = false,
    val savedGroupId: String? = null
) {
    /** Indexes of member names that repeat an earlier name (case and spaces ignored). */
    val duplicateIndexes: Set<Int>
        get() {
            val seen = mutableSetOf<String>()
            return memberNames.indices.filterTo(mutableSetOf()) { i ->
                val key = memberNames[i].trim().lowercase()
                key.isNotEmpty() && !seen.add(key)
            }
        }

    val canSave: Boolean
        get() = name.isNotBlank() &&
            memberNames.all { it.isNotBlank() } &&
            duplicateIndexes.isEmpty() &&
            !isSaving &&
            savedGroupId == null
}

/** Create-group form; the draft lives in [SavedStateHandle] so it survives process death. */
@HiltViewModel
class CreateGroupViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: GroupRepository
) : ViewModel() {

    private val name = savedStateHandle.getStateFlow(KEY_NAME, "")
    private val memberNames = savedStateHandle.getStateFlow(KEY_MEMBERS, arrayListOf(DEFAULT_ME_NAME))
    private val treasurerIndex = savedStateHandle.getStateFlow(KEY_TREASURER, 0)
    private val progress = MutableStateFlow(Progress())

    val uiState: StateFlow<CreateGroupUiState> = combine(name, memberNames, treasurerIndex, progress) { n, m, t, p ->
        CreateGroupUiState(n, m, t, p.isSaving, p.savedGroupId)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, CreateGroupUiState())

    fun onNameChange(value: String) {
        savedStateHandle[KEY_NAME] = value.take(FormLimits.MAX_GROUP_NAME)
    }

    fun onAddMember() = editMembers { it.add("") }

    fun onMemberNameChange(index: Int, value: String) = editMembers {
        if (index in it.indices) it[index] = value.take(FormLimits.MAX_MEMBER_NAME)
    }

    fun onRemoveMember(index: Int) {
        if (index == 0 || index !in memberNames.value.indices) return // "me" cannot be removed
        editMembers { it.removeAt(index) }
        val treasurer = treasurerIndex.value
        savedStateHandle[KEY_TREASURER] = when {
            treasurer == index -> 0
            treasurer > index -> treasurer - 1
            else -> treasurer
        }
    }

    fun onTreasurerChange(index: Int) {
        if (index in memberNames.value.indices) savedStateHandle[KEY_TREASURER] = index
    }

    fun onSave() {
        val state = uiState.value
        if (!state.canSave) return
        progress.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val members = state.memberNames.mapIndexed { i, memberName ->
                NewMember(
                    name = memberName.trim(),
                    role = if (i == state.treasurerIndex) MemberRole.TREASURER else MemberRole.MEMBER,
                    isMe = i == 0
                )
            }
            val id = repository.createGroup(NewGroup(state.name.trim(), members))
            progress.value = Progress(isSaving = false, savedGroupId = id)
        }
    }

    private fun editMembers(block: (ArrayList<String>) -> Unit) {
        savedStateHandle[KEY_MEMBERS] = ArrayList(memberNames.value).also(block)
    }

    private data class Progress(val isSaving: Boolean = false, val savedGroupId: String? = null)

    companion object {
        const val DEFAULT_ME_NAME = "Tôi"
        private const val KEY_NAME = "name"
        private const val KEY_MEMBERS = "members"
        private const val KEY_TREASURER = "treasurer"
    }
}
