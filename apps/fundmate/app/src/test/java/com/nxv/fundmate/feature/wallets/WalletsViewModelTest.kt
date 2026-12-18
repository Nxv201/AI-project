package com.nxv.fundmate.feature.wallets

import androidx.lifecycle.SavedStateHandle
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletRuleException.Reason
import com.nxv.fundmate.core.model.WalletType
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.FakeWalletRepository
import com.nxv.fundmate.testing.MainDispatcherRule
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class WalletsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeWalletRepository()

    private val today = LocalDate.of(2026, 12, 18)

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) =
        WalletsViewModel(handle, repository, FakeTimeProvider(today))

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

    private fun twoWallets() = repository.set(
        Wallet(Wallet.DEFAULT_ID, "Tiền mặt", WalletType.CASH, 1_000_000),
        Wallet("bank", "Ngân hàng", WalletType.BANK, 0)
    )

    /** AC22: moving 300.000đ from cash to the bank changes both wallets but not the total. */
    @Test fun ac22_transfer_movesMoneyBetweenWallets() {
        twoWallets()
        val vm = viewModel()
        vm.onTransferClick()
        assertEquals(Wallet.DEFAULT_ID, vm.uiState.value.transfer!!.fromWalletId)
        vm.onTransferToChange("bank")
        vm.onTransferAmountChange("300.000")
        vm.onTransferNoteChange("Gửi tiết kiệm")
        vm.onTransferSave()

        assertNull(vm.uiState.value.transfer)
        val balances = vm.uiState.value.active.associate { it.wallet.id to it.balance }
        assertEquals(700_000L, balances[Wallet.DEFAULT_ID])
        assertEquals(300_000L, balances["bank"])
        assertEquals(1_000_000L, vm.uiState.value.total)
        assertEquals("Gửi tiết kiệm", repository.addedTransfers.single().note)
        assertEquals(today, repository.addedTransfers.single().date)
    }

    @Test fun transfer_pickingTheOtherSidesWallet_swapsThem() {
        twoWallets()
        val vm = viewModel()
        vm.onTransferClick()
        vm.onTransferToChange("bank")

        vm.onTransferFromChange("bank")

        assertEquals("bank", vm.uiState.value.transfer!!.fromWalletId)
        assertEquals(Wallet.DEFAULT_ID, vm.uiState.value.transfer!!.toWalletId)
    }

    @Test fun transfer_withoutTargetOrAmount_showsErrorsAndSavesNothing() {
        twoWallets()
        val vm = viewModel()
        vm.onTransferClick()
        vm.onTransferSave()

        val draft = vm.uiState.value.transfer!!
        assertTrue(draft.walletError)
        assertTrue(draft.amountError)
        assertTrue(repository.addedTransfers.isEmpty())
    }

    @Test fun transferDraft_survivesProcessDeath_andFutureDateIsClamped() {
        twoWallets()
        val handle = SavedStateHandle()
        viewModel(handle).apply {
            onTransferClick()
            onTransferToChange("bank")
            onTransferAmountChange("50000")
            onTransferDateChange(today.plusDays(5))
        }

        val draft = viewModel(handle).uiState.value.transfer!!

        assertEquals("bank", draft.toWalletId)
        assertEquals(50_000L, draft.amount)
        assertEquals(today, draft.date)
    }

    /** AC23: the route can open "Điều chỉnh số dư" straight away; saving sets the real balance. */
    @Test fun ac23_adjustFromRoute_setsActualBalance() {
        repository.set(Wallet(Wallet.DEFAULT_ID, "Tiền mặt", WalletType.CASH, 500_000))
        val handle = SavedStateHandle(mapOf("adjustWalletId" to Wallet.DEFAULT_ID))
        val vm = viewModel(handle)
        assertEquals(500_000L, vm.uiState.value.adjusting!!.balance)

        vm.onAdjustBalanceChange("450.000")
        vm.onAdjustSave()

        assertEquals(listOf(Wallet.DEFAULT_ID to 450_000L), repository.adjustments)
        assertNull(vm.uiState.value.adjust)
        assertEquals(450_000L, vm.uiState.value.total)
        // Coming back to the screen (same saved state) does not open the dialog again.
        assertNull(viewModel(handle).uiState.value.adjust)
    }

    @Test fun adjustFromEditDialog_allowsNegativeBalance() {
        val vm = viewModel()
        vm.onSelect(repository.get(Wallet.DEFAULT_ID)!!)
        vm.onAdjustClick()
        assertNull(vm.uiState.value.editor)

        vm.onAdjustBalanceChange("20000")
        vm.onAdjustNegativeChange(true)
        vm.onAdjustSave()

        assertEquals(listOf(Wallet.DEFAULT_ID to -20_000L), repository.adjustments)
    }
}
