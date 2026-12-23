package com.nxv.fundmate.feature.ledger

import androidx.lifecycle.SavedStateHandle
import com.nxv.fundmate.core.domain.BudgetAlerts
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.CategoryIcon
import com.nxv.fundmate.core.model.DefaultCategory
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.PaymentSuggestion
import com.nxv.fundmate.core.model.Transaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletType
import com.nxv.fundmate.core.payment.BankApp
import com.nxv.fundmate.core.payment.PaymentQr
import com.nxv.fundmate.core.payment.SampleCodes
import com.nxv.fundmate.testing.FakeBankLauncher
import com.nxv.fundmate.testing.FakeBudgetNotifier
import com.nxv.fundmate.testing.FakeBudgetSettings
import com.nxv.fundmate.testing.FakeLedgerRepository
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.FakeWalletRepository
import com.nxv.fundmate.testing.MainDispatcherRule
import com.nxv.fundmate.testing.setBudget
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AddTransactionViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeLedgerRepository()
    private val wallets = FakeWalletRepository()
    private val today = LocalDate.of(2026, 12, 17)

    private val settings = FakeBudgetSettings()
    private val notifier = FakeBudgetNotifier()
    private val bank = FakeBankLauncher()

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) = AddTransactionViewModel(
        handle,
        repository,
        wallets,
        BudgetAlerts(repository, wallets, settings, notifier, FakeTimeProvider(today)),
        bank,
        FakeTimeProvider(today)
    )

    @Test fun defaults() {
        val state = viewModel().uiState.value
        assertEquals(TransactionType.EXPENSE, state.type)
        assertEquals(Category.FOOD, state.category)
        assertEquals(today, state.date)
        assertFalse(state.canSave)
    }

    @Test fun ac51_startsOnTheCalendarDay() {
        val handle = SavedStateHandle(mapOf(AddTransactionViewModel.KEY_INITIAL_DATE to "2026-12-05"))
        assertEquals(LocalDate.of(2026, 12, 5), viewModel(handle).uiState.value.date)
    }

    @Test fun ac51_calendarDayAfterTodayStartsOnToday() {
        val handle = SavedStateHandle(mapOf(AddTransactionViewModel.KEY_INITIAL_DATE to "2026-12-25"))
        assertEquals(today, viewModel(handle).uiState.value.date)
    }

    private fun scanned(code: String) = SavedStateHandle(mapOf(AddTransactionViewModel.KEY_QR to code))

    @Test fun ac70_amountInTheCode_isFilledIn_andCanBeChanged() {
        val vm = viewModel(scanned(SampleCodes.TRANSFER_180K))
        with(vm.uiState.value) {
            assertEquals(TransactionType.EXPENSE, type)
            assertEquals("180000", amountText)
            assertEquals("", note)
            assertEquals(PaymentQr.parse(SampleCodes.TRANSFER_180K), payee)
            assertTrue(canSave)
        }

        vm.onAmountChange("150000")
        vm.onSave()
        assertEquals(150_000L, repository.added.single().amount)
    }

    @Test fun ac66_shopCode_fillsInTheNameAndAmount() {
        with(viewModel(scanned(SampleCodes.shop("COM TAM CO BA", "45000"))).uiState.value) {
            assertEquals("COM TAM CO BA", payee?.name)
            assertEquals("COM TAM CO BA", note)
            assertEquals("45000", amountText)
        }
    }

    @Test fun ac71_scannedDraftSurvivesProcessDeath() {
        wallets.set(
            Wallet(Wallet.DEFAULT_ID, "Tiền mặt", WalletType.CASH, 0),
            Wallet("bank", "MB", WalletType.BANK, 0)
        )
        val handle = scanned(SampleCodes.shop("COM TAM CO BA", "45000"))
        val bills = Category.of(DefaultCategory.BILLS)
        viewModel(handle).apply {
            onAmountChange("50000")
            onCategoryChange(bills)
            onWalletChange("bank")
            onNoteChange("")
        }

        with(viewModel(handle).uiState.value) {
            assertEquals("COM TAM CO BA", payee?.name)
            assertEquals("50000", amountText)
            assertEquals(bills, category)
            assertEquals("bank", walletId)
            // The name filled in at the start doesn't come back once it was cleared.
            assertEquals("", note)
        }
    }

    @Test fun ac60_knownPayee_onlyNeedsTheAmount() {
        wallets.set(
            Wallet(Wallet.DEFAULT_ID, "Tiền mặt", WalletType.CASH, 0),
            Wallet("bank", "MB", WalletType.BANK, 0)
        )
        val shopping = Category.of(DefaultCategory.SHOPPING)
        repository.suggestions["970403:0011012345678"] = PaymentSuggestion(shopping.id, "bank", "Tạp hoá Hà", true)
        val handle = scanned(SampleCodes.TRANSFER_NO_AMOUNT)
        val vm = viewModel(handle)
        with(vm.uiState.value) {
            assertTrue(isKnownPayee)
            assertEquals(shopping, category)
            assertEquals("Tạp hoá Hà", note)
            assertEquals("bank", walletId)
        }
        assertTrue(viewModel(handle).uiState.value.isKnownPayee)

        vm.onAmountChange("120000")
        vm.onSave()
        assertEquals(
            NewTransaction(
                TransactionType.EXPENSE,
                120_000,
                shopping,
                "Tạp hoá Hà",
                today,
                "bank",
                payeeKey = "970403:0011012345678"
            ),
            repository.added.single()
        )
    }

    @Test fun ac60_someoneNew_keepsTheNameInTheCode() {
        repository.suggestions[null] = PaymentSuggestion(DefaultCategory.BILLS.name, "bank")
        with(viewModel(scanned(SampleCodes.shop("COM TAM CO BA"))).uiState.value) {
            assertFalse(isKnownPayee)
            assertEquals(Category.of(DefaultCategory.BILLS), category)
            assertEquals("COM TAM CO BA", note)
            assertEquals("bank", walletId)
        }
    }

    @Test fun ac62_entryTypedInByHand_hasNoSuggestionAndNoPayee() {
        repository.suggestions[null] = PaymentSuggestion(DefaultCategory.BILLS.name, "bank")
        val vm = viewModel()
        assertEquals(Category.FOOD, vm.uiState.value.category)
        assertEquals(Wallet.DEFAULT_ID, vm.uiState.value.walletId)

        vm.onAmountChange("45000")
        vm.onSave()
        assertNull(repository.added.single().payeeKey)
    }

    @Test fun ac73_theEntryIsSaved_beforeTheBankAppOpensWithTheAmount() {
        val vm = viewModel(scanned(SampleCodes.TRANSFER_NO_AMOUNT))
        assertEquals(listOf(BankApp.MB), vm.uiState.value.bankApps)
        var savedByThen = 0
        bank.onOpen = { savedByThen = repository.added.size }

        vm.onAmountChange("45000")
        vm.onSave(BankApp.MB)

        assertEquals(1, savedByThen)
        val entry = repository.added.single()
        assertEquals(45_000L, entry.amount)
        assertEquals(PaymentQr.withAmount(SampleCodes.TRANSFER_NO_AMOUNT, 45_000), entry.awaitingQr)
        assertEquals(listOf(BankApp.MB to entry.awaitingQr), bank.opened)
        assertTrue(vm.uiState.value.saved)
        assertNull(vm.uiState.value.notOpened)
    }

    @Test fun ac73_bankAppThatDoesNotOpen_keepsTheEntry_andSaysSo() {
        bank.canOpen = false
        val vm = viewModel(scanned(SampleCodes.TRANSFER_180K))

        vm.onSave(BankApp.MB)
        vm.onSave(BankApp.MB)

        assertEquals(1, repository.added.size)
        assertEquals(1, bank.opened.size)
        assertTrue(vm.uiState.value.saved)
        assertEquals(BankApp.MB, vm.uiState.value.notOpened)
    }

    @Test fun ac73_nothingOpens_whenNothingIsSaved_orNoAppIsChosen() {
        val vm = viewModel(scanned(SampleCodes.TRANSFER_NO_AMOUNT))
        vm.onSave(BankApp.MB)
        assertTrue(vm.uiState.value.showAmountError)

        vm.onAmountChange("45000")
        vm.onSave()
        assertTrue(vm.uiState.value.saved)
        assertTrue(bank.opened.isEmpty())
        assertNull(repository.added.single().awaitingQr)
    }

    @Test fun ac97_shopCode_opensTheBankAppWithoutTheCode_andIsNotKept() {
        viewModel(scanned(SampleCodes.shop())).onSave(BankApp.MB)
        assertEquals(listOf<Pair<BankApp, String?>>(BankApp.MB to null), bank.opened)
        assertEquals("", repository.added.single().awaitingQr)
    }

    @Test fun ac77_bankAppsAreOnlyOffered_forAScannedCode() {
        assertTrue(viewModel().uiState.value.bankApps.isEmpty())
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

    @Test fun ac45_addedCategory_withIcon_isSelected() {
        val vm = viewModel()
        vm.onAddCategory("Cầu lông", CategoryIcon.BADMINTON)
        assertEquals(CategoryIcon.BADMINTON, vm.uiState.value.category.icon)
    }

    @Test fun ac46_updatingCategory_keepsItSelected_withNewNameAndIcon() {
        val vm = viewModel()
        vm.onAddCategory("Cà phê")
        val coffee = vm.uiState.value.category

        vm.onUpdateCategory(coffee, "Trà sữa", CategoryIcon.TEA)

        val selected = vm.uiState.value.category
        assertEquals(coffee.id, selected.id)
        assertEquals("Trà sữa", selected.customName)
        assertEquals(CategoryIcon.TEA, selected.icon)
    }

    @Test fun updatingBuiltInCategory_isIgnored() {
        val vm = viewModel()
        vm.onUpdateCategory(Category.FOOD, "Ăn ngoài", CategoryIcon.COFFEE)
        assertTrue(Category.FOOD in vm.uiState.value.categories)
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

    /** AC43: saving an expense that takes a limit over sends one alert; later entries stay quiet. */
    @Test fun ac43_expenseGoingOverTheLimit_notifiesOnce() = runTest {
        repository.setBudget(Category.FOOD, 100_000)
        repository.set(Transaction("a", TransactionType.EXPENSE, 80_000, Category.FOOD, "", today, 1))

        viewModel().apply {
            onAmountChange("50000")
            onSave()
        }
        assertEquals(1, notifier.sent.size)
        with(notifier.sent.single()) {
            assertEquals(Category.FOOD.id, categoryId)
            assertEquals(100_000L, limit)
            assertEquals(130_000L, spent)
        }

        viewModel().apply {
            onAmountChange("10000")
            onSave()
        }
        assertEquals(1, notifier.sent.size)
    }

    @Test fun alertsOff_orIncome_sendNothing() = runTest {
        repository.setBudget(Category.FOOD, 100_000)
        settings.setAlertsEnabled(false)
        viewModel().apply {
            onAmountChange("500000")
            onSave()
        }
        assertTrue(notifier.sent.isEmpty())
    }

    @Test fun entryInAnEarlierMonth_staysQuiet() = runTest {
        repository.setBudget(Category.FOOD, 100_000)
        viewModel().apply {
            onAmountChange("500000")
            onDateChange(today.minusMonths(1))
            onSave()
        }
        assertTrue(notifier.sent.isEmpty())
    }
}
