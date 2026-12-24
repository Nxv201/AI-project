package com.nxv.fundmate.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.SEED_DEFAULT_WALLET
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.CategoryIcon
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.testing.EARLY_MONTH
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineFirstLedgerRepositoryTest {
    private val oct = YearMonth.of(2026, 10)
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)
    private val jan = YearMonth.of(2027, 1)

    private lateinit var db: FundMateDatabase
    private lateinit var repository: OfflineFirstLedgerRepository
    private val today = LocalDate.of(2026, 12, 17)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FundMateDatabase::class.java)
            .addCallback(SEED_DEFAULT_WALLET)
            .allowMainThreadQueries()
            .build()
        repository =
            OfflineFirstLedgerRepository(
                db.transactionDao(),
                db.categoryDao(),
                db.budgetDao(),
                db.walletDao(),
                FakeTimeProvider(today)
            )
    }

    @After fun tearDown() = db.close()

    @Test fun add_thenObserveMonth_returnsModel() = runTest {
        val id = repository.add(NewTransaction(TransactionType.EXPENSE, 50_000, Category.FOOD, " Phở ", today))

        val month = repository.observeMonth(YearMonth.of(2026, 12)).first()

        assertEquals(1, month.size)
        with(month.single()) {
            assertEquals(id, this.id)
            assertEquals(50_000L, amount)
            assertEquals(Category.FOOD, category)
            assertEquals("Phở", note)
            assertEquals(today, date)
        }
    }

    @Test fun deleteThenRestore_bringsEntryBack() = runTest {
        repository.add(NewTransaction(TransactionType.INCOME, 100_000, Category.SALARY, "", today))
        val saved = repository.observeMonth(YearMonth.of(2026, 12)).first().single()

        repository.delete(saved.id)
        assertTrue(repository.observeMonth(YearMonth.of(2026, 12)).first().isEmpty())

        repository.restore(saved)
        assertEquals(listOf(saved), repository.observeMonth(YearMonth.of(2026, 12)).first())
    }

    @Test fun whoWasPaid_staysAfterAnEdit_andAfterUndo() = runTest {
        val payment = NewTransaction(TransactionType.EXPENSE, 45_000, Category.FOOD, "", today, payeeKey = "970422:09")
        val id = repository.add(payment)

        repository.update(id, payment.copy(amount = 50_000, payeeKey = null))
        val edited = checkNotNull(repository.getById(id))
        assertEquals(payment.payeeKey, edited.payeeKey)

        repository.delete(id)
        repository.restore(edited)
        assertEquals(edited, repository.getById(id))
    }

    @Test(expected = IllegalArgumentException::class)
    fun add_rejectsZeroAmount() = runTest {
        repository.add(NewTransaction(TransactionType.EXPENSE, 0, Category.FOOD, "", today))
    }

    @Test(expected = IllegalStateException::class)
    fun delete_rejectsEntryLinkedToGroup() = runTest {
        // A linked entry needs a real contribution (foreign key), so create one through the group repository.
        val time = FakeTimeProvider(today)
        val groups = OfflineFirstGroupRepository(
            db,
            db.groupDao(),
            db.contributionDao(),
            db.groupExpenseDao(),
            db.transactionDao(),
            time
        )
        val groupId = groups.createGroup(NewGroup("CLB", listOf(NewMember("Tôi", MemberRole.TREASURER, isMe = true))))
        val me = groups.observeMembers(groupId).first().single()
        groups.addContribution(NewContribution(groupId, me.id, 200_000, today, ""))
        val linked = repository.observeMonth(YearMonth.of(2026, 12)).first().single()

        repository.delete(linked.id)
    }

    @Test fun ac2_1_editAmount_updatesMonthTotal() = runTest {
        val id = repository.add(NewTransaction(TransactionType.EXPENSE, 50_000, Category.FOOD, "", today))

        repository.update(id, NewTransaction(TransactionType.EXPENSE, 80_000, Category.FOOD, " Phở bò ", today))

        val month = repository.observeMonth(YearMonth.of(2026, 12)).first()
        assertEquals(1, month.size)
        assertEquals(80_000L, MonthSummary.from(month).expense)
        assertEquals("Phở bò", month.single().note)
        assertEquals(month.single(), repository.getById(id))
    }

    @Test fun ac3_1_freshInstall_hasBuiltInCategoriesOfBothTypes() = runTest {
        val categories = repository.observeCategories().first()

        assertTrue(categories.any { it == Category.FOOD })
        assertTrue(categories.any { it == Category.SALARY })
    }

    @Test fun ac3_2_addedCategory_canBeUsedAndShowsItsName() = runTest {
        val badminton = repository.addCategory(TransactionType.EXPENSE, " Cầu lông ")

        repository.add(NewTransaction(TransactionType.EXPENSE, 60_000, badminton, "", today))

        assertEquals("Cầu lông", badminton.customName)
        assertTrue(badminton in repository.observeCategories().first())
        assertEquals(badminton, repository.observeMonth(YearMonth.of(2026, 12)).first().single().category)
    }

    @Test(expected = IllegalArgumentException::class)
    fun addCategory_rejectsDuplicateIgnoringCase() = runTest {
        repository.addCategory(TransactionType.EXPENSE, "Cầu lông")
        repository.addCategory(TransactionType.EXPENSE, "cầu LÔNG")
    }

    @Test fun addCategory_sameNameAllowedForOtherType() = runTest {
        repository.addCategory(TransactionType.EXPENSE, "Khác")
        repository.addCategory(TransactionType.INCOME, "Khác")
        assertEquals(2, repository.observeCategories().first().count { it.customName == "Khác" })
    }

    @Test(expected = IllegalArgumentException::class)
    fun add_rejectsUnknownCategory() = runTest {
        repository.add(
            NewTransaction(TransactionType.EXPENSE, 1_000, Category("nope", TransactionType.EXPENSE, "x"), "", today)
        )
    }

    @Test fun ac6_budget_setReplaceRemove() = runTest {
        repository.setBudget(Category.FOOD, 3_000_000)
        repository.setBudget(Category.FOOD, 2_000_000)
        assertEquals(listOf(Budget(Category.FOOD, 2_000_000)), repository.observeBudgets().first())

        repository.removeBudget(Category.FOOD.id, EARLY_MONTH)
        assertTrue(repository.observeBudgets().first().isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun ac6_2_budget_rejectsZero() = runTest {
        repository.setBudget(Category.FOOD, 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun budget_rejectsIncomeCategory() = runTest {
        repository.setBudget(Category.SALARY, 1_000)
    }

    /** AC32: a change from December on leaves November's limit as it was, and carries on into January. */
    @Test fun ac32_budgetChangedFromAMonth_keepsEarlierMonths() = runTest {
        repository.setBudget(Category.FOOD.id, 1_000_000, nov)
        repository.setBudget(Category.FOOD.id, 1_500_000, dec)

        assertEquals(listOf(Budget(Category.FOOD, 1_000_000)), repository.observeBudgets(nov).first().categories)
        assertEquals(listOf(Budget(Category.FOOD, 1_500_000)), repository.observeBudgets(dec).first().categories)
        assertEquals(listOf(Budget(Category.FOOD, 1_500_000)), repository.observeBudgets(jan).first().categories)
        assertTrue(repository.observeBudgets(oct).first().isEmpty)
    }

    /** AC37: a limit set for next month leaves this month without one. */
    @Test fun ac37_budgetFromNextMonth_leavesThisMonth() = runTest {
        repository.setBudget(Category.FOOD.id, 2_000_000, jan)

        assertTrue(repository.observeBudgets(dec).first().isEmpty)
        assertEquals(2_000_000L, repository.observeBudgets(jan).first().categories.single().amount)
    }

    @Test fun budgetSetFromAMonth_dropsChangesAlreadySetForLaterMonths() = runTest {
        repository.setBudget(Category.FOOD.id, 2_000_000, jan)
        repository.setBudget(Category.FOOD.id, 1_000_000, dec)

        assertEquals(1_000_000L, repository.observeBudgets(jan).first().categories.single().amount)
    }

    @Test fun budgetRemovedFromAMonth_keepsEarlierMonths() = runTest {
        repository.setBudget(Category.FOOD.id, 1_000_000, nov)
        repository.removeBudget(Category.FOOD.id, dec)

        assertEquals(1_000_000L, repository.observeBudgets(nov).first().categories.single().amount)
        assertTrue(repository.observeBudgets(dec).first().isEmpty)
        assertTrue(repository.observeBudgets(jan).first().isEmpty)

        // Set again later: it starts again from that month.
        repository.setBudget(Category.FOOD.id, 800_000, jan)
        assertTrue(repository.observeBudgets(dec).first().isEmpty)
        assertEquals(800_000L, repository.observeBudgets(jan).first().categories.single().amount)
    }

    @Test fun overallBudget_isSeparateFromCategories() = runTest {
        repository.setBudget(Budget.ALL_EXPENSES_ID, 10_000_000, dec)
        repository.setBudget(Category.FOOD.id, 3_000_000, dec)

        val month = repository.observeBudgets(dec).first()
        assertEquals(10_000_000L, month.overall)
        assertEquals(listOf(Budget(Category.FOOD, 3_000_000)), month.categories)

        repository.removeBudget(Budget.ALL_EXPENSES_ID, dec)
        assertEquals(null, repository.observeBudgets(dec).first().overall)
    }

    /** AC41: a wallet keeps its own limits, apart from those on every wallet. */
    @Test fun ac41_walletBudget_isSeparateFromAllWallets() = runTest {
        repository.setBudget(Category.FOOD.id, 2_000_000, dec)
        repository.setBudget(Category.FOOD.id, 500_000, dec, Wallet.DEFAULT_ID)

        assertEquals(listOf(Budget(Category.FOOD, 2_000_000)), repository.observeBudgets(dec).first().categories)
        assertEquals(
            listOf(Budget(Category.FOOD, 500_000)),
            repository.observeBudgets(dec, Wallet.DEFAULT_ID).first().categories
        )

        repository.removeBudget(Category.FOOD.id, dec, Wallet.DEFAULT_ID)
        assertTrue(repository.observeBudgets(dec, Wallet.DEFAULT_ID).first().isEmpty)
        assertEquals(listOf(Budget(Category.FOOD, 2_000_000)), repository.observeBudgets(dec).first().categories)
    }

    @Test(expected = IllegalArgumentException::class)
    fun budget_rejectsUnknownWallet() = runTest {
        repository.setBudget(Category.FOOD.id, 1_000, dec, "nope")
    }

    @Test(expected = IllegalArgumentException::class)
    fun budget_rejectsUnknownCategory() = runTest {
        repository.setBudget("nope", 1_000, dec)
    }

    @Test fun deleteCategory_movesEntriesToOtherAndRemovesBudget() = runTest {
        val coffee = repository.addCategory(TransactionType.EXPENSE, "Cà phê")
        repository.add(NewTransaction(TransactionType.EXPENSE, 30_000, coffee, "Sáng", today))
        repository.setBudget(coffee, 500_000)

        repository.deleteCategory(coffee)

        val entry = repository.observeMonth(YearMonth.of(2026, 12)).first().single()
        assertEquals(Category.otherFor(TransactionType.EXPENSE), entry.category)
        assertEquals(30_000L, entry.amount)
        assertTrue(repository.observeBudgets().first().isEmpty())
        assertTrue(repository.observeCategories().first().none { it.id == coffee.id })
    }

    @Test(expected = IllegalArgumentException::class)
    fun deleteCategory_rejectsBuiltIn() = runTest {
        repository.deleteCategory(Category.FOOD)
    }

    @Test fun ac45_addedCategory_keepsItsIcon_onEntriesToo() = runTest {
        val badminton = repository.addCategory(TransactionType.EXPENSE, "Cầu lông", CategoryIcon.BADMINTON)
        repository.add(NewTransaction(TransactionType.EXPENSE, 60_000, badminton, "", today))

        val saved = repository.observeCategories().first().single { it.id == badminton.id }
        assertEquals(CategoryIcon.BADMINTON, saved.icon)
        assertEquals(CategoryIcon.BADMINTON, repository.observeMonth(dec).first().single().category.icon)
    }

    @Test fun ac45_addedCategory_withoutIcon_hasNone() = runTest {
        val coffee = repository.addCategory(TransactionType.EXPENSE, "Cà phê")
        assertEquals(null, repository.observeCategories().first().single { it.id == coffee.id }.icon)
    }

    @Test fun ac46_updateCategory_changesNameAndIcon_everywhere() = runTest {
        val coffee = repository.addCategory(TransactionType.EXPENSE, "Cà phê")
        repository.add(NewTransaction(TransactionType.EXPENSE, 30_000, coffee, "", today))

        val updated = repository.updateCategory(coffee, " Trà sữa ", CategoryIcon.TEA)

        assertEquals("Trà sữa", updated.customName)
        assertEquals(CategoryIcon.TEA, updated.icon)
        assertEquals(updated, repository.observeCategories().first().single { it.id == coffee.id })
        assertEquals(updated, repository.observeMonth(dec).first().single().category)
    }

    @Test fun ac46_updateCategory_keepsOwnNameInOtherCase() = runTest {
        val coffee = repository.addCategory(TransactionType.EXPENSE, "Cà phê")
        val updated = repository.updateCategory(coffee, "CÀ PHÊ", CategoryIcon.COFFEE)
        assertEquals("CÀ PHÊ", updated.customName)
    }

    @Test fun ac46_updateCategory_canClearIcon() = runTest {
        val pets = repository.addCategory(TransactionType.EXPENSE, "Thú cưng", CategoryIcon.PETS)
        repository.updateCategory(pets, "Thú cưng", null)
        assertEquals(null, repository.observeCategories().first().single { it.id == pets.id }.icon)
    }

    @Test(expected = IllegalArgumentException::class)
    fun ac46_updateCategory_rejectsNameOfAnotherCategory() = runTest {
        repository.addCategory(TransactionType.EXPENSE, "Cầu lông")
        val coffee = repository.addCategory(TransactionType.EXPENSE, "Cà phê")
        repository.updateCategory(coffee, "cầu lông", null)
    }

    @Test(expected = IllegalArgumentException::class)
    fun ac46_updateCategory_rejectsBuiltIn() = runTest {
        repository.updateCategory(Category.FOOD, "Ăn ngoài", CategoryIcon.COFFEE)
    }

    @Test fun rolloverBudget_followsLastMonthsSpending() = runTest {
        repository.setBudget(Category.FOOD.id, 1_000_000, nov, rollover = true)
        val budgets = repository.observeBudgets(dec)
        assertEquals(2_000_000L, budgets.first().categories.single().amount)

        repository.add(NewTransaction(TransactionType.EXPENSE, 700_000, Category.FOOD, "", nov.atDay(10)))

        assertEquals(1_300_000L, budgets.first().categories.single().amount)
    }

    @Test fun spendingBetween_sumsExpensesPerCategory() = runTest {
        repository.add(NewTransaction(TransactionType.EXPENSE, 50_000, Category.FOOD, "", today))
        repository.add(NewTransaction(TransactionType.EXPENSE, 30_000, Category.FOOD, "", dec.atDay(1)))
        repository.add(NewTransaction(TransactionType.EXPENSE, 99_000, Category.FOOD, "", nov.atEndOfMonth()))
        repository.add(NewTransaction(TransactionType.INCOME, 5_000_000, Category.SALARY, "", today))

        assertEquals(mapOf(Category.FOOD.id to 80_000L), repository.spendingBetween(dec.atDay(1), today))
        assertEquals(
            mapOf(Category.FOOD.id to 80_000L),
            repository.spendingBetween(dec.atDay(1), today, Wallet.DEFAULT_ID)
        )
        assertTrue(repository.spendingBetween(dec.atDay(1), today, "nope").isEmpty())
    }
}
