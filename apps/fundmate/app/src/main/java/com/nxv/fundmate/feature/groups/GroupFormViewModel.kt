package com.nxv.fundmate.feature.groups

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.GroupAdminRepository
import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.designsystem.FormLimits
import com.nxv.fundmate.core.model.EditedMember
import com.nxv.fundmate.core.model.GroupEdit
import com.nxv.fundmate.core.model.MemberBalance
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewMember
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One line of the member list. [id] is empty for somebody the group does not have yet. */
data class MemberRow(val name: String = "", val id: String = "")

data class GroupFormUiState(
    val name: String = "",
    /** Everyone who takes part once this is saved. Index 0 is always "me". */
    val rows: List<MemberRow> = listOf(MemberRow(GroupFormViewModel.DEFAULT_ME_NAME)),
    val treasurerIndex: Int = 0,
    /** The treasurer was just taken off the list, which makes me the treasurer. */
    val treasurerFellToMe: Boolean = false,
    /** Everyone the group being edited ever had, as saved; empty for a new group. */
    val saved: List<MemberBalance> = emptyList(),
    val isEditing: Boolean = false,
    /** True while the group being edited is read from the database. */
    val isLoading: Boolean = false,
    /** The row the cursor should move to, once. */
    val focusRow: Int? = null,
    val isSaving: Boolean = false,
    val savedGroupId: String? = null
) {
    val memberNames: List<String> get() = rows.map { it.name }

    /** People of the group who are not in the list: first the ones taken off just now, then the ones who had left. */
    val away: List<MemberBalance>
        get() {
            val ids = rows.map { it.id }.toSet()
            return saved.filter { it.member.id !in ids }.sortedBy { !it.member.isActive }
        }

    /** Indexes of member names that repeat an earlier name (case and spaces ignored). */
    val duplicateIndexes: Set<Int>
        get() {
            val seen = mutableSetOf<String>()
            return rows.indices.filterTo(mutableSetOf()) { i ->
                val key = nameKey(rows[i].name)
                key.isNotEmpty() && !seen.add(key)
            }
        }

    /** Indexes of member names that belong to somebody who left, or is about to. */
    val formerNameIndexes: Set<Int>
        get() {
            val taken = away.filterNot { it.isDeletedOnceAway }.map { nameKey(it.member.name) }.toSet()
            return rows.indices.filterTo(mutableSetOf()) { nameKey(rows[it].name) in taken }
        }

    val canSave: Boolean
        get() = name.isNotBlank() &&
            rows.all { it.name.isNotBlank() } &&
            duplicateIndexes.isEmpty() &&
            formerNameIndexes.isEmpty() &&
            !isLoading &&
            !isSaving &&
            savedGroupId == null
}

/** Nothing refers to them, so off the list they are deleted rather than kept as somebody who left. */
internal val MemberBalance.isDeletedOnceAway: Boolean get() = member.isActive && !hasEntries

private fun nameKey(name: String) = name.trim().lowercase()

/**
 * Form for a new group or, with [KEY_GROUP_ID] in the [SavedStateHandle], for changing one: its name, who is in it and
 * who the treasurer is. The draft lives in the [SavedStateHandle], so it survives process death.
 */
