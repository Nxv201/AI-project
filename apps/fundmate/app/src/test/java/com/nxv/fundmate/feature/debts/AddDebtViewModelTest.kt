package com.nxv.fundmate.feature.debts

import androidx.lifecycle.SavedStateHandle
import com.nxv.fundmate.core.model.DebtDirection
import com.nxv.fundmate.testing.FakeDebtRepository
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.MainDispatcherRule
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AddDebtViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeDebtRepository()
    private val today = LocalDate.of(2026, 12, 17)

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) =
        AddDebtViewModel(handle, repository, FakeTimeProvider(today))

    @Test fun ac9_2_borrowFromBinh_isSaved() = runTest {
        val vm = viewModel()
        vm.onDirectionChange(DebtDirection.BORROWED)
        vm.onPersonChange(" Bình ")
        vm.onAmountChange("1.000.000")
        vm.onSave()

        val debt = repository.observeDebts().first().single()
        assertEquals("Bình", debt.person)
        assertEquals(DebtDirection.BORROWED, debt.direction)
        assertEquals(1_000_000L, debt.amount)
        assertTrue(vm.uiState.value.saved)
    }

    @Test fun ac9_3_blankNameOrZeroAmount_showsErrorsAndSavesNothing() = runTest {
        val vm = viewModel()
        vm.onSave()
        assertTrue(vm.uiState.value.personError)
        assertTrue(vm.uiState.value.amountError)

        vm.onPersonChange("An")
        vm.onAmountChange("0")
        vm.onSave()
        assertTrue(vm.uiState.value.amountError)
        assertTrue(repository.observeDebts().first().isEmpty())
    }

    @Test fun draftSurvivesProcessDeath() {
        val handle = SavedStateHandle()
        viewModel(handle).apply {
            onDirectionChange(DebtDirection.BORROWED)
            onPersonChange("Chi")
            onAmountChange("50000")
        }
        val restored = viewModel(handle).uiState.value
        assertEquals(DebtDirection.BORROWED, restored.direction)
        assertEquals("Chi", restored.person)
        assertEquals("50000", restored.amountText)
    }
}
