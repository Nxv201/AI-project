package com.nxv.fundmate.feature.groups

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.data.GroupAdminRepository
import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupBalance
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface GroupDetailUiState {
    data object Loading : GroupDetailUiState

    data object NotFound : GroupDetailUiState

    /** The group was deleted on this screen, which has nothing left to show. */
    data object Deleted : GroupDetailUiState

    data class Success(
        val group: Group,
        /** Everyone the group ever had: old entries still name the people who left. */
        val members: List<Member>,
        val balance: GroupBalance,
        /** Newest first. */
        val history: List<GroupHistoryItem>,
        val today: LocalDate
    ) : GroupDetailUiState {
        /** When each member last paid in, worked out once for each new history. Money given back does not count. */
        val lastPaid: Map<String, LocalDate> = history.asReversed()
            .mapNotNull { (it as? GroupHistoryItem.ContributionItem)?.contribution }
            .filterNot { it.isPayout }
            .associate { it.memberId to it.date }

        val membersById: Map<String, Member> get() = members.associateBy { it.id }
        val activeMembers: List<Member> get() = members.filter { it.isActive }

        /** Whose balance is worth a line: everyone who takes part, then people who left but are not even yet. */
        val membersWithBalance: List<Member> get() = activeMembers + formerMembers.filter { balanceOf(it) != 0L }

        /** People who left and neither have nor owe anything. */
        val settledMembers: List<Member> get() = formerMembers.filter { balanceOf(it) == 0L }
        private val formerMembers: List<Member> get() = members.filterNot { it.isActive }

        fun balanceOf(member: Member): Long = balance.perMember[member.id] ?: 0L
    }
}

@HiltViewModel
class GroupDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: GroupRepository,
    private val admin: GroupAdminRepository,
    private val timeProvider: TimeProvider
) : ViewModel() {
    val groupId: String = checkNotNull(savedStateHandle[KEY_GROUP_ID]) { "groupId missing" }

    /** Shown instead of the group from the moment it is being deleted; null until then. */
    private val deletion = MutableStateFlow<GroupDetailUiState?>(null)
    private var shareOut: Job? = null

    val uiState: StateFlow<GroupDetailUiState> = combine(
        repository.observeGroup(groupId),
        repository.observeMembers(groupId),
        repository.observeContributions(groupId),
        repository.observeExpenses(groupId),
        deletion
    ) { group, members, contributions, expenses, deleting ->
        if (deleting != null) {
            deleting
        } else if (group == null) {
            GroupDetailUiState.NotFound
        } else {
            GroupDetailUiState.Success(
                group = group,
                members = members,
                balance = GroupBalanceCalculator.calculate(members, contributions, expenses),
                history = GroupHistoryItem.merge(contributions, expenses),
                today = timeProvider.today()
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), GroupDetailUiState.Loading)

    /** Date printed on a shared fund report. */
    fun reportDate(): LocalDate = timeProvider.today()

    /** Contributions go in one call, so the balances are computed again once however many there are. */
    fun onDelete(items: List<GroupHistoryItem>) {
        val (contributions, expenses) = items.partition { it is GroupHistoryItem.ContributionItem }
        viewModelScope.launch {
            if (contributions.isNotEmpty()) repository.deleteContributions(contributions.map { it.id })
            expenses.forEach { repository.deleteExpense(it.id) }
        }
    }

    /** Hands the balance of [memberId], who left, to [toIds]. */
    fun onShareOut(memberId: String, toIds: List<String>) {
        // Once is enough: the balance is 0 after that, and doing it again would be refused.
        if (shareOut?.isActive == true) return
        shareOut = viewModelScope.launch {
            // Confirmed already, and the sheet is gone: leaving the screen must not call it off.
            withContext(NonCancellable) { admin.shareOutBalance(groupId, memberId, toIds) }
        }
    }

    fun onDeleteGroup() {
        // Before the group goes, or the screen would say for a moment that it cannot be found.
        if (!deletion.compareAndSet(null, GroupDetailUiState.Loading)) return
        viewModelScope.launch {
            // Confirmed already: leaving the screen must not call it off.
            withContext(NonCancellable) { admin.deleteGroup(groupId) }
            deletion.value = GroupDetailUiState.Deleted
        }
    }
}

internal const val KEY_GROUP_ID = "groupId"
