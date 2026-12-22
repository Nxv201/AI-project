package com.nxv.fundmate.core.model

import java.time.YearMonth

/**
 * Limits with "cộng dồn phần dư": when the limit in force in a month has [BudgetEntry.rollover], what was left
 * of the month before (its own limit, carried amount included, minus its spending) is added. Only money left is
 * carried, never an overspend, and the chain looks back at most [MAX_MONTHS] months.
 */
object BudgetCarry {
    const val MAX_MONTHS = 12

    /**
     * The limits of [month] for [walletId], budget months starting on [startDay]. [history] must hold the
     * entries of at least the [historyLength] periods before [month]; only expenses of [walletId] (all when
     * null) count, balance adjustments never do.
     */
    fun monthBudgets(
        entries: List<BudgetEntry>,
        categories: List<Category>,
        month: YearMonth,
        walletId: String?,
        startDay: Int,
        history: List<Transaction>
    ): MonthBudgets = budgets(entries, categories, BudgetSpan.month(month), walletId, startDay, history)

    /** The limits of [span], as [monthBudgets] for a period of any kind. */
    fun budgets(
        entries: List<BudgetEntry>,
        categories: List<Category>,
        month: BudgetSpan,
        walletId: String?,
        startDay: Int,
        history: List<Transaction>
    ): MonthBudgets {
        val spending = Spending(history, walletId, startDay)
        val inForce = BudgetEntry.entriesIn(entries, month, walletId)
        val carried = inForce.mapValues { (id, _) -> carry(entries, id, month, walletId, spending, depth = 0) }
            .filterValues { it > 0 }
        fun limit(id: String) = inForce[id]?.let { it.amount + (carried[id] ?: 0L) }
        return MonthBudgets(
            overall = limit(Budget.ALL_EXPENSES_ID),
            categories = categories.mapNotNull { category -> limit(category.id)?.let { Budget(category, it) } },
            carried = carried,
            rollover = inForce.filterValues { it.rollover }.keys
        )
    }

    /**
     * How many periods before [span] the limits of [walletId] carry money from, 0 to [MAX_MONTHS]: the longest
     * run of periods with rollover. 0 means past spending does not matter.
     */
    fun historyLength(entries: List<BudgetEntry>, span: BudgetSpan, walletId: String?): Int {
        var ids = BudgetEntry.entriesIn(entries, span, walletId).filterValues { it.rollover }.keys
        var length = 0
        while (ids.isNotEmpty() && length < MAX_MONTHS) {
            val previous = BudgetEntry.entriesIn(entries, span - (length + 1), walletId).filterKeys { it in ids }
            if (previous.isEmpty()) break
            length++
            ids = previous.filterValues { it.rollover }.keys
        }
        return length
    }

    /** What month [month] gets from the month before for [id]; 0 without rollover or a limit there. */
    private fun carry(
        entries: List<BudgetEntry>,
        id: String,
        month: BudgetSpan,
        walletId: String?,
        spending: Spending,
        depth: Int
    ): Long {
        val rollsOver = BudgetEntry.entriesIn(entries, month, walletId)[id]?.rollover == true && depth < MAX_MONTHS
        val previous = month - 1
        val previousEntry = BudgetEntry.entriesIn(entries, previous, walletId)[id]
        if (!rollsOver || previousEntry == null) return 0
        val previousLimit = previousEntry.amount + carry(entries, id, previous, walletId, spending, depth + 1)
        return (previousLimit - spending.of(id, previous)).coerceAtLeast(0)
    }

    private class Spending(history: List<Transaction>, walletId: String?, private val startDay: Int) {
        private val expenses = history.filter {
            it.type == TransactionType.EXPENSE && !it.category.isAdjustment &&
                (walletId == null || it.walletId == walletId)
        }
        private val cache = mutableMapOf<Pair<String, BudgetSpan>, Long>()

        fun of(id: String, span: BudgetSpan): Long = cache.getOrPut(id to span) {
            val period = span.period(startDay)
            expenses.filter { it.date in period.start..period.end }
                .filter { id == Budget.ALL_EXPENSES_ID || it.category.id == id }
                .sumOf { it.amount }
        }
    }
}
