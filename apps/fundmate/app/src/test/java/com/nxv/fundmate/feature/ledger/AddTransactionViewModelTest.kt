package com.nxv.fundmate.feature.ledger

import androidx.lifecycle.SavedStateHandle
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.testing.FakeLedgerRepository
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.MainDispatcherRule
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AddTransactionViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeLedgerRepository()
    private val today = LocalDate.of(2026, 12, 17)

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) =
        AddTransactionViewModel(handle, repository, FakeTimeProvider(today))

    @Test fun defaults() {
        val state = viewModel().uiState.value
        assertEquals(TransactionType.EXPENSE, state.type)
        assertEquals(Category.FOOD, state.category)
        assertEquals(today, state.date)
        assertFalse(state.canSave)
    }

    @Test fun ac2_zeroOrEmptyAmount_showsErrorAndSavesNothing() {
        val vm = viewModel()
        vm.onSave()
        assertTrue(vm.uiState.value.showAmountError)

        vm.onAmountChange("000")
        vm.onSave()
        assertTrue(vm.uiState.value.showAmountError)
        assertTrue(repository.added.isEmpty())
    }

    @Test fun ac1_savesExpense() {
        val vm = viewModel()
        vm.onAmountChange("50.000")
        vm.onNoteChange("Phở")
        vm.onSave()

        assertEquals(
            listOf(NewTransaction(TransactionType.EXPENSE, 50_000, Category.FOOD, "Phở", today)),
            repository.added
        )
        assertTrue(vm.uiState.value.saved)
        assertFalse(vm.uiState.value.canSave)
    }

    @Test fun ac4_draftSurvivesProcessDeath() {
        val handle = SavedStateHandle()
        viewModel(handle).apply {
            onTypeChange(TransactionType.INCOME)
            onCategoryChange(Category.BONUS)
            onAmountChange("1234567")
            onNoteChange("Thưởng Tết")
            onDateChange(LocalDate.of(2026, 12, 1))
        }

        val restored = viewModel(handle).uiState.value

        assertEquals(TransactionType.INCOME, restored.type)
        assertEquals(Category.BONUS, restored.category)
        assertEquals("1234567", restored.amountText)
        assertEquals("Thưởng Tết", restored.note)
        assertEquals(LocalDate.of(2026, 12, 1), restored.date)
    }

    @Test fun changingType_resetsCategory_andRejectsOtherTypeCategory() {
        val vm = viewModel()
        vm.onTypeChange(TransactionType.INCOME)
        assertEquals(Category.SALARY, vm.uiState.value.category)
        vm.onCategoryChange(Category.FOOD)
        assertEquals(Category.SALARY, vm.uiState.value.category)
    }

    @Test fun amountIsCappedAt12Digits_andFutureDateClamped() {
        val vm = viewModel()
        vm.onAmountChange("12345678901234")
        vm.onDateChange(today.plusDays(3))
        assertEquals("123456789012", vm.uiState.value.amountText)
        assertEquals(today, vm.uiState.value.date)
    }
}
