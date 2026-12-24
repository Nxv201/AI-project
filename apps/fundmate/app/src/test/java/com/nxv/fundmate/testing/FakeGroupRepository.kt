package com.nxv.fundmate.testing

import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.domain.SplitCalculator
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.ExpenseShare
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupSummary
import com.nxv.fundmate.core.model.GuestPayment
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeGroupRepository : GroupRepository {
    val groups = MutableStateFlow<List<Group>>(emptyList())
    val members = MutableStateFlow<List<Member>>(emptyList())
    val contributions = MutableStateFlow<List<Contribution>>(emptyList())
    val expenses = MutableStateFlow<List<GroupExpense>>(emptyList())
    val createdGroups = mutableListOf<NewGroup>()
    private var nextId = 1
    private fun id() = "id${nextId++}"

    override fun observeGroups(): Flow<List<GroupSummary>> = combine(groups, members, contributions, expenses) {
            g,
            m,
            c,
            e
        ->
        g.map { group ->
            val fund = GroupBalanceCalculator.calculate(
                m.filter { it.groupId == group.id },
                c.filter { it.groupId == group.id },
                e.filter { it.groupId == group.id }
            ).fund
            GroupSummary(group, fund)
        }
    }

    override fun observeGroup(groupId: String): Flow<Group?> = groups.map { list -> list.find { it.id == groupId } }

    override fun observeMembers(groupId: String): Flow<List<Member>> =
        members.map { list -> list.filter { it.groupId == groupId }.sortedBy { it.position } }

    override fun observeContributions(groupId: String, month: YearMonth?): Flow<List<Contribution>> =
        contributions.map { list ->
            list.filter { it.groupId == groupId && (month == null || YearMonth.from(it.date) == month) }
        }

    override fun observeExpenses(groupId: String): Flow<List<GroupExpense>> =
        expenses.map { list -> list.filter { it.groupId == groupId } }

    override suspend fun createGroup(input: NewGroup): String {
        createdGroups += input
        val groupId = id()
        groups.update { it + Group(groupId, input.name, nextId.toLong()) }
        members.update {
            it + input.members.mapIndexed { i, m -> Member(id(), groupId, m.name, m.role, m.isMe, i) }
        }
        return groupId
    }

    override suspend fun addContributions(inputs: List<NewContribution>): List<String> {
        val now = nextId.toLong()
        val added = inputs.map { Contribution(id(), it.groupId, it.memberId, it.amount, it.date, it.note, now) }
        contributions.update { it + added }
        return added.map { it.id }
    }

    override suspend fun addExpense(input: NewGroupExpense): String {
        val id = id()
        val parts = SplitCalculator.amounts(input.amount, input.participantIds.size + input.guestNames.size)
        val shares = input.participantIds.mapIndexed { i, memberId -> ExpenseShare(memberId, parts[i]) }
        val guests = input.guestNames.mapIndexed { i, name -> GuestPayment(name, parts[input.participantIds.size + i]) }
        expenses.update {
            it + GroupExpense(
                id, input.groupId, input.title, input.amount, input.paidByMemberId, input.date, input.note,
                nextId.toLong(), shares, guests
            )
        }
        return id
    }

    override suspend fun deleteContributions(ids: List<String>) = contributions.update { list ->
        list.filterNot { it.id in ids }
    }

    override suspend fun deleteExpense(id: String) = expenses.update { list -> list.filterNot { it.id == id } }
}
