package com.nxv.fundmate.core.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * One limit in depth, as on the budget detail screen: what is left, the pace ([pace]), spending added up day
 * by day ([cumulative], one value per day from the period start to today, or to the end for a past month;
 * empty before the period starts) and the expenses that count, newest first ([items]).
 *
 * [limit] null means the limit was removed for this month: the screen still shows the spending.
 */
data class BudgetDetail(
    val categoryId: String,
    val limit: Long?,
    val spent: Long,
    val period: BudgetPeriod,
    val daysLeft: Int,
    val todayFraction: Float?,
    val pace: BudgetPace,
    val cumulative: List<Long>,
    val items: List<Transaction>
) {
    val remaining: Long get() = (limit ?: 0L) - spent

    val level: BudgetLevel get() = if (limit != null && spent > limit) BudgetLevel.OVER else BudgetLevel.OK

    val progress: Float get() = if (limit != null && limit > 0) (spent.toFloat() / limit).coerceIn(0f, 1f) else 0f

    /** True while today is inside the period, so the projection to the end of the month means something. */
    val isCurrent: Boolean get() = todayFraction != null

    companion object {
        /**
         * Builds the detail of [categoryId] ([Budget.ALL_EXPENSES_ID] for all spending) from the month's
         * [transactions]. Only expenses count; balance adjustments never do.
         */
        fun of(
            categoryId: String,
            limit: Long?,
            transactions: List<Transaction>,
            period: BudgetPeriod,
            today: LocalDate
        ): BudgetDetail {
            val items = transactions
                .filter { it.type == TransactionType.EXPENSE && !it.category.isAdjustment }
                .filter { categoryId == Budget.ALL_EXPENSES_ID || it.category.id == categoryId }
                .filter { it.date in period.start..period.end }
                .sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.createdAt })
            val spent = items.sumOf { it.amount }
            return BudgetDetail(
                categoryId = categoryId,
                limit = limit,
                spent = spent,
                period = period,
                daysLeft = period.daysLeft(today),
                todayFraction = period.todayFraction(today),
                pace = BudgetPace.of(limit ?: 0L, spent, period, today),
                cumulative = cumulative(items, period, period.daysElapsed(today)),
                items = items
            )
        }

        private fun cumulative(items: List<Transaction>, period: BudgetPeriod, days: Int): List<Long> {
            val perDay = LongArray(days)
            items.forEach { item ->
                val index = ChronoUnit.DAYS.between(period.start, item.date).toInt()
                if (index in 0 until days) perDay[index] += item.amount
            }
            var total = 0L
            return perDay.map { amount ->
                total += amount
                total
            }
        }
    }
}
