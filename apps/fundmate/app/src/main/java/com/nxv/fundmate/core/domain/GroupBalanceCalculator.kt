package com.nxv.fundmate.core.domain

import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.GroupBalance
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupExpenseKind
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberStatement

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

    /** What the balance of one member is made of; it adds up to what [calculate] says. */
    fun statement(memberId: String, history: List<GroupHistoryItem>): MemberStatement =
        history.fold(MemberStatement()) { sum, item ->
            when (item) {
                is GroupHistoryItem.ContributionItem -> {
                    val entry = item.contribution
                    when {
                        entry.memberId != memberId -> sum
                        entry.isPayout -> sum.copy(returned = sum.returned - entry.amount)
                        else -> sum.copy(contributed = sum.contributed + entry.amount)
                    }
                }

                is GroupHistoryItem.ExpenseItem -> {
                    val entry = item.expense
                    val paid = if (entry.paidByMemberId == memberId) entry.amount else 0L
                    val share = entry.shares.sumOf { if (it.memberId == memberId) it.amount else 0L }
                    when (entry.kind) {
                        GroupExpenseKind.EXPENSE ->
                            sum.copy(advanced = sum.advanced + paid, shares = sum.shares + share)

                        GroupExpenseKind.INCOME -> sum.copy(income = sum.income - share)

                        GroupExpenseKind.SHARE_OUT -> sum.copy(settled = sum.settled + paid - share)
                    }
                }
            }
        }
}
