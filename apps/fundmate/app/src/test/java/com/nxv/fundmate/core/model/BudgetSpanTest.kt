package com.nxv.fundmate.core.model

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetSpanTest {
    private val today = LocalDate.of(2026, 12, 20) // a Sunday

    @Test fun weeksRunMondayToSunday() {
        val week = BudgetSpan.of(BudgetPeriodKind.WEEK, today)
        assertEquals(BudgetPeriod(LocalDate.of(2026, 12, 14), today), week.period())
        assertEquals(BudgetPeriod(LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 27)), (week + 1).period())
    }

    @Test fun quartersAndYears_followTheCalendar() {
        val quarter = BudgetSpan.of(BudgetPeriodKind.QUARTER, today)
        assertEquals(BudgetSpan(BudgetPeriodKind.QUARTER, 20264), quarter)
        assertEquals(BudgetPeriod(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 12, 31)), quarter.period())
        assertEquals(BudgetSpan(BudgetPeriodKind.QUARTER, 20271), quarter + 1)
        assertEquals(BudgetSpan(BudgetPeriodKind.QUARTER, 20261), quarter - 3)
        assertEquals(BudgetSpan(BudgetPeriodKind.QUARTER, 20254), quarter - 4)
        assertEquals(
            BudgetPeriod(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)),
            BudgetSpan.of(BudgetPeriodKind.YEAR, today).period()
        )
    }

    @Test fun months_keepTheBudgetStartDay() {
        val month = BudgetSpan.of(BudgetPeriodKind.MONTH, today, startDay = 25)
        assertEquals(BudgetSpan.month(YearMonth.of(2026, 11)), month)
        assertEquals(BudgetPeriod(LocalDate.of(2026, 11, 25), LocalDate.of(2026, 12, 24)), month.period(25))
        assertEquals(BudgetSpan.month(YearMonth.of(2027, 1)), month + 2)
    }

    @Test fun keysGrowWithTime_andTheTextFormReadsBack() {
        for (kind in BudgetPeriodKind.entries) {
            val span = BudgetSpan.of(kind, today)
            assertTrue(span - 1 < span)
            assertTrue(span < span + 1)
            assertEquals(span, BudgetSpan.parse(span.toString()))
        }
    }
}
