package com.nxv.fundmate.feature.wallets

import androidx.lifecycle.SavedStateHandle
import com.nxv.fundmate.core.model.CreditCardTerms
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

    /** AC26: a card is added with its limit, days and what is owed on it (stored as a negative balance). */
    @Test fun ac26_addCreditCard() {
        val vm = viewModel()
        vm.onAddClick()
        vm.onNameChange("Visa")
        vm.onTypeChange(WalletType.CREDIT_CARD)
        vm.onLimitChange("20.000.000")
        vm.onStatementDayChange("25")
        vm.onDueDayChange("10")
        vm.onBalanceChange("1.500.000")
        vm.onSave()

        val card = vm.uiState.value.active.last()
        assertNull(vm.uiState.value.editor)
        assertEquals(CreditCardTerms(20_000_000, 25, 10), card.wallet.creditCard)
        assertEquals(-1_500_000L, card.balance)
        assertEquals(18_500_000L, card.availableCredit)
    }

    @Test fun creditCard_withoutLimitOrWithWrongDay_showsErrors() {
        val vm = viewModel()
        vm.onAddClick()
        vm.onNameChange("Visa")
        vm.onTypeChange(WalletType.CREDIT_CARD)
        vm.onStatementDayChange("32")
        vm.onSave()

        val editor = vm.uiState.value.editor!!
        assertTrue(editor.limitError)
        assertTrue(editor.statementDayError)
        assertTrue(editor.dueDayError)
        assertEquals(1, vm.uiState.value.active.size)
    }

    @Test fun editCard_showsDebtAsTyped_andSavesItBack() {
        repository.set(
            Wallet(Wallet.DEFAULT_ID, "Tiền mặt", WalletType.CASH, 0),
            Wallet("visa", "Visa", WalletType.CREDIT_CARD, -300_000, creditCard = CreditCardTerms(5_000_000, 1, 20))
        )
        val vm = viewModel()
        vm.onSelect(repository.get("visa")!!)

        val editor = vm.uiState.value.editor!!
        assertEquals("300000", editor.balanceDigits)
        assertEquals("5000000", editor.limitDigits)
        assertEquals(false, editor.negative)

        vm.onSave()
        assertEquals(-300_000L, repository.get("visa")!!.initialBalance)
    }

    /** AC27: "Thanh toán thẻ" opens a transfer from a non-card wallet into the card for what is owed. */
    @Test fun ac27_payCard_opensTransferForTheDebt() {
        repository.set(
            Wallet(Wallet.DEFAULT_ID, "Tiền mặt", WalletType.CASH, 0),
            Wallet("visa", "Visa", WalletType.CREDIT_CARD, -1_200_000, creditCard = CreditCardTerms(5_000_000, 1, 20))
        )
        val vm = viewModel()
        vm.onSelect(repository.get("visa")!!)

        vm.onPayCardClick()

        val draft = vm.uiState.value.transfer!!
        assertNull(vm.uiState.value.editor)
        assertEquals(Wallet.DEFAULT_ID, draft.fromWalletId)
        assertEquals("visa", draft.toWalletId)
        assertEquals(1_200_000L, draft.amount)
    }

    @Test fun adjustCard_takesTheRealDebt() {
        repository.set(
            Wallet(Wallet.DEFAULT_ID, "Tiền mặt", WalletType.CASH, 0),
            Wallet("visa", "Visa", WalletType.CREDIT_CARD, -1_000_000, creditCard = CreditCardTerms(5_000_000, 1, 20))
        )
        val vm = viewModel()
        vm.onSelect(repository.get("visa")!!)
        vm.onAdjustClick()
        vm.onAdjustBalanceChange("1.100.000")
        vm.onAdjustSave()

        assertEquals(listOf("visa" to -1_100_000L), repository.adjustments)
    }

    @Test fun turningOverdrawnWalletIntoCard_keepsItsBalance() {
        repository.set(
            Wallet(Wallet.DEFAULT_ID, "Tiền mặt", WalletType.CASH, 0),
            Wallet("old", "Thẻ cũ", WalletType.OTHER, -300_000)
        )
        val vm = viewModel()
        vm.onSelect(repository.get("old")!!)
        vm.onTypeChange(WalletType.CREDIT_CARD)
        vm.onLimitChange("5000000")
        vm.onStatementDayChange("1")
        vm.onDueDayChange("20")
        vm.onSave()

        assertEquals(-300_000L, repository.get("old")!!.initialBalance)
        assertEquals(CreditCardTerms(5_000_000, 1, 20), repository.get("old")!!.creditCard)
    }
}
