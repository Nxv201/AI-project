package com.nxv.fundmate.feature.budget

import androidx.lifecycle.SavedStateHandle
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.testing.EARLY_MONTH
import com.nxv.fundmate.testing.FakeBudgetSettings
import com.nxv.fundmate.testing.FakeLedgerRepository
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.MainDispatcherRule
import com.nxv.fundmate.testing.setBudget
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class BudgetDetailViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeLedgerRepository()
    private val settings = FakeBudgetSettings()
    private val today = LocalDate.of(2026, 12, 20)

    private fun viewModel(categoryId: String, month: String = "2026-12") = BudgetDetailViewModel(
        SavedStateHandle(
            mapOf(BudgetDetailViewModel.KEY_CATEGORY_ID to categoryId, BudgetDetailViewModel.KEY_MONTH to month)
        ),
        repository,
        settings,
        FakeTimeProvider(today)
    )

    private fun spend(id: String, amount: Long, category: Category = Category.FOOD) =
        Transaction(id, TransactionType.EXPENSE, amount, category, "", today, 1)

    @Test fun ac38_categoryDetail() = runTest {
        repository.setBudget(Category.FOOD, 5_000_000)
        repository.set(spend("a", 3_100_000), spend("b", 900_000, Category.GROUP_FUND))

        val state = viewModel(Category.FOOD.id).uiState.value

        assertEquals(Category.FOOD, state.category)
        assertEquals(5_000_000L, state.detail!!.limit)
        assertEquals(158_333L, state.detail.pace.dailySafe)
        assertEquals(4_805_000L, state.detail.pace.projected)
        assertEquals(listOf("a"), state.detail.items.map { it.id })
    }

    @Test fun overallDetail_usesTheOverallLimit_andAllSpending() = runTest {
        repository.setBudget(Budget.ALL_EXPENSES_ID, 10_000_000, EARLY_MONTH)
        repository.set(spend("a", 3_100_000), spend("b", 900_000, Category.GROUP_FUND))

        val state = viewModel(Budget.ALL_EXPENSES_ID).uiState.value

        assertNull(state.category)
        assertEquals(10_000_000L, state.detail!!.limit)
        assertEquals(4_000_000L, state.detail.spent)
    }

    @Test fun limitRemovedThisMonth_stillShowsSpending() = runTest {
        repository.setBudget(Category.FOOD, 5_000_000)
        repository.removeBudget(Category.FOOD.id, YearMonth.of(2026, 12))
        repository.set(spend("a", 300_000))

        val detail = viewModel(Category.FOOD.id).uiState.value.detail!!

        assertNull(detail.limit)
        assertEquals(300_000L, detail.spent)
    }

    @Test fun readsTheMonthFromTheRoute() = runTest {
        repository.setBudget(Category.FOOD, 5_000_000)

        val state = viewModel(Category.FOOD.id, month = "2026-11").uiState.value

        assertEquals(YearMonth.of(2026, 11), state.month)
        assertEquals(30, state.detail!!.cumulative.size)
    }
}
