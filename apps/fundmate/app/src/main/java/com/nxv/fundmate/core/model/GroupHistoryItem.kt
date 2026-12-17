package com.nxv.fundmate.core.model

import java.time.LocalDate

/** One row of a group's history: a contribution or an expense. */
sealed interface GroupHistoryItem {
    val id: String
    val date: LocalDate
    val createdAt: Long

    data class ContributionItem(val contribution: Contribution) : GroupHistoryItem {
        override val id get() = contribution.id
        override val date get() = contribution.date
        override val createdAt get() = contribution.createdAt
    }

    data class ExpenseItem(val expense: GroupExpense) : GroupHistoryItem {
        override val id get() = expense.id
        override val date get() = expense.date
        override val createdAt get() = expense.createdAt
    }

    companion object {
        /** Newest first: by date, then by creation time. */
        fun merge(contributions: List<Contribution>, expenses: List<GroupExpense>): List<GroupHistoryItem> =
            (contributions.map(::ContributionItem) + expenses.map(::ExpenseItem))
                .sortedWith(compareByDescending<GroupHistoryItem> { it.date }.thenByDescending { it.createdAt })
    }
}
