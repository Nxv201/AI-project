package com.nxv.fundmate.feature.wallets

import androidx.lifecycle.SavedStateHandle
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletRuleException.Reason
import com.nxv.fundmate.core.model.WalletType
import com.nxv.fundmate.testing.FakeWalletRepository
import com.nxv.fundmate.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class WalletsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeWalletRepository()

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) = WalletsViewModel(handle, repository)

    @Test fun addWallet_withNegativeBalance() {
        val vm = viewModel()
        vm.onAddClick()
        vm.onNameChange("Thẻ tín dụng")
        vm.onTypeChange(WalletType.OTHER)
        vm.onBalanceChange("2.000.000")
        vm.onNegativeChange(true)
        vm.onExcludeChange(true)
        vm.onSave()

        val added = vm.uiState.value.active.last()
        assertEquals("Thẻ tín dụng", added.wallet.name)
        assertEquals(-2_000_000L, added.balance)
        assertTrue(added.wallet.excludeFromTotal)
        assertNull(vm.uiState.value.editor)
        // AC19: an excluded wallet is not in the total.
        assertEquals(0L, vm.uiState.value.total)
    }

    @Test fun blankName_showsErrorAndSavesNothing() {
        val vm = viewModel()
        vm.onAddClick()
        vm.onSave()

        assertTrue(vm.uiState.value.editor!!.nameError)
        assertEquals(1, vm.uiState.value.active.size)
    }

    @Test fun ruleError_keepsDialogOpen_andShowsReason() {
        val vm = viewModel()
        vm.onSelect(repository.get(Wallet.DEFAULT_ID)!!)
        repository.failWith = Reason.LAST_WALLET

        vm.onArchiveToggle()

        assertEquals(Reason.LAST_WALLET, vm.uiState.value.editor!!.error)
        // Any change clears the message.
        vm.onNameChange("Ví")
        assertNull(vm.uiState.value.editor!!.error)
    }

    @Test fun archivedWallets_areListedApart() {
        repository.set(
            Wallet(Wallet.DEFAULT_ID, "Tiền mặt", WalletType.CASH, 100),
            Wallet("old", "Ví cũ", WalletType.OTHER, 50, archived = true)
        )
        val vm = viewModel()

        assertEquals(listOf(Wallet.DEFAULT_ID), vm.uiState.value.active.map { it.wallet.id })
        assertEquals(listOf("old"), vm.uiState.value.archived.map { it.wallet.id })
        assertEquals(100L, vm.uiState.value.total)
    }

    @Test fun editDraft_survivesProcessDeath() {
        val handle = SavedStateHandle()
        viewModel(handle).apply {
            onSelect(repository.get(Wallet.DEFAULT_ID)!!)
            onNameChange("Ví tiền")
            onBalanceChange("500000")
        }

        val editor = viewModel(handle).uiState.value.editor!!

        assertEquals(Wallet.DEFAULT_ID, editor.walletId)
        assertEquals("Ví tiền", editor.name)
        assertEquals(500_000L, editor.initialBalance)
    }
}
