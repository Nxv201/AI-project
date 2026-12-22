package com.nxv.fundmate.core.model

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Cộng dồn phần dư": what is left of a month is added to the next one (AC42). */
class BudgetCarryTest {
    private val oct = YearMonth.of(2026, 10)
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)
    private val categories = listOf(Category.FOOD, Category.GROUP_FUND)

    private fun entry(month: YearMonth, amount: Long, rollover: Boolean = true, id: String = Category.FOOD.id) =
        BudgetEntry(id, BudgetEntry.key(month), amount, rollover = rollover)

    private fun spend(date: LocalDate, amount: Long, category: Category = Category.FOOD, wallet: String = "cash") =
        Transaction("t$date$amount", TransactionType.EXPENSE, amount, category, "", date, 1, walletId = wallet)

    private fun budgets(
        entries: List<BudgetEntry>,
        history: List<Transaction>,
        walletId: String? = null,
        startDay: Int = 1
    ) = BudgetCarry.monthBudgets(entries, categories, dec, walletId, startDay, history)

    @Test fun ac42_leftoverOfLastMonthIsAdded() {
        val result = budgets(listOf(entry(nov, 1_000_000)), listOf(spend(nov.atDay(10), 700_000)))

        assertEquals(listOf(Budget(Category.FOOD, 1_300_000)), result.categories)
        assertEquals(mapOf(Category.FOOD.id to 300_000L), result.carried)
        assertTrue(Category.FOOD.id in result.rollover)
        assertEquals(1_000_000L, result.baseAmount(Category.FOOD.id, 1_300_000))
    }

    @Test fun leftoverChainsOverSeveralMonths() {
        val result = budgets(
            listOf(entry(oct, 1_000_000)),
            listOf(spend(oct.atDay(3), 200_000), spend(nov.atDay(3), 1_500_000))
        )

        // October leaves 800.000, so November has 1.800.000 and leaves 300.000 for December.
        assertEquals(1_300_000L, result.categories.single().amount)
    }

    @Test fun overspendIsNotCarried() {
        val result = budgets(listOf(entry(nov, 1_000_000)), listOf(spend(nov.atDay(10), 1_200_000)))

        assertEquals(1_000_000L, result.categories.single().amount)
        assertTrue(result.carried.isEmpty())
    }

    @Test fun withoutRollover_nothingIsCarried() {
        val result = budgets(listOf(entry(nov, 1_000_000, rollover = false)), emptyList())

        assertEquals(1_000_000L, result.categories.single().amount)
        assertTrue(result.rollover.isEmpty())
    }

    @Test fun noLimitLastMonth_nothingIsCarried() {
        val result = budgets(listOf(entry(dec, 1_000_000)), emptyList())

        assertEquals(1_000_000L, result.categories.single().amount)
    }

    @Test fun overallLimit_carriesAllSpending_butNotAdjustments() {
        val result = budgets(
            listOf(entry(nov, 5_000_000, id = Budget.ALL_EXPENSES_ID)),
            listOf(
                spend(nov.atDay(2), 1_000_000),
                spend(nov.atDay(3), 1_000_000, Category.GROUP_FUND),
                spend(nov.atDay(4), 2_500_000, Category.ADJUSTMENT_OUT)
            )
        )

        assertEquals(8_000_000L, result.overall)
    }

    @Test fun walletLimits_countOnlyThatWallet() {
        val bank = BudgetEntry(Category.FOOD.id, BudgetEntry.key(nov), 1_000_000, walletId = "bank", rollover = true)
        val result = budgets(
            listOf(bank),
            listOf(spend(nov.atDay(2), 400_000, wallet = "bank"), spend(nov.atDay(3), 500_000)),
            walletId = "bank"
        )

        assertEquals(1_600_000L, result.categories.single().amount)
        assertNull(budgets(listOf(bank), emptyList()).categories.firstOrNull())
    }

    @Test fun budgetMonthsStartingLater_useTheirOwnDays() {
        // With day 5 the November budget runs 5/11-4/12, so spending on 3/12 counts in November.
        val result = budgets(
            listOf(entry(nov, 1_000_000)),
            listOf(spend(LocalDate.of(2026, 12, 3), 600_000), spend(LocalDate.of(2026, 11, 4), 900_000)),
            startDay = 5
        )

        assertEquals(1_400_000L, result.categories.single().amount)
    }

    @Test fun chainStopsAfterTwelveMonths() {
        val start = dec.minusMonths(20)
        val result = budgets(listOf(entry(start, 100_000)), emptyList())

        // Twelve months of 100.000 left over at most, on top of December's own limit.
        assertEquals(100_000L * (BudgetCarry.MAX_MONTHS + 1), result.categories.single().amount)
    }

    private fun historyLength(vararg entries: BudgetEntry) =
        BudgetCarry.historyLength(entries.toList(), BudgetSpan.month(dec), null)

    @Test fun historyLength_isZeroWithoutRolloverOrLimit() {
        assertEquals(0, historyLength())
        assertEquals(0, historyLength(entry(oct, 1_000_000, rollover = false)))
        // Set this month: there is no earlier limit to carry from.
        assertEquals(0, historyLength(entry(dec, 1_000_000)))
    }

    @Test fun historyLength_goesBackToTheFirstPeriodThatCarries() {
        assertEquals(2, historyLength(entry(oct, 1_000_000)))
        // November does not take anything from October, but its own leftover still goes to December.
        assertEquals(
            1,
            historyLength(entry(oct, 1_000_000), entry(nov, 1_000_000, rollover = false), entry(dec, 1_000_000))
        )
        assertEquals(2, historyLength(entry(nov, 1_000_000), entry(oct, 1_000_000, id = Category.GROUP_FUND.id)))
        assertEquals(BudgetCarry.MAX_MONTHS, historyLength(entry(YearMonth.of(2020, 1), 1_000_000)))
    }
}
