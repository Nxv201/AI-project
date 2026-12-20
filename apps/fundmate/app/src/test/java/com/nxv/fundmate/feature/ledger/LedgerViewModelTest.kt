package com.nxv.fundmate.feature.ledger

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.nxv.fundmate.core.domain.BudgetAlerts
import com.nxv.fundmate.core.model.BudgetLevel
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Transfer
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletType
import com.nxv.fundmate.testing.EARLY_MONTH
import com.nxv.fundmate.testing.FakeBudgetNotifier
import com.nxv.fundmate.testing.FakeBudgetSettings
import com.nxv.fundmate.testing.FakeLedgerRepository
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.FakeWalletRepository
import com.nxv.fundmate.testing.MainDispatcherRule
import com.nxv.fundmate.testing.setBudget
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LedgerViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeLedgerRepository()
    private val wallets = FakeWalletRepository()
    private val budgetSettings = FakeBudgetSettings()
    private val today = LocalDate.of(2026, 12, 17)

    private fun tx(id: String, type: TransactionType, amount: Long, date: LocalDate = today, linked: Boolean = false) =
        Transaction(
            id = id,
            type = type,
            amount = amount,
            category = Category.defaultFor(type),
            note = "",
            date = date,
            createdAt = id.hashCode().toLong(),
            sourceContributionId = if (linked) "c-$id" else null
        )

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) = LedgerViewModel(
        handle,
        repository,
        wallets,
        budgetSettings,
        BudgetAlerts(repository, wallets, budgetSettings, FakeBudgetNotifier(), FakeTimeProvider(today)),
        FakeTimeProvider(today)
    )

    @Test fun emptyLedger_isSuccessWithZeroSummary() = runTest {
        viewModel().uiState.test {
            val state = awaitItem() as LedgerUiState.Success
            assertEquals(MonthSummary.EMPTY, state.summary)
            assertEquals(emptyList<Transaction>(), state.items)
        }
    }

    @Test fun ac1_expenseShowsInListAndNegativeBalance() = runTest {
        repository.set(tx("a", TransactionType.EXPENSE, 50_000))
        viewModel().uiState.test {
            val state = awaitItem() as LedgerUiState.Success
            assertEquals(listOf("a"), state.items.map { it.id })
            assertEquals(-50_000L, state.summary.balance)
        }
    }

    @Test fun ac3_deleteExpenseUpdatesBalance_andUndoRestores() = runTest {
        val expense = tx("e", TransactionType.EXPENSE, 50_000)
        repository.set(tx("i", TransactionType.INCOME, 100_000), expense)
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(50_000L, (awaitItem() as LedgerUiState.Success).summary.balance)

            vm.onDelete(expense)
            assertEquals(100_000L, (awaitItem() as LedgerUiState.Success).summary.balance)
            assertEquals(expense, vm.lastDeleted.value)

            vm.onUndoDelete()
            assertEquals(50_000L, (awaitItem() as LedgerUiState.Success).summary.balance)
            assertNull(vm.lastDeleted.value)
        }
    }

    @Test fun ac5_previousMonthIsExcluded() = runTest {
        repository.set(
            tx("old", TransactionType.EXPENSE, 20_000, date = LocalDate.of(2026, 11, 30)),
            tx("new", TransactionType.EXPENSE, 10_000)
        )
        viewModel().uiState.test {
            val state = awaitItem() as LedgerUiState.Success
            assertEquals(listOf("new"), state.items.map { it.id })
            assertEquals(10_000L, state.summary.expense)
        }
    }

    @Test fun linkedEntryCannotBeDeleted() = runTest {
        val linked = tx("g", TransactionType.EXPENSE, 200_000, linked = true)
        repository.set(linked)
        val vm = viewModel()
        vm.uiState.test {
            awaitItem()
            vm.onDelete(linked)
            expectNoEvents()
        }
        assertNull(vm.lastDeleted.value)
    }

    @Test fun ac4_3_previousMonth_countsOnlyThatMonth_andCannotGoPastToday() = runTest {
        repository.set(
            tx("nov", TransactionType.EXPENSE, 20_000, date = LocalDate.of(2026, 11, 30)),
            tx("dec", TransactionType.EXPENSE, 10_000)
        )
        val handle = SavedStateHandle()
        val vm = viewModel(handle)
        vm.uiState.test {
            val december = awaitItem() as LedgerUiState.Success
            assertFalse(december.canGoNext)

            vm.onPreviousMonth()
            val november = awaitItem() as LedgerUiState.Success
            assertEquals(YearMonth.of(2026, 11), november.month)
            assertEquals(listOf("nov"), november.items.map { it.id })
            assertEquals(20_000L, november.summary.expense)
            assertTrue(november.canGoNext)

            vm.onNextMonth()
            assertEquals(YearMonth.of(2026, 12), (awaitItem() as LedgerUiState.Success).month)
            vm.onNextMonth()
            expectNoEvents()
        }
        // The month on screen survives process death.
        viewModel(handle).apply { onPreviousMonth() }
        assertEquals("2026-11", handle.get<String>("month"))
    }

    @Test fun ac6_1_and_7_3_budgetShownEvenWithNoSpending_andOnlyThisMonthCounts() = runTest {
        repository.setBudget(Category.FOOD, 1_000_000)
        repository.set(tx("nov", TransactionType.EXPENSE, 950_000, date = LocalDate.of(2026, 11, 30)))
        viewModel().uiState.test {
            val budget = (awaitItem() as LedgerUiState.Success).budget!!.rows.single()
            assertEquals(Category.FOOD, budget.budget.category)
            assertEquals(0L, budget.spent)
            assertEquals(BudgetLevel.OK, budget.level)
        }
    }

    @Test fun ac7_2_overBudgetThisMonth() = runTest {
        repository.setBudget(Category.FOOD, 1_000_000)
        repository.set(tx("a", TransactionType.EXPENSE, 1_000_001))
        viewModel().uiState.test {
            val budget = (awaitItem() as LedgerUiState.Success).budget!!.rows.single()
            assertEquals(BudgetLevel.OVER, budget.level)
            assertEquals(1L, budget.overBy)
        }
    }

    /** AC22: a transfer shows with both wallet names, outside income and expense; deleting it can be undone. */
    @Test fun ac22_transferIsListedApart_andDeleteCanBeUndone() = runTest {
        wallets.set(
            Wallet(Wallet.DEFAULT_ID, "Tiền mặt", WalletType.CASH, 1_000_000),
            Wallet("bank", "Ngân hàng", WalletType.BANK, 0)
        )
        val transfer = Transfer("t", Wallet.DEFAULT_ID, "bank", 300_000, today, "", 1)
        wallets.setTransfers(transfer)
        val vm = viewModel()
        vm.uiState.test {
            val state = awaitItem() as LedgerUiState.Success
            assertEquals(listOf(TransferRow(transfer, "Tiền mặt", "Ngân hàng")), state.transfers)
            assertEquals(MonthSummary.EMPTY, state.summary)
            assertEquals(1_000_000L, state.walletsTotal)

            vm.onDeleteTransfer(transfer)
            assertTrue((awaitItem() as LedgerUiState.Success).transfers.isEmpty())
            assertEquals(transfer, vm.lastDeletedTransfer.value)

            vm.onUndoDeleteTransfer()
            assertEquals(1, (awaitItem() as LedgerUiState.Success).transfers.size)
            assertNull(vm.lastDeletedTransfer.value)
        }
    }

    /** AC40: the ledger's budget card follows the budget month that today is in. */
    @Test fun ac40_budgetCardUsesTheBudgetStartDay() = runTest {
        budgetSettings.setStartDay(20)
        repository.setBudget(Category.FOOD, 1_000_000)
        repository.set(
            Transaction("nov", TransactionType.EXPENSE, 300_000, Category.FOOD, "", LocalDate.of(2026, 11, 25), 1),
            Transaction("dec", TransactionType.EXPENSE, 100_000, Category.FOOD, "", today, 2)
        )

        viewModel().uiState.test {
            val card = (awaitItem() as LedgerUiState.Success).budget!!
            assertEquals(400_000L, card.spent)
            assertEquals(3, card.daysLeft)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun walletFilter_showsThatWalletsOwnBudget() = runTest {
        val bank = Wallet("bank", "Ngân hàng", WalletType.BANK, 0)
        wallets.set(Wallet(Wallet.DEFAULT_ID, Wallet.DEFAULT_NAME, WalletType.CASH, 0), bank)
        repository.setBudget(Category.FOOD.id, 800_000, EARLY_MONTH, bank.id)
        repository.set(
            tx("cash", TransactionType.EXPENSE, 300_000),
            tx("bank", TransactionType.EXPENSE, 200_000).copy(walletId = bank.id)
        )
        val vm = viewModel()

        vm.uiState.test {
            assertNull((awaitItem() as LedgerUiState.Success).budget)
            vm.onWalletFilter(bank.id)
            val card = (expectMostRecentItem() as LedgerUiState.Success).budget!!
            assertEquals(800_000L, card.total)
            assertEquals(200_000L, card.spent)
        }
    }

    /** AC24: picking a wallet narrows the list and the month totals to it; budgets hide while filtered. */
    @Test fun ac24_walletFilter_narrowsListAndTotals() = runTest {
        wallets.set(
            Wallet(Wallet.DEFAULT_ID, "Tiền mặt", WalletType.CASH, 0),
            Wallet("bank", "Ngân hàng", WalletType.BANK, 0)
        )
        repository.set(
            tx("cash", TransactionType.EXPENSE, 50_000),
            tx("salary", TransactionType.INCOME, 10_000_000).copy(walletId = "bank")
        )
        repository.setBudget(Category.FOOD, 1_000_000)
        val handle = SavedStateHandle()
        val vm = viewModel(handle)
        vm.uiState.test {
            val all = awaitItem() as LedgerUiState.Success
            assertEquals(2, all.items.size)
            assertEquals(listOf(Wallet.DEFAULT_ID, "bank"), all.filterWallets.map { it.id })
            assertEquals("Ngân hàng", all.walletNames["bank"])
            assertEquals(1, all.budget?.rows?.size)

            vm.onWalletFilter("bank")
            val bank = awaitItem() as LedgerUiState.Success
            assertEquals("bank", bank.walletFilter)
            assertEquals(listOf("salary"), bank.items.map { it.id })
            assertEquals(10_000_000L, bank.summary.income)
            assertEquals(0L, bank.summary.expense)
            assertNull(bank.budget)
        }
        // The filter is kept in saved state, so it survives process death.
        assertEquals("bank", handle.get<String>("walletFilter"))
    }

    @Test fun oneWallet_noFilterNorNames_andCashHintUntilDismissed() = runTest {
        wallets.set(Wallet(Wallet.DEFAULT_ID, "Tiền mặt", WalletType.CASH, 0, needsBalanceCheck = true))
        repository.set(tx("e", TransactionType.EXPENSE, 10_000))
        val vm = viewModel()
        vm.uiState.test {
            val state = awaitItem() as LedgerUiState.Success
            assertTrue(state.filterWallets.isEmpty())
            assertTrue(state.walletNames.isEmpty())
            assertTrue(state.showBalanceHint)

            vm.onBalanceHintDismiss()
            assertFalse((awaitItem() as LedgerUiState.Success).showBalanceHint)
        }
    }

    @Test fun copy_addsSameEntryOnPickedDay_andFutureIsClamped() = runTest {
        val lunch = tx("l", TransactionType.EXPENSE, 45_000).copy(note = "Cơm", category = Category.FOOD)
        repository.set(lunch)
        val vm = viewModel()

        vm.onCopy(lunch, today.minusDays(3))
        vm.onCopy(lunch, today.plusDays(5))

        assertEquals(listOf(today.minusDays(3), today), repository.added.map { it.date })
        with(repository.added.first()) {
            assertEquals(TransactionType.EXPENSE, type)
            assertEquals(45_000L, amount)
            assertEquals(Category.FOOD, category)
            assertEquals("Cơm", note)
            assertEquals(lunch.walletId, walletId)
        }
        assertEquals(today, vm.copiedTo.value)
        vm.onCopiedShown()
        assertNull(vm.copiedTo.value)
    }

    @Test fun copy_ofGroupLinkedEntry_doesNothing() = runTest {
        val linked = tx("g", TransactionType.EXPENSE, 100_000, linked = true)
        viewModel().onCopy(linked, today.minusDays(1))
        assertTrue(repository.added.isEmpty())
    }

    @Test fun copy_fromArchivedWallet_goesToDefaultWallet() = runTest {
        wallets.set(
            Wallet(Wallet.DEFAULT_ID, Wallet.DEFAULT_NAME, WalletType.CASH, 0),
            Wallet("old", "Ví cũ", WalletType.BANK, 0, archived = true)
        )
        val entry = tx("o", TransactionType.EXPENSE, 20_000).copy(walletId = "old")
        viewModel().onCopy(entry, today)
        assertEquals(Wallet.DEFAULT_ID, repository.added.single().walletId)
    }
}
