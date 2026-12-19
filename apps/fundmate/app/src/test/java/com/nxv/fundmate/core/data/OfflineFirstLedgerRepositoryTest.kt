package com.nxv.fundmate.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.SEED_DEFAULT_WALLET
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.MonthSummary
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.testing.FakeTimeProvider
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

        repository.removeBudget(Category.FOOD.id)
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
}
