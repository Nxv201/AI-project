package com.nxv.fundmate.core.domain

import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.GroupBalance
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.Member

/**
 * Fund = contributions − expenses paid from the fund + what guests paid.
 * Member balance = contributed + paid out of pocket − own shares (guests have no balance).
 * The member balances always add up to the fund.
 */
object GroupBalanceCalculator {
    fun calculate(
        members: List<Member>,
        contributions: List<Contribution>,
        expenses: List<GroupExpense>
    ): GroupBalance {
        val balances = members.associate { it.id to 0L }.toMutableMap()
        fun add(memberId: String, delta: Long) {
            balances[memberId] = (balances[memberId] ?: 0L) + delta
        }

        var fund = 0L
        contributions.forEach {
            fund += it.amount
            add(it.memberId, it.amount)
        }
        expenses.forEach { expense ->
            if (expense.paidByMemberId == null) fund -= expense.amount else add(expense.paidByMemberId, expense.amount)
            fund += expense.guestTotal
            expense.shares.forEach { add(it.memberId, -it.amount) }
        }
        return GroupBalance(fund, balances)
    }
}
