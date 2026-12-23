package com.nxv.fundmate.testing

import com.nxv.fundmate.core.data.GroupAdminRepository
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.model.GroupEdit
import com.nxv.fundmate.core.model.MemberBalance

/** Balances of the members in [groups]. An edit is only written down: what it does is tested on a real database. */
class FakeGroupAdminRepository(private val groups: FakeGroupRepository) : GroupAdminRepository {
    val edits = mutableListOf<GroupEdit>()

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
}
