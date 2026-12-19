package com.nxv.fundmate.feature.ledger

import androidx.lifecycle.SavedStateHandle
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletType
import com.nxv.fundmate.testing.FakeLedgerRepository
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.FakeWalletRepository
import com.nxv.fundmate.testing.MainDispatcherRule
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AddTransactionViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeLedgerRepository()
    private val wallets = FakeWalletRepository()
    private val today = LocalDate.of(2026, 12, 17)

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) =
        AddTransactionViewModel(handle, repository, wallets, FakeTimeProvider(today))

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

    @Test fun wallet_startsAtDefault_andThePickedWalletIsSaved() {
        wallets.set(
            Wallet(Wallet.DEFAULT_ID, "Tiền mặt", WalletType.CASH, 0),
            Wallet("bank", "Vietcombank", WalletType.BANK, 0),
            Wallet("old", "Ví cũ", WalletType.OTHER, 0, archived = true)
        )
        wallets.defaultId = "bank"
        val vm = viewModel()
        assertEquals("bank", vm.uiState.value.walletId)
        assertEquals(listOf(Wallet.DEFAULT_ID, "bank"), vm.uiState.value.wallets.map { it.id })

        vm.onWalletChange("old")
        assertEquals("bank", vm.uiState.value.walletId)
        vm.onWalletChange(Wallet.DEFAULT_ID)
        vm.onAmountChange("30000")
        vm.onSave()

        assertEquals(Wallet.DEFAULT_ID, repository.added.single().walletId)
    }

    @Test fun editingEntryInArchivedWallet_keepsThatWalletInThePicker() = runTest {
        wallets.set(
            Wallet(Wallet.DEFAULT_ID, "Tiền mặt", WalletType.CASH, 0),
            Wallet("old", "Ví cũ", WalletType.OTHER, 0, archived = true)
        )
        repository.set(Transaction("t1", TransactionType.EXPENSE, 1_000, Category.FOOD, "", today, 1, walletId = "old"))
        val vm = viewModel(SavedStateHandle(mapOf(AddTransactionViewModel.KEY_TRANSACTION_ID to "t1")))

        assertEquals("old", vm.uiState.value.walletId)
        assertEquals(listOf(Wallet.DEFAULT_ID, "old"), vm.uiState.value.wallets.map { it.id })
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

    @Test fun ac3_2_addedCategory_isSelectedAndSaved() {
        val vm = viewModel()
        vm.onAddCategory("Cầu lông")
        val badminton = vm.uiState.value.category
        assertEquals("Cầu lông", badminton.customName)
        assertTrue(badminton in vm.uiState.value.categories)

        vm.onAmountChange("60000")
        vm.onSave()
        assertEquals(badminton, repository.added.single().category)
    }

    @Test fun deletingSelectedCustomCategory_selectsOther_andRemovesIt() {
        val vm = viewModel()
        vm.onAddCategory("Cầu lông")
        val badminton = vm.uiState.value.category

        vm.onDeleteCategory(badminton)

        assertFalse(badminton in vm.uiState.value.categories)
        assertEquals(Category.otherFor(TransactionType.EXPENSE), vm.uiState.value.category)
    }

    @Test fun deletingBuiltInCategory_isIgnored() {
        val vm = viewModel()
        vm.onDeleteCategory(Category.FOOD)
        assertTrue(Category.FOOD in vm.uiState.value.categories)
    }

    @Test fun ac2_1_editLoadsEntry_andSavesAsUpdate() = runTest {
        repository.set(Transaction("t1", TransactionType.EXPENSE, 50_000, Category.FOOD, "Phở", today.minusDays(2), 1))
        val handle = SavedStateHandle(mapOf(AddTransactionViewModel.KEY_TRANSACTION_ID to "t1"))
        val vm = viewModel(handle)
        with(vm.uiState.value) {
            assertTrue(isEditing)
            assertEquals("50000", amountText)
            assertEquals("Phở", note)
            assertEquals(today.minusDays(2), date)
        }

        vm.onAmountChange("80000")
        // Rotation/process death keeps the edited draft instead of reloading the saved entry.
        assertEquals("80000", viewModel(handle).uiState.value.amountText)

        vm.onSave()
        assertEquals(
            listOf("t1" to NewTransaction(TransactionType.EXPENSE, 80_000, Category.FOOD, "Phở", today.minusDays(2))),
            repository.updated
        )
        assertTrue(repository.added.isEmpty())
    }

    @Test fun editingGroupLinkedEntry_closesForm() = runTest {
        repository.set(
            Transaction(
                "g",
                TransactionType.EXPENSE,
                200_000,
                Category.GROUP_FUND,
                "",
                today,
                1,
                sourceContributionId = "c"
            )
        )
        val vm = viewModel(SavedStateHandle(mapOf(AddTransactionViewModel.KEY_TRANSACTION_ID to "g")))
        assertTrue(vm.uiState.value.saved)
        assertTrue(repository.updated.isEmpty())
    }

    @Test fun editingBalanceAdjustment_closesForm() = runTest {
        repository.set(Transaction("adj", TransactionType.EXPENSE, 5_000, Category.ADJUSTMENT_OUT, "", today, 1))
        val vm = viewModel(SavedStateHandle(mapOf(AddTransactionViewModel.KEY_TRANSACTION_ID to "adj")))

        assertTrue(vm.uiState.value.saved)
        assertTrue(repository.updated.isEmpty())
    }
}
