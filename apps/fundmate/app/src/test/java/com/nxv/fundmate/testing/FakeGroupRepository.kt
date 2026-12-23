package com.nxv.fundmate.testing

import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.data.openAdvance
import com.nxv.fundmate.core.database.dao.AdvanceMove
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.domain.SplitCalculator
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.ExpenseShare
import com.nxv.fundmate.core.model.Group
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupExpenseKind
import com.nxv.fundmate.core.model.GroupSummary
import com.nxv.fundmate.core.model.GuestPayment
import com.nxv.fundmate.core.model.LinkedEntry
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import com.nxv.fundmate.core.model.PersonalEntry
import com.nxv.fundmate.core.model.Wallet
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

    /** Runs before one entry is read; suspend in it to act while a form is still loading. */
    var beforeRead: suspend () -> Unit = {}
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
        val added = inputs.map {
            val id = id()
            Contribution(id, it.groupId, it.memberId, it.amount, it.date, it.note, now, personalEntry(id, it))
        }
        contributions.update { it + added }
        return added.map { it.id }
    }

    override suspend fun addExpense(input: NewGroupExpense): String {
        val id = id()
        val expense = expense(id, input, createdAt = nextId.toLong())
        expenses.update { it + expense }
        return id
    }

    override suspend fun updateContribution(id: String, input: NewContribution) = contributions.update { list ->
        list.map {
            if (it.id == id) {
                it.copy(
                    memberId = input.memberId,
                    amount = input.amount,
                    date = input.date,
                    note = input.note,
                    personal = personalEntry(id, input)
                )
            } else {
                it
            }
        }
    }

    override suspend fun updateExpense(id: String, input: NewGroupExpense) = expenses.update { list ->
        list.map { if (it.id == id) expense(id, input, it.createdAt) else it }
    }

    override suspend fun getContribution(id: String): Contribution? {
        beforeRead()
        return contributions.value.find { it.id == id }
    }

    override suspend fun getExpense(id: String): GroupExpense? {
        beforeRead()
        return expenses.value.find { it.id == id }
    }

    /** Only my own contributions also land in the personal ledger, unless I want no entry or got back my own money. */
    private fun personalEntry(id: String, input: NewContribution): LinkedEntry? {
        val isMine = members.value.any { it.id == input.memberId && it.isMe }
        val amount = if (input.amount > 0) input.amount else -input.amount - openAdvance(input.memberId, id)
        if (!isMine || input.personal == PersonalEntry.None || amount <= 0) return null
        return LinkedEntry(amount, (input.personal as? PersonalEntry.InWallet)?.walletId ?: Wallet.DEFAULT_ID)
    }

    /** What the member paid out of pocket and has not got back, from the same moves as on the database. */
    fun openAdvance(memberId: String, beforeId: String?): Long {
        val advances = expenses.value.filter { it.paidByMemberId == memberId && it.kind == GroupExpenseKind.EXPENSE }
            .map { it.createdAt to AdvanceMove(it.id, it.amount) }
        val payouts = contributions.value.filter { it.memberId == memberId && it.isPayout }
            .map { it.createdAt to AdvanceMove(it.id, it.amount + (it.personal?.amount ?: 0L)) }
        return (advances + payouts).sortedBy { it.first }.map { it.second }.openAdvance(beforeId)
    }

    private fun expense(id: String, input: NewGroupExpense, createdAt: Long): GroupExpense {
        val amount = if (input.kind == GroupExpenseKind.INCOME) -input.amount else input.amount
        val parts = SplitCalculator.signedAmounts(amount, input.participantIds.size + input.guestNames.size)
        val shares = input.participantIds.mapIndexed { i, memberId -> ExpenseShare(memberId, parts[i]) }
        val guests = input.guestNames.mapIndexed { i, name -> GuestPayment(name, parts[input.participantIds.size + i]) }
        return GroupExpense(
            id, input.groupId, input.title, amount, input.paidByMemberId, input.date, input.note,
            createdAt, shares, guests, input.kind
        )
    }

    override suspend fun deleteContributions(ids: List<String>) = contributions.update { list ->
        list.filterNot { it.id in ids }
    }

    override suspend fun deleteExpense(id: String) = expenses.update { list -> list.filterNot { it.id == id } }
}
