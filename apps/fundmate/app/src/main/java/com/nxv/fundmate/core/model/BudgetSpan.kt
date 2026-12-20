package com.nxv.fundmate.core.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.Year
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** How long a budget runs before it starts again. Each kind keeps its own set of limits. */
enum class BudgetPeriodKind { WEEK, MONTH, QUARTER, YEAR }

/**
 * One budget period of [kind], named by [key]: yyyyMM for a month (the form [BudgetEntry.fromMonth] has always
 * used), the epoch day of the Monday for a week, yyyy×10+quarter for a quarter and yyyy for a year. Keys grow
 * with time, so "the latest limit not after this period" works the same for every kind.
 *
 * Months start on the budget start day; weeks run Monday to Sunday; quarters and years follow the calendar.
 */
data class BudgetSpan(val kind: BudgetPeriodKind, val key: Int) : Comparable<BudgetSpan> {

    /** The month for [BudgetPeriodKind.MONTH]; otherwise the month the period starts in. */
    val yearMonth: YearMonth get() = YearMonth.from(period(1).start)

    fun period(startDay: Int = 1): BudgetPeriod = when (kind) {
        BudgetPeriodKind.WEEK -> LocalDate.ofEpochDay(key.toLong()).let {
            BudgetPeriod(it, it.plusDays(DAYS_PER_WEEK - 1))
        }

        BudgetPeriodKind.MONTH -> BudgetPeriod.month(YearMonth.of(key / MONTH_KEY, key % MONTH_KEY), startDay)

        BudgetPeriodKind.QUARTER -> {
            val start = YearMonth.of(key / QUARTER_KEY, (key % QUARTER_KEY - 1) * MONTHS_PER_QUARTER + 1)
            BudgetPeriod(start.atDay(1), start.plusMonths(MONTHS_PER_QUARTER - 1L).atEndOfMonth())
        }

        BudgetPeriodKind.YEAR -> Year.of(key).let {
            BudgetPeriod(it.atDay(1), it.atMonth(Month.DECEMBER).atEndOfMonth())
        }
    }

    operator fun plus(count: Int): BudgetSpan = when (kind) {
        BudgetPeriodKind.WEEK -> copy(key = key + count * DAYS_PER_WEEK.toInt())

        BudgetPeriodKind.MONTH -> month(yearMonthOfKey().plusMonths(count.toLong()))

        BudgetPeriodKind.QUARTER -> {
            val index = (key / QUARTER_KEY) * QUARTERS_PER_YEAR + (key % QUARTER_KEY - 1) + count
            copy(key = (index / QUARTERS_PER_YEAR) * QUARTER_KEY + index % QUARTERS_PER_YEAR + 1)
        }

        BudgetPeriodKind.YEAR -> copy(key = key + count)
    }

    operator fun minus(count: Int): BudgetSpan = plus(-count)

    /** Only spans of the same kind compare. */
    override fun compareTo(other: BudgetSpan): Int {
        require(kind == other.kind) { "Cannot compare $kind with ${other.kind}" }
        return key.compareTo(other.key)
    }

    /** "MONTH:202612", for a navigation argument. */
    override fun toString(): String = "${kind.name}:$key"

    private fun yearMonthOfKey() = YearMonth.of(key / MONTH_KEY, key % MONTH_KEY)

    companion object {
        private const val MONTH_KEY = 100
        private const val QUARTER_KEY = 10
        private const val QUARTERS_PER_YEAR = 4
        private const val MONTHS_PER_QUARTER = 3
        private const val DAYS_PER_WEEK = 7L

        fun month(month: YearMonth) = BudgetSpan(BudgetPeriodKind.MONTH, BudgetEntry.key(month))

        /** The period of [kind] that [date] is in; months start on [startDay]. */
        fun of(kind: BudgetPeriodKind, date: LocalDate, startDay: Int = 1): BudgetSpan = when (kind) {
            BudgetPeriodKind.WEEK ->
                BudgetSpan(kind, date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay().toInt())

            BudgetPeriodKind.MONTH -> month(BudgetPeriod.budgetMonthOf(date, startDay))

            BudgetPeriodKind.QUARTER -> BudgetSpan(
                kind,
                date.year * QUARTER_KEY + (date.monthValue - 1) / MONTHS_PER_QUARTER + 1
            )

            BudgetPeriodKind.YEAR -> BudgetSpan(kind, date.year)
        }

        /** Reads [toString]'s form back. */
        fun parse(value: String): BudgetSpan {
            val (kind, key) = value.split(':')
            return BudgetSpan(BudgetPeriodKind.valueOf(kind), key.toInt())
        }
    }
}