@HiltViewModel
class GroupFormViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: GroupRepository,
    private val admin: GroupAdminRepository
) : ViewModel() {
    private val editingId: String? = savedStateHandle[KEY_GROUP_ID]
    private val name = savedStateHandle.getStateFlow(KEY_NAME, "")
    private val rows = MutableStateFlow(savedRows())
    private val treasurerIndex = savedStateHandle.getStateFlow(KEY_TREASURER, 0)

    /** The treasurer who was just taken off the list, empty when they were new; null while that is not the case. */
    private val formerTreasurer = savedStateHandle.getStateFlow<String?>(KEY_FORMER_TREASURER, null)

    /** Read once when the form opens; who is away is worked out from it, not kept in the draft. */
    private val saved = MutableStateFlow<List<MemberBalance>>(emptyList())
    private val progress = MutableStateFlow(Progress(isLoading = editingId != null))

    val uiState: StateFlow<GroupFormUiState> = combine(
        name,
        rows,
        combine(treasurerIndex, formerTreasurer, ::Pair),
        saved,
        progress
    ) { name, rows, (treasurer, former), saved, p ->
        GroupFormUiState(
            name = name,
            rows = rows,
            treasurerIndex = treasurer,
            treasurerFellToMe = former != null,
            saved = saved,
            isEditing = editingId != null,
            isLoading = p.isLoading,
            focusRow = p.focusRow,
            isSaving = p.isSaving,
            savedGroupId = p.savedGroupId
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        GroupFormUiState(isEditing = editingId != null, isLoading = editingId != null)
    )

    init {
        if (editingId != null) viewModelScope.launch { load(editingId) }
    }

    fun onNameChange(value: String) {
        savedStateHandle[KEY_NAME] = value.take(FormLimits.MAX_GROUP_NAME)
    }

    fun onAddMember() {
        editRows { it += MemberRow() }
        progress.update { it.copy(focusRow = rows.value.lastIndex) }
    }

    fun onMemberNameChange(index: Int, value: String) = editRows {
        if (index in it.indices) it[index] = it[index].copy(name = value.take(FormLimits.MAX_MEMBER_NAME))
    }

    fun onRemoveMember(index: Int) {
        if (index == 0 || index !in rows.value.indices) return // "me" cannot be removed
        val removed = rows.value[index]
        editRows { it.removeAt(index) }
        val treasurer = treasurerIndex.value
        if (treasurer == index) {
            savedStateHandle[KEY_TREASURER] = 0
            savedStateHandle[KEY_FORMER_TREASURER] = removed.id
        } else if (treasurer > index) {
            savedStateHandle[KEY_TREASURER] = treasurer - 1
        }
    }

    /**
     * Puts somebody who is away back where they were, in place of a new row with the same name if there is one. They
     * are the treasurer when that row was, or when they had the role and nobody else got it since.
     */
    fun onBringBack(memberId: String) {
        val person = saved.value.find { it.member.id == memberId }?.member ?: return
        if (rows.value.any { it.id == memberId }) return // tapped twice
        val sameName = rows.value.indexOfFirst { it.id.isEmpty() && nameKey(it.name) == nameKey(person.name) }
        val isTreasurer = sameName == treasurerIndex.value || formerTreasurer.value == memberId
        if (sameName > 0) onRemoveMember(sameName)
        val before = saved.value.map { it.member }.filter { it.isMe || it.position < person.position }.map { it.id }
        val index = rows.value.count { it.id in before }
        editRows { it.add(index, MemberRow(person.name, person.id)) }
        if (isTreasurer) {
            onTreasurerChange(index)
        } else if (treasurerIndex.value >= index) {
            savedStateHandle[KEY_TREASURER] = treasurerIndex.value + 1
        }
    }

    fun onTreasurerChange(index: Int) {
        if (index !in rows.value.indices) return
        savedStateHandle[KEY_TREASURER] = index
        savedStateHandle[KEY_FORMER_TREASURER] = null
    }

    fun onFocusMoved() = progress.update { it.copy(focusRow = null) }

    fun onSave() {
        val state = uiState.value
        if (!state.canSave) return
        progress.update { it.copy(isSaving = true) }
        fun role(index: Int) = if (index == state.treasurerIndex) MemberRole.TREASURER else MemberRole.MEMBER
        viewModelScope.launch {
            val id = if (editingId == null) {
                val members = state.rows.mapIndexed { i, row -> NewMember(row.name.trim(), role(i), isMe = i == 0) }
                repository.createGroup(NewGroup(state.name.trim(), members))
            } else {
                val members = state.rows.mapIndexed { i, row ->
                    EditedMember(row.id.ifEmpty { null }, row.name.trim(), role(i))
                }
                admin.updateGroup(GroupEdit(editingId, state.name.trim(), members))
                editingId
            }
            progress.update { it.copy(isSaving = false, savedGroupId = id) }
        }
    }

    /**
     * Fills the form in the first time only: after the app was killed, the draft counts. The members are read every
     * time, for who is away. A group that is gone leaves nothing to edit, and the form closes.
     */
    private suspend fun load(groupId: String) {
        val group = repository.observeGroup(groupId).first()
        val members = admin.memberBalances(groupId)
        saved.value = members
        var focusRow: Int? = null
        if (group != null && savedStateHandle.get<Boolean>(KEY_LOADED) != true) {
            val active = members.map { it.member }.filter { it.isActive }.sortedByDescending { it.isMe }
            savedStateHandle[KEY_NAME] = group.name
            editRows { rows ->
                rows.clear()
                active.mapTo(rows) { MemberRow(it.name, it.id) }
            }
            savedStateHandle[KEY_TREASURER] = active.indexOfFirst { it.role == MemberRole.TREASURER }.coerceAtLeast(0)
            focusRow = applyRequest()
            savedStateHandle[KEY_LOADED] = true
        }
        progress.update {
            it.copy(isLoading = false, focusRow = focusRow, savedGroupId = groupId.takeIf { group == null })
        }
    }

    /** Does what the form was opened for, as if it had been done on the form. Returns the row the cursor goes to. */
    private fun applyRequest(): Int? {
        fun rowOf(key: String) = rows.value.indexOfFirst { it.id == savedStateHandle.get<String>(key) }
        onRemoveMember(rowOf(KEY_LEAVE))
        savedStateHandle.get<String>(KEY_BRING_BACK)?.let(::onBringBack)
        if (savedStateHandle.get<Boolean>(KEY_ADD_ROW) == true) {
            editRows { it += MemberRow() }
            return rows.value.lastIndex
        }
        return rowOf(KEY_RENAME).takeIf { it >= 0 }
    }

    private fun savedRows(): List<MemberRow> {
        val names = savedStateHandle.get<ArrayList<String>>(KEY_MEMBERS) ?: arrayListOf(DEFAULT_ME_NAME)
        val ids = savedStateHandle.get<ArrayList<String>>(KEY_MEMBER_IDS).orEmpty()
        return names.mapIndexed { i, name -> MemberRow(name, ids.getOrElse(i) { "" }) }
    }

    /** The draft keeps names and ids as two lists; the form only ever sees them together. */
    private fun editRows(block: (MutableList<MemberRow>) -> Unit) {
        val edited = rows.value.toMutableList().also(block)
        savedStateHandle[KEY_MEMBERS] = edited.mapTo(ArrayList()) { it.name }
        savedStateHandle[KEY_MEMBER_IDS] = edited.mapTo(ArrayList()) { it.id }
        rows.value = edited
    }

    private data class Progress(
        val isLoading: Boolean = false,
        val focusRow: Int? = null,
        val isSaving: Boolean = false,
        val savedGroupId: String? = null
    )

    companion object {
        const val DEFAULT_ME_NAME = "Tôi"
        private const val KEY_NAME = "name"
        private const val KEY_MEMBERS = "members"
        private const val KEY_MEMBER_IDS = "memberIds"
        private const val KEY_TREASURER = "treasurer"
        private const val KEY_FORMER_TREASURER = "formerTreasurer"

        /** Route properties of `EditGroupRoute`: what to start with, an empty row or something about one member. */
        private const val KEY_ADD_ROW = "addRow"
        private const val KEY_RENAME = "renameId"
        private const val KEY_LEAVE = "leaveId"
        private const val KEY_BRING_BACK = "bringBackId"
    }
}
