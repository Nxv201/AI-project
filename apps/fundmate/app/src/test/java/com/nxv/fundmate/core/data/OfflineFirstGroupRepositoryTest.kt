package com.nxv.fundmate.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.SEED_DEFAULT_WALLET
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.GuestPayment
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import com.nxv.fundmate.core.model.NewMember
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

/** Repository + Room together: the group fund rules and the link to the personal ledger. */
@RunWith(AndroidJUnit4::class)
class OfflineFirstGroupRepositoryTest {
    private lateinit var db: FundMateDatabase
    private lateinit var groups: OfflineFirstGroupRepository
    private lateinit var ledger: OfflineFirstLedgerRepository
    private val today = LocalDate.of(2026, 12, 17)
    private val month = YearMonth.of(2026, 12)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FundMateDatabase::class.java)
            .addCallback(SEED_DEFAULT_WALLET)
            .allowMainThreadQueries()
            .build()
        val time = FakeTimeProvider(today)
        groups = OfflineFirstGroupRepository(
            db,
            db.groupDao(),
            db.contributionDao(),
            db.groupExpenseDao(),
            db.transactionDao(),
            time
        )
        ledger =
            OfflineFirstLedgerRepository(db.transactionDao(), db.categoryDao(), db.budgetDao(), db.walletDao(), time)
    }

    @After fun tearDown() = db.close()

    private suspend fun badmintonClub(): String = groups.createGroup(
        NewGroup(
            name = "CLB cầu lông",
            members = listOf(
                NewMember("An", MemberRole.MEMBER, isMe = false),
                NewMember("Tôi", MemberRole.TREASURER, isMe = true),
                NewMember("Bình", MemberRole.MEMBER, isMe = false),
                NewMember("Chi", MemberRole.MEMBER, isMe = false)
            )
        )
    )

    @Test fun ac1_createGroup_meFirst_zeroFund() = runTest {
        val id = badmintonClub()

        val summary = groups.observeGroups().first().single()
        assertEquals("CLB cầu lông", summary.group.name)
        assertEquals(0L, summary.fund)
        val members = groups.observeMembers(id).first()
        assertEquals(listOf("Tôi", "An", "Bình", "Chi"), members.map { it.name })
        assertEquals(listOf(0, 1, 2, 3), members.map { it.position })
        assertEquals(1, members.count { it.isMe })
    }

    @Test fun ac3_specExample_fundInList() = runTest {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        members.forEach { groups.addContribution(NewContribution(id, it.id, 200_000, today, "")) }
        groups.addExpense(NewGroupExpense(id, "Thuê sân", 300_000, null, members.take(3).map { it.id }, today, ""))

        assertEquals(500_000L, groups.observeGroups().first().single().fund)
        val shares = groups.observeExpenses(id).first().single().shares
        assertEquals(300_000L, shares.sumOf { it.amount })
    }

    @Test fun ac6_myContributionGoesToPersonalLedger_andIsRemovedWithIt() = runTest {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        val me = members.first { it.isMe }
        val an = members.first { it.name == "An" }

        val myContribution = groups.addContribution(NewContribution(id, me.id, 200_000, today, ""))
        groups.addContribution(NewContribution(id, an.id, 200_000, today, ""))

        val personal = ledger.observeMonth(month).first().single()
        assertEquals(200_000L, personal.amount)
        assertEquals(Category.GROUP_FUND, personal.category)
        assertEquals("Đóng quỹ CLB cầu lông", personal.note)
        assertTrue(personal.isLinkedToGroup)

        groups.deleteContribution(myContribution)
        assertTrue(ledger.observeMonth(month).first().isEmpty())
        assertEquals(200_000L, groups.observeGroups().first().single().fund)
    }

    @Test fun ac5_mePayingAnExpense_writesNoPersonalEntry() = runTest {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        groups.addExpense(NewGroupExpense(id, "Cầu", 90_000, members.first().id, members.map { it.id }, today, ""))

        assertTrue(ledger.observeMonth(month).first().isEmpty())
        assertEquals(0L, groups.observeGroups().first().single().fund)
    }

    @Test fun ac7_deleteExpenseRemovesShares() = runTest {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        val expense = groups.addExpense(NewGroupExpense(id, "Sân", 100_000, null, members.map { it.id }, today, ""))

        groups.deleteExpense(expense)

        assertTrue(groups.observeExpenses(id).first().isEmpty())
        db.query("SELECT COUNT(*) FROM expense_shares", null).use { cursor ->
            cursor.moveToFirst()
            assertEquals(0, cursor.getInt(0))
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun createGroup_needsExactlyOneMe() = runTest {
        groups.createGroup(NewGroup("X", listOf(NewMember("A", MemberRole.TREASURER, isMe = false))))
    }

    @Test(expected = IllegalArgumentException::class)
    fun addContribution_rejectsMemberOfAnotherGroup() = runTest {
        val first = badmintonClub()
        val second = badmintonClub()
        val outsider = groups.observeMembers(second).first().first()
        groups.addContribution(NewContribution(first, outsider.id, 1, today, ""))
    }

    @Test fun guests_ac1_ac3_ac4_splitPayIntoFund_andAreDeletedWithExpense() = runTest {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        members.forEach { groups.addContribution(NewContribution(id, it.id, 200_000, today, "")) }
        val expense = groups.addExpense(
            NewGroupExpense(id, "Thuê sân", 400_000, null, members.take(3).map { it.id }, today, "", listOf(" Dũng "))
        )

        assertEquals(500_000L, groups.observeGroups().first().single().fund)
        val saved = groups.observeExpenses(id).first().single()
        assertEquals(listOf(GuestPayment("Dũng", 100_000)), saved.guests)
        assertEquals(listOf(100_000L, 100_000L, 100_000L), saved.shares.map { it.amount })

        groups.deleteExpense(expense)
        assertEquals(800_000L, groups.observeGroups().first().single().fund)
        db.query("SELECT COUNT(*) FROM guest_payments", null).use { cursor ->
            cursor.moveToFirst()
            assertEquals(0, cursor.getInt(0))
        }
    }

    @Test fun guests_remainderGoesToMembersFirst_andGuestOnlyIsAllowed() = runTest {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        groups.addExpense(
            NewGroupExpense(
                id,
                "Sân",
                100_000,
                null,
                members.take(2).map {
                    it.id
                },
                today,
                "",
                listOf("Dũng")
            )
        )
        groups.addExpense(NewGroupExpense(id, "Cầu", 50_000, null, emptyList(), today, "", listOf("Em")))

        val expenses = groups.observeExpenses(id).first().associateBy { it.title }
        assertEquals(listOf(33_334L, 33_333L), expenses.getValue("Sân").shares.map { it.amount })
        assertEquals(33_333L, expenses.getValue("Sân").guestTotal)
        assertEquals(50_000L, expenses.getValue("Cầu").guestTotal)
    }

    @Test(expected = IllegalArgumentException::class)
    fun guests_duplicateNamesRejected() = runTest {
        val id = badmintonClub()
        val me = groups.observeMembers(id).first().first()
        groups.addExpense(NewGroupExpense(id, "Sân", 100_000, null, listOf(me.id), today, "", listOf("Dũng", "dũng ")))
    }
}
