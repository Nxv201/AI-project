package com.nxv.fundmate.feature.groups

import android.content.res.Resources
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.model.Contribution
import com.nxv.fundmate.core.model.GroupExpense
import com.nxv.fundmate.core.model.GroupExpenseKind
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/**
 * Plain-text fund report a treasurer can paste into a chat app (Zalo, Messenger...):
 * fund, each member's balance, who paid in this month, and the newest [MAX_ITEMS] lines of history.
 * Names have no "(tôi)" suffix because the readers are other members.
 */
object FundReportFormatter {
    const val MAX_ITEMS = 10

    private val fullDate = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val shortDate = DateTimeFormatter.ofPattern("dd/MM")

    fun format(resources: Resources, state: GroupDetailUiState.Success, today: LocalDate): String {
        val membersById = state.members.associateBy { it.id }
        fun name(id: String) = membersById[id]?.name ?: "?"

        val lines = mutableListOf(
            resources.getString(R.string.report_title, state.group.name, today.format(fullDate)),
            resources.getString(R.string.report_fund, VndFormatter.format(state.balance.fund)),
            "",
            resources.getString(R.string.group_members_balance) + ":"
        )
        state.membersWithBalance.forEach { lines += memberLine(resources, it, state.balanceOf(it)) }
        lines += ""

        paidLine(resources, state, today)?.let { lines += listOf(it, "") }

        if (state.history.isEmpty()) {
            lines += resources.getString(R.string.group_history_empty)
        } else {
            lines += resources.getString(R.string.report_recent)
            linesOf(state.history).take(MAX_ITEMS).forEach { lines += historyLine(resources, it, ::name) }
        }
        lines += ""
        lines += resources.getString(R.string.report_footer)
        return lines.joinToString("\n")
    }

    private fun memberLine(resources: Resources, member: Member, balance: Long): String {
        val label = when {
            !member.isActive -> resources.getString(R.string.member_left, member.name)
            member.role == MemberRole.TREASURER -> resources.getString(R.string.report_treasurer, member.name)
            else -> member.name
        }
        val amount = VndFormatter.format(balance)
        val note = when {
            balance > 0 -> R.string.group_balance_credit
            balance < 0 -> R.string.group_balance_owes
            else -> null
        }
        return if (note == null) {
            resources.getString(R.string.report_member, label, amount)
        } else {
            resources.getString(R.string.report_member_noted, label, amount, resources.getString(note))
        }
    }

    /** Everyone who paid in during the month of [today], in member order; null when nobody did. */
    private fun paidLine(resources: Resources, state: GroupDetailUiState.Success, today: LocalDate): String? {
        val month = YearMonth.from(today)
        val paidIds = state.history.filterIsInstance<GroupHistoryItem.ContributionItem>()
            .filter { YearMonth.from(it.date) == month && !it.contribution.isPayout }
            .map { it.contribution.memberId }
            .toSet()
        val names = state.members.filter { it.id in paidIds }.joinToString { it.name }
        if (names.isEmpty()) return null
        return resources.getString(R.string.contribution_paid_in_month, month.monthValue.toString(), names)
    }

    /**
     * What goes on each line, newest first. Contributions of the same day, amount and note share one, but never two of
     * the same member: they would be counted as two people. Money given back always has a line of its own.
     */
    private fun linesOf(history: List<GroupHistoryItem>): List<List<GroupHistoryItem>> {
        val timesPaid = mutableMapOf<List<Any>, Int>()
        return history.groupBy { item ->
            val paidIn = (item as? GroupHistoryItem.ContributionItem)?.contribution?.takeUnless { it.isPayout }
            if (paidIn == null) {
                listOf<Any>(item.id)
            } else {
                val same = with(paidIn) { listOf<Any>(date, amount, note) }
                val byMember = same + paidIn.memberId
                val times = (timesPaid[byMember] ?: 0) + 1
                timesPaid[byMember] = times
                same + times
            }
        }.values.toList()
    }

    private fun historyLine(resources: Resources, line: List<GroupHistoryItem>, name: (String) -> String): String =
        when (val item = line.first()) {
            is GroupHistoryItem.ContributionItem -> contributionLine(resources, item.contribution, line.size, name)

            is GroupHistoryItem.ExpenseItem -> when (item.expense.kind) {
                GroupExpenseKind.EXPENSE -> expenseLine(resources, item.expense, name)
                GroupExpenseKind.INCOME -> incomeLine(resources, item.expense)
                GroupExpenseKind.SHARE_OUT -> shareOutLine(resources, item.expense, name)
            }
        }

    /** [people] is how many paid the same as [contribution] on that day, itself included. */
    private fun contributionLine(
        resources: Resources,
        contribution: Contribution,
        people: Int,
        name: (String) -> String
    ): String {
        val date = contribution.date.format(shortDate)
        val amount = VndFormatter.format(contribution.amount)
        return when {
            contribution.isPayout ->
                resources.getString(R.string.report_payout_line, date, name(contribution.memberId), amount)

            people == 1 ->
                resources.getString(R.string.report_contribution_line, date, name(contribution.memberId), "+$amount")

            else -> resources.getQuantityString(R.plurals.report_contributions_line, people, date, people, "+$amount")
        }
    }

    /** The note says where the money came from, when there is one. */
    private fun incomeLine(resources: Resources, income: GroupExpense): String {
        val date = income.date.format(shortDate)
        val title = resources.getString(R.string.group_income)
        val amount = "+" + VndFormatter.format(-income.amount)
        return if (income.note.isBlank()) {
            resources.getString(R.string.report_line, date, title, amount)
        } else {
            resources.getString(R.string.report_expense_line, date, title, amount, income.note)
        }
    }

    /** No sign: the fund stays what it was. */
    private fun shareOutLine(resources: Resources, entry: GroupExpense, name: (String) -> String): String {
        val title = if (entry.coversDebt) R.string.group_debt_covered else R.string.group_balance_left
        return resources.getString(
            R.string.report_line,
            entry.date.format(shortDate),
            resources.getString(title, name(entry.paidByMemberId.orEmpty())),
            VndFormatter.format(abs(entry.amount))
        )
    }

    private fun expenseLine(resources: Resources, expense: GroupExpense, name: (String) -> String): String {
        val payer = expense.paidByMemberId?.let {
            resources.getString(R.string.group_paid_by_member, name(it))
        } ?: resources.getString(R.string.group_paid_by_fund)
        val people = resources.getQuantityString(
            R.plurals.group_participants_count,
            expense.shares.size,
            expense.shares.size
        )
        val guests = if (expense.guests.isEmpty()) {
            null
        } else {
            resources.getQuantityString(
                R.plurals.group_guests_paid,
                expense.guests.size,
                expense.guests.size,
                VndFormatter.format(expense.guestTotal)
            )
        }
        return resources.getString(
            R.string.report_expense_line,
            expense.date.format(shortDate),
            expense.title,
            VndFormatter.format(-expense.amount),
            listOfNotNull(payer, people, guests).joinToString(" · ")
        )
    }
}
