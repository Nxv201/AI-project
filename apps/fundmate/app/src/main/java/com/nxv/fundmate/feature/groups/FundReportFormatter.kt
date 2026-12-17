package com.nxv.fundmate.feature.groups

import android.content.res.Resources
import com.nxv.fundmate.R
import com.nxv.fundmate.core.designsystem.VndFormatter
import com.nxv.fundmate.core.model.GroupHistoryItem
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Plain-text fund report a treasurer can paste into a chat app (Zalo, Messenger...):
 * fund, each member's balance, and the newest [MAX_ITEMS] history items.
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
        state.members.forEach { lines += memberLine(resources, it, state.balance.perMember[it.id] ?: 0L) }
        lines += ""

        val recent = state.history.take(MAX_ITEMS)
        if (recent.isEmpty()) {
            lines += resources.getString(R.string.group_history_empty)
        } else {
            lines += resources.getQuantityString(R.plurals.report_recent, recent.size, recent.size)
            recent.forEach { lines += historyLine(resources, it, ::name) }
        }
        lines += ""
        lines += resources.getString(R.string.report_footer)
        return lines.joinToString("\n")
    }

    private fun memberLine(resources: Resources, member: Member, balance: Long): String {
        val label = if (member.role == MemberRole.TREASURER) {
            resources.getString(R.string.report_treasurer, member.name)
        } else {
            member.name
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

    private fun historyLine(resources: Resources, item: GroupHistoryItem, name: (String) -> String): String {
        val date = item.date.format(shortDate)
        return when (item) {
            is GroupHistoryItem.ContributionItem -> resources.getString(
                R.string.report_contribution_line,
                date,
                name(item.contribution.memberId),
                "+" + VndFormatter.format(item.contribution.amount)
            )

            is GroupHistoryItem.ExpenseItem -> {
                val expense = item.expense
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
                resources.getString(
                    R.string.report_expense_line,
                    date,
                    expense.title,
                    VndFormatter.format(-expense.amount),
                    listOfNotNull(payer, people, guests).joinToString(" · ")
                )
            }
        }
    }
}
