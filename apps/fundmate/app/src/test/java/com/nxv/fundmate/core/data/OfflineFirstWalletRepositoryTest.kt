package com.nxv.fundmate.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.SEED_DEFAULT_WALLET
import com.nxv.fundmate.core.model.BudgetStatus
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.CreditCardTerms
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.NewTransfer
import com.nxv.fundmate.core.model.NewWallet
import com.nxv.fundmate.core.model.PersonalEntry
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletBalance
import com.nxv.fundmate.core.model.WalletRuleException
import com.nxv.fundmate.core.model.WalletRuleException.Reason
import com.nxv.fundmate.core.model.WalletType
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.addContribution
import com.nxv.fundmate.testing.observeBudgets
import com.nxv.fundmate.testing.setBudget
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Wallet rules with Room: balances, archive and delete, and the wallet new entries go into. */
@RunWith(AndroidJUnit4::class)
class OfflineFirstWalletRepositoryTest {
    private lateinit var db: FundMateDatabase
    private lateinit var wallets: OfflineFirstWalletRepository
    private lateinit var ledger: OfflineFirstLedgerRepository
    private lateinit var groups: OfflineFirstGroupRepository
    private val today = LocalDate.of(2026, 12, 17)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FundMateDatabase::class.java)
            .addCallback(SEED_DEFAULT_WALLET)
            .allowMainThreadQueries()
            .build()
        val time = FakeTimeProvider(today)
        wallets = OfflineFirstWalletRepository(db, db.walletDao(), time)
        ledger =
            OfflineFirstLedgerRepository(db.transactionDao(), db.categoryDao(), db.budgetDao(), db.walletDao(), time)
        groups = OfflineFirstGroupRepository(db, db.groupDao(), db.contributionDao(), db.groupExpenseDao(), time)
    }

    @After fun tearDown() = db.close()

    private suspend fun balanceOf(id: String) = wallets.observeBalances().first().single { it.wallet.id == id }.balance

    private suspend fun expense(amount: Long, walletId: String) =
        ledger.add(NewTransaction(TransactionType.EXPENSE, amount, Category.FOOD, "", today, walletId))

    private suspend fun assertRule(reason: Reason, block: suspend () -> Unit) {
        try {
            block()
            fail("Expected $reason")
        } catch (e: WalletRuleException) {
            assertEquals(reason, e.reason)
        }
    }

    @Test fun freshInstall_hasCashWallet() = runTest {
        val all = wallets.observeBalances().first()

        assertEquals(listOf(WalletBalance(all.single().wallet, 0)), all)
        assertEquals(Wallet.DEFAULT_ID, all.single().wallet.id)
        assertEquals(Wallet.DEFAULT_NAME, all.single().wallet.name)
    }

    /** AC18: a new wallet starts at its balance, and an expense from it lowers it. */
    @Test fun ac18_expenseLowersWalletBalance() = runTest {
        val bank = wallets.add(NewWallet(" Vietcombank ", WalletType.BANK, 5_000_000))

        expense(200_000, bank)

        assertEquals(4_800_000L, balanceOf(bank))
        assertEquals(0L, balanceOf(Wallet.DEFAULT_ID))
        assertEquals("Vietcombank", wallets.observeBalances().first().last().wallet.name)
    }

    @Test fun balance_isInitialPlusIncomeMinusExpense_andMayBeNegative() = runTest {
        ledger.add(NewTransaction(TransactionType.INCOME, 100_000, Category.SALARY, "", today))
        expense(250_000, Wallet.DEFAULT_ID)

        assertEquals(-150_000L, balanceOf(Wallet.DEFAULT_ID))
    }

    @Test fun nameTaken_ignoringCase_isRefused() = runTest {
        wallets.add(NewWallet("Momo", WalletType.E_WALLET, 0))

        assertRule(Reason.NAME_TAKEN) { wallets.add(NewWallet("momo", WalletType.OTHER, 0)) }
        assertRule(Reason.NAME_TAKEN) { wallets.update(Wallet.DEFAULT_ID, NewWallet("MOMO", WalletType.CASH, 0)) }
    }

    @Test fun update_changesInitialBalance_andKeepsEntries() = runTest {
        expense(50_000, Wallet.DEFAULT_ID)

        wallets.update(Wallet.DEFAULT_ID, NewWallet("Ví", WalletType.CASH, 1_000_000, excludeFromTotal = true))

        val cash = wallets.observeBalances().first().single()
        assertEquals("Ví", cash.wallet.name)
        assertTrue(cash.wallet.excludeFromTotal)
        assertEquals(950_000L, cash.balance)
    }

    /** AC20: a wallet with entries can only be archived; it then leaves the picker but keeps its entries. */
    @Test fun ac20_walletWithEntries_canOnlyBeArchived() = runTest {
        val bank = wallets.add(NewWallet("Bank", WalletType.BANK, 0))
        val entry = expense(10_000, bank)

        assertRule(Reason.HAS_ENTRIES) { wallets.delete(bank) }
        wallets.setArchived(bank, archived = true)

        assertTrue(wallets.observeBalances().first().single { it.wallet.id == bank }.wallet.archived)
        assertEquals(bank, ledger.getById(entry)?.walletId)
        assertEquals(1, ledger.observeMonth(YearMonth.from(today)).first().size)
        // Nothing new goes into an archived wallet, but the old entry can still be edited in place.
        try {
            expense(1_000, bank)
            fail("Archived wallet accepted a new entry")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("archived"))
        }
        ledger.update(entry, NewTransaction(TransactionType.EXPENSE, 20_000, Category.FOOD, "", today, bank))
        assertEquals(-20_000L, balanceOf(bank))
        // And it can come back.
        wallets.setArchived(bank, archived = false)
        assertFalse(wallets.observeBalances().first().single { it.wallet.id == bank }.wallet.archived)
    }

    @Test fun emptyWallet_canBeDeleted() = runTest {
        val momo = wallets.add(NewWallet("Momo", WalletType.E_WALLET, 0))

        wallets.delete(momo)

        assertEquals(listOf(Wallet.DEFAULT_ID), wallets.observeBalances().first().map { it.wallet.id })
    }

    @Test fun deletingAWallet_removesItsBudgets() = runTest {
        val momo = wallets.add(NewWallet("Momo", WalletType.E_WALLET, 0))
        val month = YearMonth.from(today)
        ledger.setBudget(Category.FOOD.id, 500_000, month, momo)

        wallets.delete(momo)

        assertTrue(db.budgetDao().observeAll().first().isEmpty())
    }

    /** AC21: the last wallet in use can be neither archived nor deleted. */
    @Test fun ac21_lastWallet_cannotBeArchivedOrDeleted() = runTest {
        assertRule(Reason.LAST_WALLET) { wallets.setArchived(Wallet.DEFAULT_ID, archived = true) }
        assertRule(Reason.LAST_WALLET) { wallets.delete(Wallet.DEFAULT_ID) }

        val bank = wallets.add(NewWallet("Bank", WalletType.BANK, 0))
        wallets.setArchived(bank, archived = true)
        assertRule(Reason.LAST_WALLET) { wallets.setArchived(Wallet.DEFAULT_ID, archived = true) }
    }

    @Test fun defaultWallet_isTheLastUsed_unlessArchived() = runTest {
        val bank = wallets.add(NewWallet("Bank", WalletType.BANK, 0))
        assertEquals(Wallet.DEFAULT_ID, wallets.defaultWalletId())

        expense(10_000, bank)
        assertEquals(bank, wallets.defaultWalletId())

        wallets.setArchived(bank, archived = true)
        assertEquals(Wallet.DEFAULT_ID, wallets.defaultWalletId())
    }

    @Test fun ac62_payingByQrCode_doesNotChangeTheDefaultWallet() = runTest {
        val bank = wallets.add(NewWallet("MB", WalletType.BANK, 0))
        expense(10_000, Wallet.DEFAULT_ID)
        ledger.add(NewTransaction(TransactionType.EXPENSE, 45_000, Category.FOOD, "", today, bank, "970422:0009"))

        assertEquals(Wallet.DEFAULT_ID, wallets.defaultWalletId())
    }

    @Test fun myGroupContribution_goesIntoDefaultWallet() = runTest {
        val bank = wallets.add(NewWallet("Bank", WalletType.BANK, 1_000_000))
        expense(10_000, bank)
        val groupId = groups.createGroup(NewGroup("CLB", listOf(NewMember("Tôi", MemberRole.TREASURER, isMe = true))))
        val me = groups.observeMembers(groupId).first().single()

        groups.addContribution(NewContribution(groupId, me.id, 200_000, today, ""))

        assertEquals(790_000L, balanceOf(bank))

        // AC129: a wallet picked for the group does not become the one new entries go into.
        val inCash = PersonalEntry.InWallet(Wallet.DEFAULT_ID)
        groups.addContribution(NewContribution(groupId, me.id, 50_000, today, "", inCash))
        assertEquals(-50_000L, balanceOf(Wallet.DEFAULT_ID))
        assertEquals(bank, wallets.defaultWalletId())
    }

    private suspend fun cashAndBank(): String {
        wallets.update(Wallet.DEFAULT_ID, NewWallet(Wallet.DEFAULT_NAME, WalletType.CASH, 1_000_000))
        return wallets.add(NewWallet("Ngân hàng", WalletType.BANK, 0))
    }

    /** AC22: a transfer changes both wallets, but not the total or the month's income and expense. */
    @Test fun ac22_transfer_movesMoney_withoutTouchingTotalsOrMonth() = runTest {
        val bank = cashAndBank()

        wallets.addTransfer(NewTransfer(Wallet.DEFAULT_ID, bank, 300_000, today, " ATM "))

        assertEquals(700_000L, balanceOf(Wallet.DEFAULT_ID))
        assertEquals(300_000L, balanceOf(bank))
        assertEquals(1_000_000L, WalletBalance.total(wallets.observeBalances().first()))
        assertEquals(MonthSummary.EMPTY, MonthSummary.from(ledger.observeMonth(YearMonth.from(today)).first()))
        val transfer = wallets.observeTransfers(YearMonth.from(today)).first().single()
        assertEquals("ATM", transfer.note)
        assertEquals(today, transfer.date)
    }

    @Test fun transfer_toSameWallet_zeroAmount_orArchivedWallet_isRefused() = runTest {
        val bank = cashAndBank()
        val old = wallets.add(NewWallet("Ví cũ", WalletType.OTHER, 0))
        wallets.setArchived(old, archived = true)

        listOf(
            NewTransfer(bank, bank, 1_000, today),
            NewTransfer(Wallet.DEFAULT_ID, bank, 0, today),
            NewTransfer(Wallet.DEFAULT_ID, old, 1_000, today),
            NewTransfer(old, bank, 1_000, today),
            NewTransfer(Wallet.DEFAULT_ID, "ghost", 1_000, today)
        ).forEach { input ->
            try {
                wallets.addTransfer(input)
                fail("Accepted $input")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message.orEmpty().isNotEmpty())
            }
        }
        assertTrue(wallets.observeTransfers(YearMonth.from(today)).first().isEmpty())
    }

    @Test fun walletWithOnlyTransfers_cannotBeDeleted() = runTest {
        val bank = cashAndBank()
        wallets.addTransfer(NewTransfer(Wallet.DEFAULT_ID, bank, 1_000, today))

        assertRule(Reason.HAS_ENTRIES) { wallets.delete(bank) }
    }

    @Test fun deleteTransfer_thenRestore_bringsBalancesBack() = runTest {
        val bank = cashAndBank()
        wallets.addTransfer(NewTransfer(Wallet.DEFAULT_ID, bank, 400_000, today))
        val transfer = wallets.observeTransfers(YearMonth.from(today)).first().single()

        wallets.deleteTransfer(transfer.id)
        assertEquals(1_000_000L, balanceOf(Wallet.DEFAULT_ID))

        wallets.restoreTransfer(transfer)
        assertEquals(600_000L, balanceOf(Wallet.DEFAULT_ID))
        assertEquals(listOf(transfer), wallets.observeTransfers(YearMonth.from(today)).first())
    }

    /** AC23: adjusting to the real balance adds one "Điều chỉnh số dư" entry, outside month totals and budgets. */
    @Test fun ac23_adjustBalance_addsAdjustment_withoutTouchingMonthOrBudgets() = runTest {
        wallets.update(Wallet.DEFAULT_ID, NewWallet(Wallet.DEFAULT_NAME, WalletType.CASH, 500_000))
        ledger.setBudget(Category.FOOD, 1_000_000)
        expense(100_000, Wallet.DEFAULT_ID)
        val month = YearMonth.from(today)
        val before = MonthSummary.from(ledger.observeMonth(month).first())

        wallets.adjustBalance(Wallet.DEFAULT_ID, 350_000)

        assertEquals(350_000L, balanceOf(Wallet.DEFAULT_ID))
        val entries = ledger.observeMonth(month).first()
        val adjustment = entries.single { it.category.isAdjustment }
        assertEquals(Category.ADJUSTMENT_OUT, adjustment.category)
        assertEquals(TransactionType.EXPENSE, adjustment.type)
        assertEquals(50_000L, adjustment.amount)
        assertEquals(today, adjustment.date)
        assertEquals(before, MonthSummary.from(entries))
        val food = BudgetStatus.of(ledger.observeBudgets().first(), MonthSummary.from(entries)).single()
        assertEquals(100_000L, food.spent)
    }

    @Test fun adjustBalance_upwards_orWithNoDifference() = runTest {
        wallets.adjustBalance(Wallet.DEFAULT_ID, 0)
        assertTrue(ledger.observeMonth(YearMonth.from(today)).first().isEmpty())

        wallets.adjustBalance(Wallet.DEFAULT_ID, 200_000)

        val adjustment = ledger.observeMonth(YearMonth.from(today)).first().single()
        assertEquals(Category.ADJUSTMENT_IN, adjustment.category)
        assertEquals(200_000L, balanceOf(Wallet.DEFAULT_ID))
    }

    @Test fun adjustmentEntry_cannotBeEdited_butCanBeDeleted() = runTest {
        wallets.adjustBalance(Wallet.DEFAULT_ID, -30_000)
        val adjustment = ledger.observeMonth(YearMonth.from(today)).first().single()
        assertFalse(adjustment.isEditable)

        try {
            ledger.update(adjustment.id, NewTransaction(TransactionType.EXPENSE, 1, Category.FOOD, "", today))
            fail("Adjustment was edited")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message.orEmpty().isNotEmpty())
        }
        ledger.delete(adjustment.id)
        assertEquals(0L, balanceOf(Wallet.DEFAULT_ID))
    }

    @Test fun adjustingArchivedWallet_isRefused() = runTest {
        val old = wallets.add(NewWallet("Ví cũ", WalletType.OTHER, 0))
        wallets.setArchived(old, archived = true)

        try {
            wallets.adjustBalance(old, 10)
            fail("Archived wallet adjusted")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("archived"))
        }
    }

    @Test fun cashNeedsBalanceCheck_untilAdjustedOrDismissed() = runTest {
        suspend fun needsCheck() = wallets.observeBalances().first().single { it.wallet.id == Wallet.DEFAULT_ID }
            .wallet.needsBalanceCheck
        assertTrue(needsCheck())

        wallets.markBalanceChecked(Wallet.DEFAULT_ID)
        assertFalse(needsCheck())

        val bank = wallets.add(NewWallet("Bank", WalletType.BANK, 0))
        assertFalse(wallets.observeBalances().first().single { it.wallet.id == bank }.wallet.needsBalanceCheck)
    }

    private val visaTerms = CreditCardTerms(creditLimit = 20_000_000, statementDay = 25, dueDay = 10)

    /** AC26: a card created owing nothing owes what was spent on it, and the rest of the limit is left. */
    @Test fun ac26_creditCard_keepsTerms_andSpendingRaisesDebt() = runTest {
        val visa = wallets.add(NewWallet("Visa", WalletType.CREDIT_CARD, 0, creditCard = visaTerms))

        expense(1_500_000, visa)

        val item = wallets.observeBalances().first().single { it.wallet.id == visa }
        assertEquals(visaTerms, item.wallet.creditCard)
        assertEquals(-1_500_000L, item.balance)
        assertEquals(1_500_000L, item.cardDebt)
        assertEquals(18_500_000L, item.availableCredit)
    }

    /** AC27: paying the card is a transfer from a bank wallet; the month's income and expense don't change. */
    @Test fun ac27_payingCard_isATransfer() = runTest {
        val bank = wallets.add(NewWallet("Ngân hàng", WalletType.BANK, 5_000_000))
        val visa = wallets.add(NewWallet("Visa", WalletType.CREDIT_CARD, -1_500_000, creditCard = visaTerms))
        val monthBefore = MonthSummary.from(ledger.observeMonth(YearMonth.from(today)).first())

        wallets.addTransfer(NewTransfer(bank, visa, 1_000_000, today, ""))

        assertEquals(4_000_000L, balanceOf(bank))
        val card = wallets.observeBalances().first().single { it.wallet.id == visa }
        assertEquals(500_000L, card.cardDebt)
        assertEquals(monthBefore, MonthSummary.from(ledger.observeMonth(YearMonth.from(today)).first()))
    }

    /** AC28: the app does not stop spending past the limit. */
    @Test fun ac28_spendingPastLimit_isAllowed() = runTest {
        val visa = wallets.add(NewWallet("Visa", WalletType.CREDIT_CARD, -19_800_000, creditCard = visaTerms))

        expense(500_000, visa)

        assertTrue(wallets.observeBalances().first().single { it.wallet.id == visa }.isOverLimit)
    }

    @Test fun creditCard_withoutValidTerms_isRefused() = runTest {
        listOf(null, visaTerms.copy(creditLimit = 0), visaTerms.copy(statementDay = 32)).forEach { terms ->
            try {
                wallets.add(NewWallet("Visa", WalletType.CREDIT_CARD, 0, creditCard = terms))
                fail("Expected refusal for $terms")
            } catch (_: IllegalArgumentException) {
            }
        }
        assertEquals(1, wallets.observeBalances().first().size)
    }

    @Test fun changingCardToAnotherType_dropsTerms_andOtherTypesIgnoreThem() = runTest {
        val visa = wallets.add(NewWallet("Visa", WalletType.CREDIT_CARD, 0, creditCard = visaTerms))
        val bank = wallets.add(NewWallet("Bank", WalletType.BANK, 0, creditCard = visaTerms))

        wallets.update(visa, NewWallet("Visa", WalletType.OTHER, 0, creditCard = visaTerms))

        val list = wallets.observeBalances().first()
        assertEquals(null, list.single { it.wallet.id == visa }.wallet.creditCard)
        assertEquals(null, list.single { it.wallet.id == bank }.wallet.creditCard)
    }
}
