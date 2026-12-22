package com.nxv.fundmate.core.domain

import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.BudgetPeriodKind
import com.nxv.fundmate.core.model.BudgetSpan
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletType
import com.nxv.fundmate.testing.EARLY_MONTH
import com.nxv.fundmate.testing.FakeBudgetNotifier
import com.nxv.fundmate.testing.FakeBudgetSettings
import com.nxv.fundmate.testing.FakeLedgerRepository
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.FakeWalletRepository
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetAlertsTest {
    private val repository = FakeLedgerRepository()
    private val wallets = FakeWalletRepository()
    private val settings = FakeBudgetSettings()
    private val notifier = FakeBudgetNotifier()
    private val today = LocalDate.of(2026, 12, 20)
    private val alerts = BudgetAlerts(repository, wallets, settings, notifier, FakeTimeProvider(today))
    private val bank = Wallet("bank", "Ngân hàng", WalletType.BANK, 0)

    private fun spend(id: String, amount: Long, wallet: String = Wallet.DEFAULT_ID) =
        Transaction(id, TransactionType.EXPENSE, amount, Category.FOOD, "", today, 1, walletId = wallet)

    @Test fun overallAndWalletLimits_eachAlertOnce() = runTest {
        wallets.set(Wallet(Wallet.DEFAULT_ID, Wallet.DEFAULT_NAME, WalletType.CASH, 0), bank)
        repository.setBudget(Budget.ALL_EXPENSES_ID, 1_000_000, EARLY_MONTH)
        repository.setBudget(Category.FOOD.id, 300_000, EARLY_MONTH, bank.id)
        repository.set(spend("a", 900_000))

        alerts.watch(today, bank.id) { repository.set(spend("a", 900_000), spend("b", 400_000, bank.id)) }

        assertEquals(
            setOf(Budget.ALL_EXPENSES_ID to null, Category.FOOD.id to "Ngân hàng"),
            notifier.sent.map { it.categoryId to it.walletName }.toSet()
        )
    }

    @Test fun alreadyOverBefore_staysQuiet() = runTest {
        repository.setBudget(Category.FOOD.id, 100_000, EARLY_MONTH)
        repository.set(spend("a", 200_000))

        alerts.watch(today, Wallet.DEFAULT_ID) { repository.set(spend("a", 200_000), spend("b", 1)) }

        assertTrue(notifier.sent.isEmpty())
    }

    @Test fun budgetMonthStartingLater_countsFromThatDay() = runTest {
        settings.setStartDay(25)
        repository.setBudget(Category.FOOD.id, 100_000, EARLY_MONTH)
        // 24/11 is in the budget month before (25/10-24/11), so it does not count.
        repository.set(spend("old", 90_000).copy(date = LocalDate.of(2026, 11, 24)))

        alerts.watch(today, Wallet.DEFAULT_ID) {
            repository.set(spend("old", 90_000).copy(date = LocalDate.of(2026, 11, 24)), spend("b", 50_000))
        }

        assertTrue(notifier.sent.isEmpty())
    }

    /** A weekly limit alerts on its own, and says it is weekly. */
    @Test fun weeklyLimit_alertsWithItsKind() = runTest {
        repository.setBudget(Category.FOOD.id, 100_000, BudgetSpan.of(BudgetPeriodKind.WEEK, today), null, false)
        repository.setBudget(Category.FOOD.id, 1_000_000, EARLY_MONTH)

        alerts.watch(today, Wallet.DEFAULT_ID) { repository.set(spend("a", 150_000)) }

        assertEquals(listOf(BudgetPeriodKind.WEEK), notifier.sent.map { it.kind })
    }

    @Test fun lastWeek_staysQuiet() = runTest {
        repository.setBudget(Category.FOOD.id, 100_000, BudgetSpan.of(BudgetPeriodKind.WEEK, today) - 1, null, false)
        val lastWeek = today.minusDays(7)

        alerts.watch(lastWeek, Wallet.DEFAULT_ID) { repository.set(spend("a", 150_000).copy(date = lastWeek)) }

        assertTrue(notifier.sent.isEmpty())
    }

    @Test fun withoutLimits_readsNoSpending() = runTest {
        alerts.watch(today, Wallet.DEFAULT_ID) { repository.set(spend("a", 400_000)) }

        assertEquals(0, repository.spendingReads)
        assertTrue(notifier.sent.isEmpty())
    }

    @Test fun whenNotificationsAreBlocked_savesWithoutReadingSpending() = runTest {
        notifier.canNotify = false
        repository.setBudget(Category.FOOD.id, 100_000, EARLY_MONTH)

        val saved = alerts.watch(today, Wallet.DEFAULT_ID) {
            repository.set(spend("a", 400_000))
            "saved"
        }

        assertEquals("saved", saved)
        assertEquals(0, repository.spendingReads)
        assertTrue(notifier.sent.isEmpty())
    }

    /** One monthly limit: the month is read before and after the save, the other kinds not at all. */
    @Test fun onlyPeriodsWithALimit_areRead() = runTest {
        repository.setBudget(Category.FOOD.id, 100_000, EARLY_MONTH)

        alerts.watch(today, Wallet.DEFAULT_ID) { repository.set(spend("a", 150_000)) }

        assertEquals(2, repository.spendingReads)
        assertEquals(listOf(150_000L to 100_000L), notifier.sent.map { it.spent to it.limit })
    }

    /** Moving an expense from last month to today adds to both today's spending and what last month leaves. */
    @Test fun rollover_countsWhatIsCarriedAfterTheSave() = runTest {
        repository.setBudget(Category.FOOD.id, 100_000, YearMonth.of(2026, 11), rollover = true)
        val old = spend("a", 100_000).copy(date = LocalDate.of(2026, 11, 10))
        repository.set(old)

        alerts.watch(today, Wallet.DEFAULT_ID) { repository.set(old.copy(date = today, amount = 150_000)) }

        assertTrue(notifier.sent.isEmpty())
    }
}
