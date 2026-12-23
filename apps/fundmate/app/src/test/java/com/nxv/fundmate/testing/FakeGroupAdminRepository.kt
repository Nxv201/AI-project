package com.nxv.fundmate.testing

import com.nxv.fundmate.core.data.GroupAdminRepository
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.model.GroupEdit
import com.nxv.fundmate.core.model.MemberBalance
import com.nxv.fundmate.core.model.PayoutInfo
import kotlinx.coroutines.flow.update

/** Balances of the members in [groups]. An edit is only written down: what it does is tested on a real database. */
class FakeGroupAdminRepository(private val groups: FakeGroupRepository) : GroupAdminRepository {
    val edits = mutableListOf<GroupEdit>()

    /** Runs once a group is gone, before [deleteGroup] is done. */
    var beforeDeleted: suspend () -> Unit = {}

    override suspend fun memberBalances(groupId: String): List<MemberBalance> {
        val members = groups.members.value.filter { it.groupId == groupId }.sortedBy { it.position }
        val contributions = groups.contributions.value.filter { it.groupId == groupId }
        val expenses = groups.expenses.value.filter { it.groupId == groupId }
        val balance = GroupBalanceCalculator.calculate(members, contributions, expenses)
        val withEntries = contributions.map { it.memberId } + expenses.mapNotNull { it.paidByMemberId } +
            expenses.flatMap { expense -> expense.shares.map { it.memberId } }
        return members.map { MemberBalance(it, balance.perMember.getValue(it.id), it.id in withEntries) }
    }

    override suspend fun updateGroup(input: GroupEdit) {
        edits += input
    }

    override suspend fun payoutInfo(groupId: String, memberId: String, editingId: String?): PayoutInfo {
        val balances = memberBalances(groupId)
        val row = balances.single { it.member.id == memberId }
        val editing = groups.contributions.value.find { it.id == editingId }?.amount ?: 0L
        return PayoutInfo(
            balance = row.balance - editing,
            fund = balances.sumOf { it.balance } - editing,
            openAdvance = if (row.member.isMe) groups.openAdvance(memberId, editingId) else 0L
        )
    }

    override suspend fun deleteGroup(groupId: String) {
        groups.expenses.update { list -> list.filterNot { it.groupId == groupId } }
        groups.contributions.update { list -> list.filterNot { it.groupId == groupId } }
        groups.members.update { list -> list.filterNot { it.groupId == groupId } }
        groups.groups.update { list -> list.filterNot { it.id == groupId } }
        beforeDeleted()
    }
}
