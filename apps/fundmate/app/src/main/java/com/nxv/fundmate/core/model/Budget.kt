package com.nxv.fundmate.core.model

import java.time.YearMonth

/** A monthly spending limit for one expense category, in VND đồng. */
data class Budget(val category: Category, val amount: Long) {
    companion object {
        /** Stored in place of a category id for the limit on all spending ("Tất cả khoản chi"). */
        const val ALL_EXPENSES_ID = "ALL_EXPENSES"
    }
}

/**
 * One stored limit: [amount] for [categoryId] from [fromMonth] (yyyyMM, 0 = every month); 0 ends it.
 * [walletId] null counts every wallet; otherwise only that wallet, which keeps its own set of limits.
 * [rollover] adds what was left of the month before to each month's limit ([BudgetCarry]).
 * [period] is how long the limit runs; for kinds other than months [fromMonth] holds a [BudgetSpan.key].
 */
data class BudgetEntry(
    val categoryId: String,
    val fromMonth: Int,
    val amount: Long,
    val walletId: String? = null,
    val rollover: Boolean = false,
    val period: BudgetPeriodKind = BudgetPeriodKind.MONTH
) {
    companion object {
        /** yyyyMM, the form [fromMonth] is stored in. */
        fun key(month: YearMonth): Int = month.year * MONTHS_KEY + month.monthValue

        /**
         * The limit of each category in [month] for [walletId]: its entry with the latest [fromMonth] not after
         * the month. Categories whose limit there is 0 (ended) are left out.
         */
        fun limitsIn(entries: List<BudgetEntry>, month: YearMonth, walletId: String? = null): Map<String, Long> =
            entriesIn(entries, month, walletId).mapValues { it.value.amount }

        /** The entry in force in [month] for each category of [walletId], leaving out ended limits. */
        fun entriesIn(
            entries: List<BudgetEntry>,
            month: YearMonth,
            walletId: String? = null
        ): Map<String, BudgetEntry> = entriesIn(entries, BudgetSpan.month(month), walletId)

        /** The entry in force in [span] for each category of [walletId], leaving out ended limits. */
        fun entriesIn(
            entries: List<BudgetEntry>,
            span: BudgetSpan,
            walletId: String? = null
        ): Map<String, BudgetEntry> = entries.filter {
            it.period == span.kind && it.fromMonth <= span.key && it.walletId == walletId
        }
            .groupBy { it.categoryId }
            .mapValues { (_, rows) -> rows.maxBy { it.fromMonth } }
            .filterValues { it.amount > 0 }

        private const val MONTHS_KEY = 100
    }
}

/**
 * The limits of one month: [overall] caps all spending (null when not set), [categories] each one category.
 * Amounts include what was carried over from the month before: [carried] has that part per category id (or
 * [Budget.ALL_EXPENSES_ID]), and [rollover] the ids whose limit carries over at all.
 */
data class MonthBudgets(
    val overall: Long?,
    val categories: List<Budget>,
    val carried: Map<String, Long> = emptyMap(),
    val rollover: Set<String> = emptySet()
) {
    /** The limit as set, without what was carried over. */
    fun baseAmount(id: String, amount: Long): Long = amount - (carried[id] ?: 0L)

    val isEmpty: Boolean get() = overall == null && categories.isEmpty()

    companion object {
        val EMPTY = MonthBudgets(null, emptyList())
    }
}

enum class BudgetLevel { OK, OVER }

/** How a month's spending in [budget]'s category compares with the limit. */
data class BudgetStatus(val budget: Budget, val spent: Long) {
    val level: BudgetLevel get() = if (spent > budget.amount) BudgetLevel.OVER else BudgetLevel.OK

    /** How much over the limit; 0 unless [level] is [BudgetLevel.OVER]. */
    val overBy: Long get() = (spent - budget.amount).coerceAtLeast(0)

    /** What is left of the limit; 0 once over. */
    val remaining: Long get() = (budget.amount - spent).coerceAtLeast(0)

    /** Share of the limit spent, 0..1 (capped), for a progress bar. */
    val progress: Float get() = (spent.toFloat() / budget.amount).coerceIn(0f, 1f)

    /** Share of the limit spent, not capped, to sort the closest to (or furthest over) the limit first. */
    val share: Double get() = spent.toDouble() / budget.amount

    companion object {
        /** One status per budget, using only [summary]'s month, in the order of [budgets]. */
        fun of(budgets: List<Budget>, summary: MonthSummary): List<BudgetStatus> {
            val spent = summary.expenseByCategory.associate { it.category.id to it.amount }
            return budgets.map { BudgetStatus(it, spent[it.category.id] ?: 0L) }
        }
    }
}
