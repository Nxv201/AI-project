package com.nxv.fundmate.feature.budget

import androidx.lifecycle.SavedStateHandle
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.BudgetPeriodKind
import com.nxv.fundmate.core.model.BudgetSpan
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletType
import com.nxv.fundmate.testing.EARLY_MONTH
import com.nxv.fundmate.testing.FakeBudgetSettings
import com.nxv.fundmate.testing.FakeLedgerRepository
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.FakeWalletRepository
import com.nxv.fundmate.testing.MainDispatcherRule
import com.nxv.fundmate.testing.observeBudgets
import com.nxv.fundmate.testing.setBudget
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Budgets screen: overview, create / edit sheet (spec release 2 criterion 6, AC34-AC37). */
class BudgetViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeLedgerRepository()
    private val settings = FakeBudgetSettings()
    private val wallets = FakeWalletRepository()
    private val today = LocalDate.of(2026, 12, 20)
    private val dec = YearMonth.of(2026, 12)
    private val jan = YearMonth.of(2027, 1)

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) =
        BudgetViewModel(handle, repository, settings, wallets, FakeTimeProvider(today))

    private fun spend(id: String, amount: Long, date: LocalDate = today, category: Category = Category.FOOD) =
        Transaction(id, TransactionType.EXPENSE, amount, category, "", date, 1)

    private fun BudgetViewModel.choice(id: String) = uiState.value.editor!!.choices.first { it.id == id }

    @Test fun ac34_overviewOfThisMonth() = runTest {
        repository.setBudget(Category.FOOD, 5_000_000)
        repository.setBudget(Category.GROUP_FUND, 3_000_000)
        repository.set(spend("a", 3_500_000), spend("b", 2_500_000, category = Category.GROUP_FUND))

        val overview = viewModel().uiState.value.overview!!

        assertEquals(8_000_000L, overview.total)
        assertEquals(2_000_000L, overview.canSpend)
        assertEquals(12, overview.daysLeft)
    }

    @Test fun editorListsExpenseCategories_withTheOverallFirst() {
        val vm = viewModel()
        vm.onCreate()

        val choices = vm.uiState.value.editor!!.choices
        assertEquals(Budget.ALL_EXPENSES_ID, choices.first().id)
        assertTrue(choices.none { it.category?.type == TransactionType.INCOME })
        assertTrue(choices.none { it.category?.isAdjustment == true })
    }

    /** AC36: a category that already has a limit this month is taken and cannot be picked. */
    @Test fun ac36_categoryWithALimit_isTaken() = runTest {
        repository.setBudget(Category.FOOD, 1_000_000)
        val vm = viewModel()
        vm.onCreate()

        assertTrue(vm.choice(Category.FOOD.id).taken)
        vm.onSelect(vm.choice(Category.FOOD.id))
        assertNull(vm.uiState.value.editor!!.selectedId)
    }

    @Test fun ac6_1_createThreeMillion_isSavedFromThisMonth() = runTest {
        val vm = viewModel()
        vm.onCreate()
        vm.onSelect(vm.choice(Category.FOOD.id))
        vm.onAmountChange("3.000.000")
        vm.onSave()

        assertEquals(listOf(Budget(Category.FOOD, 3_000_000)), repository.observeBudgets(dec).first().categories)
        assertTrue(repository.observeBudgets(YearMonth.of(2026, 11)).first().isEmpty)
        assertNull(vm.uiState.value.editor)
    }

    /** AC37: "Tháng sau" leaves this month alone. */
    @Test fun ac37_fromNextMonth() = runTest {
        val vm = viewModel()
        vm.onCreate()
        vm.onSelect(vm.choice(Budget.ALL_EXPENSES_ID))
        vm.onAmountChange("10000000")
        vm.onFromNextMonthChange(true)
        vm.onSave()

        assertNull(repository.observeBudgets(dec).first().overall)
        assertEquals(10_000_000L, repository.observeBudgets(jan).first().overall)
    }

    @Test fun ac6_2_noCategoryOrNoAmount_showsErrorsAndSavesNothing() = runTest {
        val vm = viewModel()
        vm.onCreate()
        vm.onSave()
        assertTrue(vm.uiState.value.editor!!.showCategoryError)
        assertTrue(vm.uiState.value.editor!!.showAmountError)

        vm.onSelect(vm.choice(Category.FOOD.id))
        vm.onAmountChange("0")
        vm.onSave()
        assertFalse(vm.uiState.value.editor!!.showCategoryError)
        assertTrue(vm.uiState.value.editor!!.showAmountError)
        assertTrue(repository.observeBudgets(dec).first().isEmpty)
    }

    @Test fun editOpensWithTheLimit_andOnlyThatCategory() = runTest {
        repository.setBudget(Category.FOOD, 3_000_000)
        val vm = viewModel()
        vm.onEdit(Category.FOOD.id)

        val editor = vm.uiState.value.editor!!
        assertEquals("3000000", editor.amountText)
        assertEquals(listOf(Category.FOOD.id), editor.choices.map { it.id })
        assertEquals(Category.FOOD.id, editor.selectedId)
    }

    @Test fun ac6_3_remove_thenUndo() = runTest {
        repository.setBudget(Category.FOOD, 3_000_000)
        val vm = viewModel()

        vm.onRemove(Category.FOOD.id)
        assertTrue(repository.observeBudgets(dec).first().isEmpty)
        assertEquals(Category.FOOD, vm.lastRemoved.value?.category)

        vm.onUndoRemove()
        assertEquals(3_000_000L, repository.observeBudgets(dec).first().categories.single().amount)
        assertNull(vm.lastRemoved.value)
    }

    @Test fun suggestion_isTheAverageOfTheThreeMonthsBefore() = runTest {
        repository.set(
            spend("sep", 900_000, LocalDate.of(2026, 9, 5)),
            spend("oct", 600_000, LocalDate.of(2026, 10, 5)),
            spend("nov", 1_050_500, LocalDate.of(2026, 11, 5)),
            spend("aug", 9_000_000, LocalDate.of(2026, 8, 5))
        )
        val vm = viewModel()
        vm.onCreate()
        assertNull(vm.uiState.value.editor!!.suggestion)

        vm.onSelect(vm.choice(Category.FOOD.id))
        assertEquals(850_000L, vm.uiState.value.editor!!.suggestion)
        vm.onUseSuggestion()
        assertEquals("850000", vm.uiState.value.editor!!.amountText)
    }

    @Test fun pastMonths_areReadOnly_andNextMonthIsTheLastOne() {
        val vm = viewModel()
        vm.onPreviousMonth()
        assertFalse(vm.uiState.value.canEdit)
        vm.onCreate()
        assertNull(vm.uiState.value.editor)

        vm.onNextMonth()
        vm.onNextMonth()
        assertEquals(jan, vm.uiState.value.month)
        assertFalse(vm.uiState.value.canGoNext)
        vm.onNextMonth()
        assertEquals(jan, vm.uiState.value.month)
        vm.onCreate()
        assertFalse(vm.uiState.value.editor!!.canPickNextMonth)
    }

    @Test fun monthAndOpenSheetSurviveProcessDeath() {
        val handle = SavedStateHandle()
        viewModel(handle).apply {
            onNextMonth()
            onCreate()
            onSelect(choice(Category.FOOD.id))
            onAmountChange("150000")
        }
        val restored = viewModel(handle).uiState.value
        assertEquals(jan, restored.month)
        assertEquals(Category.FOOD.id, restored.editor?.selectedId)
        assertEquals("150000", restored.editor?.amountText)
    }

    /** AC39: with budget months starting on the 5th, the 3rd of December is in the November budget. */
    @Test fun ac39_startDay_countsSpendingFromThatDay() = runTest {
        settings.setStartDay(5)
        repository.setBudget(Category.FOOD, 1_000_000)
        val early = LocalDate.of(2026, 12, 3)
        repository.set(
            spend("before", 500_000, LocalDate.of(2026, 11, 4)),
            spend("start", 200_000, LocalDate.of(2026, 11, 5)),
            spend("now", 100_000, early)
        )

        val state = BudgetViewModel(
            SavedStateHandle(),
            repository,
            settings,
            wallets,
            FakeTimeProvider(early)
        ).uiState.value

        assertEquals(YearMonth.of(2026, 11), state.month)
        assertEquals(5, state.startDay)
        assertEquals(300_000L, state.overview!!.spent)
        assertEquals(2, state.overview.daysLeft)
        assertEquals(LocalDate.of(2026, 12, 4), state.overview.period.end)
    }

    @Test fun changingTheStartDay_goesBackToTheMonthTodayIsIn() = runTest {
        val vm = viewModel()
        vm.onPreviousMonth()

        vm.onStartDayChange(25)

        // The 20th is before the 25th, so today is still in the budget month that began on 25 November.
        assertEquals(25, settings.startDay.value)
        assertEquals(YearMonth.of(2026, 11), vm.uiState.value.month)
        assertEquals(LocalDate.of(2026, 11, 25), vm.uiState.value.overview!!.period.start)
        assertTrue(vm.uiState.value.canEdit)
    }

    @Test fun startDayOutOfRange_isIgnored() {
        viewModel().onStartDayChange(29)
        assertEquals(1, settings.startDay.value)
    }

    private val bank = Wallet("bank", "Ngân hàng", WalletType.BANK, 0)
    private val cash = Wallet(Wallet.DEFAULT_ID, Wallet.DEFAULT_NAME, WalletType.CASH, 0)

    @Test fun oneWallet_showsNoWalletPicker() {
        assertTrue(viewModel().uiState.value.wallets.isEmpty())
    }

    /** AC41: a wallet's limits count only that wallet's spending and stay apart from "Tất cả ví". */
    @Test fun ac41_walletBudget_countsOnlyThatWallet() = runTest {
        wallets.set(cash, bank)
        repository.setBudget(Category.FOOD.id, 2_000_000, EARLY_MONTH, walletId = bank.id)
        repository.set(
            spend("cash", 300_000),
            spend("bank", 500_000).copy(walletId = bank.id)
        )
        val vm = viewModel()
        assertEquals(listOf(cash, bank), vm.uiState.value.wallets)
        assertTrue(vm.uiState.value.overview!!.isEmpty)

        vm.onWalletChange(bank.id)

        val overview = vm.uiState.value.overview!!
        assertEquals(bank.id, vm.uiState.value.walletId)
        assertEquals(2_000_000L, overview.total)
        assertEquals(500_000L, overview.spent)
    }

    @Test fun createInAWallet_savesTheLimitForThatWallet() = runTest {
        wallets.set(cash, bank)
        val vm = viewModel()
        vm.onWalletChange(bank.id)
        vm.onCreate()
        vm.onSelect(vm.choice(Category.FOOD.id))
        vm.onAmountChange("700000")
        vm.onSave()

        assertEquals(700_000L, repository.observeBudgets(dec, bank.id).first().categories.single().amount)
        assertTrue(repository.observeBudgets(dec).first().isEmpty)
    }

    @Test fun archivedWallet_fallsBackToAllWallets() = runTest {
        wallets.set(cash, bank)
        val vm = viewModel()
        vm.onWalletChange(bank.id)
        wallets.set(cash, bank.copy(archived = true))

        assertNull(vm.uiState.value.walletId)
        assertTrue(vm.uiState.value.wallets.isEmpty())
    }

    @Test fun rollover_editShowsTheLimitAsSet_andKeepsTheSwitch() = runTest {
        repository.setBudget(Category.FOOD.id, 1_000_000, YearMonth.of(2026, 11), rollover = true)
        repository.set(spend("nov", 600_000, LocalDate.of(2026, 11, 10)))
        val vm = viewModel()
        assertEquals(1_400_000L, vm.uiState.value.overview!!.rows.single().budget.amount)

        vm.onEdit(Category.FOOD.id)

        assertEquals("1000000", vm.uiState.value.editor!!.amountText)
        assertTrue(vm.uiState.value.editor!!.rollover)
    }

    @Test fun createWithRollover_savesIt() = runTest {
        val vm = viewModel()
        vm.onCreate()
        vm.onSelect(vm.choice(Category.FOOD.id))
        vm.onAmountChange("500000")
        vm.onRolloverChange(true)
        vm.onSave()

        assertTrue(Category.FOOD.id in repository.observeBudgets(dec).first().rollover)
    }

    @Test fun undoRemove_restoresTheLimitAsSet() = runTest {
        repository.setBudget(Category.FOOD.id, 1_000_000, YearMonth.of(2026, 11), rollover = true)
        repository.set(spend("nov", 600_000, LocalDate.of(2026, 11, 10)))
        val vm = viewModel()

        vm.onRemove(Category.FOOD.id)
        vm.onUndoRemove()

        val restored = repository.observeBudgets(dec).first()
        assertEquals(1_400_000L, restored.categories.single().amount)
        assertTrue(Category.FOOD.id in restored.rollover)
    }

    @Test fun alertsSwitch_isSavedInTheSettings() = runTest {
        val vm = viewModel()
        assertTrue(vm.uiState.value.alertsEnabled)
        vm.onAlertsChange(false)
        assertFalse(settings.alertsEnabled.value)
        assertFalse(vm.uiState.value.alertsEnabled)
    }

    /** AC44: each kind of period keeps its own limits; the week on screen runs Monday to Sunday. */
    @Test fun ac44_weeklyBudget_keepsItsOwnLimits() = runTest {
        repository.setBudget(Category.FOOD, 5_000_000)
        repository.set(spend("sun", 300_000), spend("mon", 100_000, LocalDate.of(2026, 12, 14)))
        val vm = viewModel()

        vm.onKindChange(BudgetPeriodKind.WEEK)
        val week = BudgetSpan.of(BudgetPeriodKind.WEEK, today)
        assertEquals(week, vm.uiState.value.span)
        assertTrue(vm.uiState.value.overview!!.isEmpty)

        vm.onCreate()
        vm.onSelect(vm.choice(Category.FOOD.id))
        vm.onAmountChange("1000000")
        vm.onSave()

        val overview = vm.uiState.value.overview!!
        assertEquals(1_000_000L, overview.total)
        assertEquals(400_000L, overview.spent)
        assertEquals(1, overview.daysLeft)
        assertEquals(5_000_000L, repository.observeBudgets(dec).first().categories.single().amount)
    }

    @Test fun weeks_stepByOne_andTheKindSurvivesProcessDeath() {
        val handle = SavedStateHandle()
        viewModel(handle).apply {
            onKindChange(BudgetPeriodKind.QUARTER)
            onNextMonth()
        }
        val restored = viewModel(handle).uiState.value
        assertEquals(BudgetSpan(BudgetPeriodKind.QUARTER, 20271), restored.span)
        assertFalse(restored.canGoNext)

        val vm = viewModel(handle)
        vm.onKindChange(BudgetPeriodKind.YEAR)
        vm.onPreviousMonth()
        assertEquals(BudgetSpan(BudgetPeriodKind.YEAR, 2025), vm.uiState.value.span)
        assertFalse(vm.uiState.value.canEdit)
    }

    @Test fun monthSavedByAnOlderVersion_stillReads() {
        val restored = viewModel(SavedStateHandle(mapOf("month" to "2026-11"))).uiState.value
        assertEquals(YearMonth.of(2026, 11), restored.month)
    }
}
