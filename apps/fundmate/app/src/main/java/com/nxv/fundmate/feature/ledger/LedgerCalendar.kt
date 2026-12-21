package com.nxv.fundmate.feature.ledger

import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** The ledger as a list of days or as a month calendar. Remembered across launches. */
enum class LedgerViewMode { LIST, CALENDAR }

/** One cell of the month calendar: the day, whether it belongs to the month shown, and that day's totals. */
internal data class CalendarDay(
    val date: LocalDate,
    val inMonth: Boolean,
    val income: Long = 0,
    val expense: Long = 0
)

private const val DAYS_IN_WEEK = 7

/**
 * The weeks of [month], Monday to Sunday ("T2" to "CN"), as rows of seven cells. Days of the previous and next
 * month fill the first and last week, without totals. Each day of [month] carries the income and expense of
 * [items] on that day.
 */
internal fun calendarWeeks(month: YearMonth, items: List<Transaction>): List<List<CalendarDay>> {
    // Balance adjustments are left out, as in the month's totals.
    val totals = items.filter { YearMonth.from(it.date) == month && !it.category.isAdjustment }.groupBy { it.date }
    val first = month.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val last = month.atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    val days = generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.map { date ->
        val day = totals[date].orEmpty()
        CalendarDay(
            date = date,
            inMonth = YearMonth.from(date) == month,
            income = day.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
            expense = day.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        )
    }
    return days.toList().chunked(DAYS_IN_WEEK)
}

/**
 * The day the calendar selects when [month] opens: [today] on the current month, otherwise the latest day with an
 * entry, otherwise the first of the month.
 */
internal fun defaultCalendarDay(month: YearMonth, items: List<Transaction>, today: LocalDate): LocalDate = when {
    YearMonth.from(today) == month -> today
    else -> items.filter { YearMonth.from(it.date) == month }.maxOfOrNull { it.date } ?: month.atDay(1)
}
