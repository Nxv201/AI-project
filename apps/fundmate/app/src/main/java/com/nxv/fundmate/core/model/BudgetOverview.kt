package com.nxv.fundmate.core.model

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * The days a budget covers, [start] to [end] inclusive: a month that starts on day 1 (a calendar month) or on
 * the day set in the budget settings, such as payday.
 */
data class BudgetPeriod(val start: LocalDate, val end: LocalDate) {
    val days: Int get() = (ChronoUnit.DAYS.between(start, end) + 1).toInt()

    /** Days still to come, today included; the whole period before it starts, 0 after it ends. */
    fun daysLeft(today: LocalDate): Int = when {
        today < start -> days
        today > end -> 0
        else -> (ChronoUnit.DAYS.between(today, end) + 1).toInt()
    }

    /** Days gone by, today included (so today counts both here and in [daysLeft]). */
    fun daysElapsed(today: LocalDate): Int = when {
        today < start -> 0
        today > end -> days
        else -> (ChronoUnit.DAYS.between(start, today) + 1).toInt()
    }

    /** Where today sits on the period, 0..1 (today's share of days elapsed), or null when outside it. */
    fun todayFraction(today: LocalDate): Float? = if (today in start..end) daysElapsed(today).toFloat() / days else null

    companion object {
        /** The budget month [month]. [startDay] (1..28) is the day it starts; 1 is the calendar month. */
        fun month(month: YearMonth, startDay: Int = 1): BudgetPeriod {
            require(startDay in 1..MAX_START_DAY) { "startDay must be 1..$MAX_START_DAY" }
            val start = month.atDay(startDay)
            return BudgetPeriod(start, start.plusMonths(1).minusDays(1))
        }

        /**
         * The budget month that [date] falls in: a month that starts on [startDay] runs to the day before
         * [startDay] of the next month, so with day 5 the 3rd of December is still in the November budget.
         */
        fun budgetMonthOf(date: LocalDate, startDay: Int = 1): YearMonth =
            YearMonth.from(date).let { if (date.dayOfMonth < startDay) it.minusMonths(1) else it }

        const val MAX_START_DAY = 28
    }
}

/**
 * How spending [spent] against [limit] is going, given the period and today: what can still be spent per day
 * ([dailySafe], null once nothing is left or no day is left), the average so far ([dailySpent], null before
 * the first day) and where the month ends at that rate ([projected]).
 */
data class BudgetPace(val dailySafe: Long?, val dailySpent: Long?, val projected: Long?) {
    companion object {
        fun of(limit: Long, spent: Long, period: BudgetPeriod, today: LocalDate): BudgetPace {
            val left = period.daysLeft(today)
            val elapsed = period.daysElapsed(today)
            val remaining = limit - spent
            return BudgetPace(
                dailySafe = if (left > 0 && remaining > 0) remaining / left else null,
                dailySpent = if (elapsed > 0) spent / elapsed else null,
                projected = if (elapsed > 0) spent * period.days / elapsed else null
            )
        }
    }
}

/**
 * The month at a glance, as on the budgets screen.
 *
 * [total] is the overall limit when one is set, else the sum of the category limits. [spent] follows it: all
 * spending of the month with an overall limit, else spending in the categories that have a limit (transfers
 * and balance adjustments never count). [rows] has one status per category limit, the largest share of its
 * limit spent first.
 */
data class BudgetOverview(
    val period: BudgetPeriod,
    val overall: BudgetStatusTotal?,
    val total: Long,
    val spent: Long,
    val rows: List<BudgetStatus>,
    val daysLeft: Int,
    val todayFraction: Float?,
    val pace: BudgetPace,
    /** What each limit got from the month before (by category id or [Budget.ALL_EXPENSES_ID]). */
    val carried: Map<String, Long> = emptyMap(),
    /** Ids whose limit carries what is left over to the next month. */
    val rollover: Set<String> = emptySet()
) {
    /** What can still be spent; below zero once over. */
    val canSpend: Long get() = total - spent

    val level: BudgetLevel get() = if (spent > total) BudgetLevel.OVER else BudgetLevel.OK

    /** Share of [total] spent, 0..1 (capped). */
    val progress: Float get() = if (total > 0) (spent.toFloat() / total).coerceIn(0f, 1f) else 0f

    val isEmpty: Boolean get() = overall == null && rows.isEmpty()

    companion object {
        /** [summary] holds the spending of budget month [month], which starts on [startDay]. */
        fun of(
            budgets: MonthBudgets,
            summary: MonthSummary,
            month: YearMonth,
            today: LocalDate,
            startDay: Int = 1
        ): BudgetOverview = of(budgets, summary, BudgetPeriod.month(month, startDay), today)

        /** [summary] holds the spending of [period]. */
        fun of(budgets: MonthBudgets, summary: MonthSummary, period: BudgetPeriod, today: LocalDate): BudgetOverview {
            val rows = BudgetStatus.of(budgets.categories, summary)
                .sortedWith(compareByDescending<BudgetStatus> { it.share }.thenBy { it.budget.category.id })
            val overall = budgets.overall?.let { BudgetStatusTotal(it, summary.expense) }
            val total = overall?.limit ?: rows.sumOf { it.budget.amount }
            val spent = overall?.spent ?: rows.sumOf { it.spent }
            return BudgetOverview(
                period = period,
                overall = overall,
                total = total,
                spent = spent,
                rows = rows,
                daysLeft = period.daysLeft(today),
                todayFraction = period.todayFraction(today),
                pace = BudgetPace.of(total, spent, period, today),
                carried = budgets.carried,
                rollover = budgets.rollover
            )
        }
    }
}

/** The overall limit ("Tất cả khoản chi") and all spending of the month. */
data class BudgetStatusTotal(val limit: Long, val spent: Long) {
    val level: BudgetLevel get() = if (spent > limit) BudgetLevel.OVER else BudgetLevel.OK
    val progress: Float get() = (spent.toFloat() / limit).coerceIn(0f, 1f)
    val remaining: Long get() = (limit - spent).coerceAtLeast(0)
    val overBy: Long get() = (spent - limit).coerceAtLeast(0)
}
