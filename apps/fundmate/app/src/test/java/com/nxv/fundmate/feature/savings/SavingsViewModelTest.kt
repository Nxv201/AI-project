package com.nxv.fundmate.feature.savings

import androidx.lifecycle.SavedStateHandle
import com.nxv.fundmate.testing.FakeSavingsRepository
import com.nxv.fundmate.testing.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Release 4 criteria AC13-AC15 (see docs/plans/2026-12-17-personal-release-4.md). */
class SavingsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeSavingsRepository()

    private fun SavingsViewModel.createCar() {
        onCreateClick()
        onNameChange("Mua xe")
        onTargetChange("20.000.000")
        onCreate()
    }

    @Test fun ac13_1_createGoal_startsAtZero() = runTest {
        val vm = SavingsViewModel(SavedStateHandle(), repository)
        vm.createCar()

        val goal = vm.uiState.value.goals.single()
        assertEquals("Mua xe", goal.name)
        assertEquals(0L, goal.saved)
        assertEquals(20_000_000L, goal.target)
        assertFalse(vm.uiState.value.creating)
    }

    @Test fun ac13_2_blankNameOrZeroTarget_showsErrors() = runTest {
        val vm = SavingsViewModel(SavedStateHandle(), repository)
        vm.onCreateClick()
        vm.onCreate()
        assertTrue(vm.uiState.value.nameError)
        assertTrue(vm.uiState.value.targetError)

        vm.onNameChange("Mua xe")
        vm.onTargetChange("0")
        vm.onCreate()
        assertTrue(vm.uiState.value.targetError)
        assertTrue(repository.observeGoals().first().isEmpty())
    }

    @Test fun ac14_depositWithdrawAndReach() = runTest {
        val vm = SavingsViewModel(SavedStateHandle(), repository)
        vm.createCar()

        vm.onSelect(vm.uiState.value.goals.single())
        vm.onAmountChange("5000000")
        vm.onDeposit()
        with(vm.uiState.value.goals.single()) {
            assertEquals(5_000_000L, saved)
            assertEquals(15_000_000L, left)
            assertEquals(25, percent)
        }
        assertNull(vm.uiState.value.selected)

        // AC14.2: cannot take out more than is saved.
        vm.onSelect(vm.uiState.value.goals.single())
        vm.onAmountChange("5000001")
        vm.onWithdraw()
        assertTrue(vm.uiState.value.showAmountError)
        vm.onAmountChange("1000000")
        vm.onWithdraw()
        assertEquals(4_000_000L, vm.uiState.value.goals.single().saved)

        // AC14.3
        vm.onSelect(vm.uiState.value.goals.single())
        vm.onAmountChange("16000000")
        vm.onDeposit()
        assertTrue(vm.uiState.value.goals.single().isReached)
    }

    @Test fun ac15_deleteNeedsConfirmation() = runTest {
        val vm = SavingsViewModel(SavedStateHandle(), repository)
        vm.createCar()
        vm.onSelect(vm.uiState.value.goals.single())
        vm.onDeleteRequest()
        assertTrue(vm.uiState.value.confirmDelete)
        assertEquals(1, repository.observeGoals().first().size)

        vm.onDeleteConfirm()
        assertTrue(repository.observeGoals().first().isEmpty())
    }

    @Test fun dialogsSurviveProcessDeath() {
        val handle = SavedStateHandle()
        SavingsViewModel(handle, repository).apply {
            onCreateClick()
            onNameChange("Du lịch")
            onTargetChange("5000000")
        }
        val restored = SavingsViewModel(handle, repository).uiState.value
        assertTrue(restored.creating)
        assertEquals("Du lịch", restored.newName)
        assertEquals("5000000", restored.newTargetText)
    }
}
