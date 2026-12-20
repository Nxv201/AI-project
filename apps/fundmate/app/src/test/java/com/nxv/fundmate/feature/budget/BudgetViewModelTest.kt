package com.nxv.fundmate.feature.budget

import androidx.lifecycle.SavedStateHandle
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.testing.FakeLedgerRepository
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.MainDispatcherRule
import com.nxv.fundmate.testing.observeBudgets
import com.nxv.fundmate.testing.setBudget
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Spec release 2, criterion 6 (đặt ngân sách). */
class BudgetViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeLedgerRepository()

    private fun BudgetViewModel.food() = uiState.value.rows.first { it.category == Category.FOOD }

    @Test fun listsOnlyExpenseCategories() {
        val vm = BudgetViewModel(SavedStateHandle(), repository, FakeTimeProvider())
        assertTrue(vm.uiState.value.rows.isNotEmpty())
        assertTrue(vm.uiState.value.rows.none { it.category == Category.SALARY })
    }

    @Test fun ac6_1_setThreeMillion_isSaved() = runTest {
        val vm = BudgetViewModel(SavedStateHandle(), repository, FakeTimeProvider())
        vm.onEdit(vm.food())
        vm.onAmountChange("3.000.000")
        vm.onSave()

        assertEquals(listOf(Budget(Category.FOOD, 3_000_000)), repository.observeBudgets().first())
        assertEquals(3_000_000L, vm.food().amount)
        assertNull(vm.uiState.value.editing)
    }

    @Test fun ac6_2_emptyOrZero_showsErrorAndSavesNothing() = runTest {
        val vm = BudgetViewModel(SavedStateHandle(), repository, FakeTimeProvider())
        vm.onEdit(vm.food())
        vm.onSave()
        assertTrue(vm.uiState.value.showAmountError)

        vm.onAmountChange("0")
        vm.onSave()
        assertTrue(vm.uiState.value.showAmountError)

        vm.onAmountChange("abc")
        vm.onSave()
        assertTrue(vm.uiState.value.showAmountError)
        assertTrue(repository.observeBudgets().first().isEmpty())
    }

    @Test fun ac6_3_removeBudget() = runTest {
        repository.setBudget(Category.FOOD, 3_000_000)
        val vm = BudgetViewModel(SavedStateHandle(), repository, FakeTimeProvider())
        vm.onEdit(vm.food())
        assertEquals("3000000", vm.uiState.value.amountText)

        vm.onRemove()

        assertTrue(repository.observeBudgets().first().isEmpty())
        assertNull(vm.food().amount)
    }

    @Test fun openDialogSurvivesProcessDeath() {
        val handle = SavedStateHandle()
        BudgetViewModel(handle, repository, FakeTimeProvider()).apply {
            onEdit(food())
            onAmountChange("150000")
        }
        val restored = BudgetViewModel(handle, repository, FakeTimeProvider()).uiState.value
        assertEquals(Category.FOOD, restored.editing?.category)
        assertEquals("150000", restored.amountText)
    }
}
