package com.nxv.fundmate.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.SEED_DEFAULT_WALLET
import com.nxv.fundmate.core.domain.GroupBalanceCalculator
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.EditedMember
import com.nxv.fundmate.core.model.ExpenseShare
import com.nxv.fundmate.core.model.GroupBalance
import com.nxv.fundmate.core.model.GroupEdit
import com.nxv.fundmate.core.model.GroupExpenseKind
import com.nxv.fundmate.core.model.GuestPayment
import com.nxv.fundmate.core.model.LinkedEntry
import com.nxv.fundmate.core.model.Member
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.NewWallet
import com.nxv.fundmate.core.model.PersonalEntry
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletType
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.addContribution
import com.nxv.fundmate.testing.deleteContribution
import com.nxv.fundmate.testing.newIncome
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    private lateinit var wallets: OfflineFirstWalletRepository
    private val today = LocalDate.of(2026, 12, 17)
    private val month = YearMonth.of(2026, 12)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FundMateDatabase::class.java)
            .addCallback(SEED_DEFAULT_WALLET)
            .allowMainThreadQueries()
            .build()
        val time = FakeTimeProvider(today)
        groups = OfflineFirstGroupRepository(db, db.groupDao(), db.contributionDao(), db.groupExpenseDao(), time)
        ledger =
            OfflineFirstLedgerRepository(db.transactionDao(), db.categoryDao(), db.budgetDao(), db.walletDao(), time)
        wallets = OfflineFirstWalletRepository(db, db.walletDao(), time)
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

    /** The example of docs/SPEC.md: everyone paid 200.000 yesterday, today 300.000 from the fund for all but Chi. */
    private suspend fun clubWithEntries(): Pair<String, List<Member>> {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        val yesterday = today.minusDays(1)
        members.forEach { groups.addContribution(NewContribution(id, it.id, 200_000, yesterday, "")) }
        groups.addExpense(NewGroupExpense(id, "Thuê sân", 300_000, null, members.take(3).map { it.id }, today, ""))
        return id to members
    }

    private suspend fun fund() = groups.observeGroups().first().single().fund

    /** What the page of the group shows. */
    private suspend fun detail(id: String, members: List<Member>): GroupBalance = GroupBalanceCalculator.calculate(
        members,
        groups.observeContributions(id).first(),
        groups.observeExpenses(id).first()
    )

    private suspend fun balances(id: String, members: List<Member>): List<Long> {
        val balance = detail(id, members)
        return members.map { balance.perMember.getValue(it.id) }
    }

    @Test fun ac98_severalPeoplePayInAtOnce() = runTest {
        val (id, members) = clubWithEntries()
        val before = groups.observeContributions(id).first().map { it.id }.toSet()

        val ids = groups.addContributions(members.drop(1).map { NewContribution(id, it.id, 200_000, today, "") })

        val added = groups.observeContributions(id).first().filterNot { it.id in before }
        assertEquals(ids.toSet(), added.map { it.id }.toSet())
        assertEquals(members.drop(1).map { it.id }.toSet(), added.map { it.memberId }.toSet())
        assertEquals(1, added.map { it.createdAt }.distinct().size)
        assertEquals(1_100_000L, fund())
        assertEquals(listOf(100_000L, 300_000L, 300_000L, 400_000L), balances(id, members))
        assertEquals(1, ledger.observeMonth(month).first().size)

        groups.addContributions(members.map { NewContribution(id, it.id, 50_000, today, "") })
        assertEquals(listOf(50_000L, 200_000L), ledger.observeMonth(month).first().map { it.amount })
    }

    @Test fun ac98_oneStrangerInTheList_savesNothing() = runTest {
        val (id, members) = clubWithEntries()
        val stranger = NewContribution(id, "nobody", 200_000, today, "")

        val result = runCatching {
            groups.addContributions(members.map { stranger.copy(memberId = it.id) } + stranger)
        }

        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertEquals(500_000L, fund())
        assertEquals(1, ledger.observeMonth(month).first().size)
    }

    @Test fun ac100_contributionsOfOneMonth() = runTest {
        val id = badmintonClub()
        val me = groups.observeMembers(id).first().first()
        listOf("2026-11-30", "2026-12-01", "2026-12-31", "2027-01-01").forEach {
            groups.addContribution(NewContribution(id, me.id, 1_000, LocalDate.parse(it), ""))
        }

        val days = groups.observeContributions(id, month).first().map { it.date.toString() }

        assertEquals(listOf("2026-12-31", "2026-12-01"), days)
        assertEquals(4, groups.observeContributions(id).first().size)
    }

    @Test fun ac102_deletingEverythingSavedTogether_leavesTheRest() = runTest {
        val (id, members) = clubWithEntries()
        val wrong = groups.addContributions(members.take(3).map { NewContribution(id, it.id, 250_000, today, "") })
        assertEquals(2, ledger.observeMonth(month).first().size)

        groups.deleteContributions(wrong)

        assertEquals(500_000L, fund())
        assertEquals(4, groups.observeContributions(id).first().size)
        assertEquals(200_000L, ledger.observeMonth(month).first().single().amount)
    }

    @Test fun ac102_deletingOneOfThem_leavesTheOthers() = runTest {
        val (id, members) = clubWithEntries()
        val wrong = groups.addContributions(members.take(3).map { NewContribution(id, it.id, 250_000, today, "") })

        groups.deleteContributions(listOf(wrong[1]))

        assertEquals(1_000_000L, fund())
        assertEquals(listOf(350_000L, 100_000L, 350_000L, 200_000L), balances(id, members))
        assertEquals(2, ledger.observeMonth(month).first().size)
    }

    @Test fun ac105_editingAContribution_movesOnlyThatMember() = runTest {
        val (id, members) = clubWithEntries()
        val an = members[1]
        val before = groups.observeContributions(id).first().single { it.memberId == an.id }

        groups.updateContribution(before.id, NewContribution(id, an.id, 250_000, before.date, " Đợt 1 "))

        assertEquals(550_000L, fund())
        assertEquals(listOf(100_000L, 150_000L, 100_000L, 200_000L), balances(id, members))
        assertEquals(4, groups.observeContributions(id).first().size)
        assertEquals(1, groups.observeExpenses(id).first().size)
        assertEquals(before.copy(amount = 250_000, note = "Đợt 1"), groups.getContribution(before.id))
        assertEquals(200_000L, ledger.observeMonth(month).first().single().amount)
    }

    @Test fun ac106_editingAnExpense_splitsItAgainFromScratch() = runTest {
        val (id, members) = clubWithEntries()
        val before = groups.observeExpenses(id).first().single()
        val everyone = members.map { it.id }

        groups.updateExpense(
            before.id,
            NewGroupExpense(id, "Thuê sân", 360_000, null, everyone, today, "", listOf("Dũng"))
        )

        val split = checkNotNull(groups.getExpense(before.id))
        assertEquals(listOf(split), groups.observeExpenses(id).first())
        assertEquals(everyone.map { ExpenseShare(it, 72_000) }, split.shares)
        assertEquals(listOf(GuestPayment("Dũng", 72_000)), split.guests)
        assertEquals(before.createdAt, split.createdAt)
        assertEquals(512_000L, fund())
        assertEquals(512_000L, detail(id, members).fund)
        assertEquals(List(4) { 128_000L }, balances(id, members))

        val (an, chi) = listOf(everyone[1], everyone[3])
        groups.updateExpense(before.id, NewGroupExpense(id, "Thuê sân", 300_000, an, listOf(chi), today, ""))

        val moved = groups.observeExpenses(id).first().single()
        assertEquals(listOf(ExpenseShare(chi, 300_000)), moved.shares)
        assertTrue(moved.guests.isEmpty())
        assertEquals(800_000L, fund())
        assertEquals(listOf(200_000L, 500_000L, 200_000L, -100_000L), balances(id, members))
    }

    @Test fun ac107_editingOnlyTheTitle_keepsEveryShareToTheDong() = runTest {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        val input = NewGroupExpense(id, "Sân", 100_000, null, members.take(3).map { it.id }, today, "")
        val expense = groups.addExpense(input)
        val before = checkNotNull(groups.getExpense(expense))
        assertEquals(listOf(33_334L, 33_333L, 33_333L), before.shares.map { it.amount })

        groups.updateExpense(expense, input.copy(title = "Sân số 2"))

        assertEquals(before.copy(title = "Sân số 2"), groups.getExpense(expense))
    }

    @Test fun ac108_editingMyContribution_changesItsPersonalEntryInPlace() = runTest {
        val id = badmintonClub()
        val me = groups.observeMembers(id).first().first()
        val contribution = groups.addContribution(NewContribution(id, me.id, 200_000, today, ""))
        val before = ledger.observeMonth(month).first().single()
        // Another wallet is now the one new entries go into.
        val bank = wallets.add(NewWallet("MB", WalletType.BANK, 0))
        val lunch = ledger.add(NewTransaction(TransactionType.EXPENSE, 45_000, Category.FOOD, "", today, bank))
        assertEquals(bank, wallets.defaultWalletId())
        // The entry stays where it is, even once its wallet is put away.
        wallets.setArchived(Wallet.DEFAULT_ID, true)

        val yesterday = today.minusDays(1)
        groups.updateContribution(contribution, NewContribution(id, me.id, 150_000, yesterday, "Đợt 1"))

        val after = ledger.observeMonth(month).first().single { it.id != lunch }
        assertEquals(before.copy(amount = 150_000, date = yesterday), after)
        assertEquals(Wallet.DEFAULT_ID, after.walletId)
        assertEquals(LinkedEntry(150_000, Wallet.DEFAULT_ID), groups.getContribution(contribution)?.personal)
    }

    @Test fun ac109_handingMyContributionToAn_andBack() = runTest {
        val id = badmintonClub()
        val (me, an) = groups.observeMembers(id).first()
        val mine = NewContribution(id, me.id, 150_000, today, "")
        val contribution = groups.addContribution(mine)

        groups.updateContribution(contribution, mine.copy(memberId = an.id))
        assertTrue(ledger.observeMonth(month).first().isEmpty())
        assertNull(groups.getContribution(contribution)?.personal)
        assertEquals(150_000L, fund())

        groups.updateContribution(contribution, mine)
        val personal = ledger.observeMonth(month).first().single()
        assertEquals(150_000L, personal.amount)
        assertEquals("Đóng quỹ CLB cầu lông", personal.note)
        assertEquals(contribution, personal.sourceContributionId)
        assertEquals(LinkedEntry(150_000, Wallet.DEFAULT_ID), groups.getContribution(contribution)?.personal)
        assertEquals(150_000L, fund())
    }

    @Test fun ac129_iChooseTheWallet_orNoPersonalEntry() = runTest {
        val (id, members) = clubWithEntries()
        val bank = wallets.add(NewWallet("MB", WalletType.BANK, 0))
        val mine = NewContribution(id, members.first().id, 100_000, today, "")

        val contribution = groups.addContribution(mine.copy(personal = PersonalEntry.InWallet(bank)))
        assertEquals(LinkedEntry(100_000, bank), groups.getContribution(contribution)?.personal)

        groups.addContribution(mine.copy(personal = PersonalEntry.None))
        assertEquals(700_000L, fund())
        assertEquals(2, ledger.observeMonth(month).first().size)

        groups.updateContribution(contribution, mine.copy(personal = PersonalEntry.None))
        assertNull(groups.getContribution(contribution)?.personal)
        assertEquals(700_000L, fund())
        assertEquals(1, ledger.observeMonth(month).first().size)
    }

    @Test fun ac130_myContribution_canStayInAnArchivedWallet_butNotMoveIntoOne() = runTest {
        val id = badmintonClub()
        val me = groups.observeMembers(id).first().first()
        val (bank, other) = listOf("MB", "Momo").map { wallets.add(NewWallet(it, WalletType.BANK, 0)) }
        val mine = NewContribution(id, me.id, 200_000, today, "", PersonalEntry.InWallet(bank))
        val contribution = groups.addContribution(mine)
        val before = ledger.observeMonth(month).first().single()
        listOf(bank, other).forEach { wallets.setArchived(it, true) }

        groups.updateContribution(contribution, mine.copy(amount = 150_000))
        assertEquals(before.copy(amount = 150_000), ledger.observeMonth(month).first().single())

        val intoArchived = mine.copy(personal = PersonalEntry.InWallet(other))
        val results = listOf(
            runCatching { groups.updateContribution(contribution, intoArchived) },
            runCatching { groups.addContribution(intoArchived) }
        )
        assertTrue(results.all { it.exceptionOrNull() is IllegalArgumentException })
        assertEquals(150_000L, fund())

        groups.updateContribution(contribution, mine.copy(personal = PersonalEntry.InWallet(Wallet.DEFAULT_ID)))
        assertEquals(before.copy(walletId = Wallet.DEFAULT_ID), ledger.observeMonth(month).first().single())
    }

    private suspend fun payOut(
        id: String,
        member: Member,
        amount: Long,
        personal: PersonalEntry = PersonalEntry.Default,
        date: LocalDate = today
    ): String = groups.addContribution(NewContribution(id, member.id, -amount, date, "", personal))

    /** The member pays [amount] out of pocket for something that [forWhom] carries. */
    private suspend fun advance(id: String, member: Member, amount: Long, forWhom: Member = member): String =
        groups.addExpense(NewGroupExpense(id, "Cầu", amount, member.id, listOf(forWhom.id), today, ""))

    private suspend fun incomes() =
        ledger.observeMonth(month).first().filter { it.type == TransactionType.INCOME }.map { it.amount to it.walletId }

    @Test fun ac132_givingAnTheirMoneyBack_takesItOutOfTheFund() = runTest {
        val (id, members) = clubWithEntries()
        val before = ledger.observeMonth(month).first()

        payOut(id, members[1], 100_000)

        assertEquals(400_000L, fund())
        assertEquals(400_000L, detail(id, members).fund)
        assertEquals(listOf(100_000L, 0L, 100_000L, 200_000L), balances(id, members))
        assertEquals(before, ledger.observeMonth(month).first())
    }

    @Test fun ac133_whatIGetBack_isIncomeInTheWalletIChose_untilItIsDeleted() = runTest {
        val (id, members) = clubWithEntries()
        val bank = wallets.add(NewWallet("MB", WalletType.BANK, 0))

        val payout = payOut(id, members.first(), 100_000, PersonalEntry.InWallet(bank))

        val income = ledger.observeMonth(month).first().single { it.type == TransactionType.INCOME }
        assertEquals(Category.otherFor(TransactionType.INCOME), income.category)
        assertEquals("CLB cầu lông trả lại", income.note)
        assertEquals(listOf(100_000L to bank), incomes())
        assertTrue(income.isLinkedToGroup && !income.isEditable)
        assertTrue(runCatching { ledger.delete(income.id) }.isFailure)

        groups.deleteContribution(payout)
        assertTrue(incomes().isEmpty())
        assertEquals(500_000L, fund())
    }

    @Test fun ac134_onlyWhatIDidNotPayOutOfPocket_isIncome() = runTest {
        val id = badmintonClub()
        val members = groups.observeMembers(id).first()
        val me = members.first()
        val bank = wallets.add(NewWallet("MB", WalletType.BANK, 0))
        groups.addContribution(NewContribution(id, me.id, 2_000_000, today, ""))
        advance(id, me, 500_000)
        groups.addExpense(NewGroupExpense(id, "Sân", 1_300_000, null, listOf(me.id), today, ""))

        payOut(id, me, 700_000, PersonalEntry.InWallet(bank))

        assertEquals(0L, fund())
        assertEquals(listOf(0L, 0L, 0L, 0L), balances(id, members))
        assertEquals(listOf(200_000L to bank), incomes())
        assertEquals(200_000L, db.walletDao().sumOf(bank))
    }

    /** The first payout is dated before the advance it pays back: what counts is when each was recorded. */
    @Test fun ac135_ac136_ac138_myOwnMoneyComesBackOnce_thenItIsIncomeAgain() = runTest {
        val id = badmintonClub()
        val (me, an) = groups.observeMembers(id).first()
        advance(id, me, 300_000, forWhom = an)

        payOut(id, me, 300_000, date = today.minusDays(2))
        assertTrue(ledger.observeMonth(month).first().isEmpty())

        groups.addContribution(NewContribution(id, me.id, 400_000, today, ""))
        payOut(id, me, 400_000)
        assertEquals(listOf(400_000L to Wallet.DEFAULT_ID), incomes())
    }

    @Test fun ac137_beingPaidTooMuchOnce_doesNotCountAgainstALaterAdvance() = runTest {
        val id = badmintonClub()
        val (me, an) = groups.observeMembers(id).first()
        payOut(id, me, 350_000, PersonalEntry.None)
        advance(id, me, 350_000, forWhom = an)

        payOut(id, me, 250_000)

        assertTrue(ledger.observeMonth(month).first().isEmpty())
    }

    @Test fun ac139_savingAPayoutAgain_looksOnlyAtWhatWasRecordedBefore() = runTest {
        val id = badmintonClub()
        val (me, an) = groups.observeMembers(id).first()
        val bank = wallets.add(NewWallet("MB", WalletType.BANK, 0))
        val inBank = PersonalEntry.InWallet(bank)
        val advance = advance(id, me, 300_000, forWhom = an)
        val allMine = payOut(id, me, 300_000, inBank)
        advance(id, me, 100_000, forWhom = an)
        val partMine = payOut(id, me, 250_000, inBank)
        advance(id, me, 300_000, forWhom = an)
        val before = ledger.observeMonth(month).first()
        assertEquals(listOf(150_000L), before.map { it.amount })

        listOf(allMine to 300_000L, partMine to 250_000L).forEach { (payout, amount) ->
            groups.updateContribution(payout, NewContribution(id, me.id, -amount, today, "", inBank))
        }
        assertEquals(before, ledger.observeMonth(month).first())

        // The first advance was really 100.000, so 200.000 of the first payout was income after all.
        groups.updateExpense(advance, NewGroupExpense(id, "Cầu", 100_000, me.id, listOf(an.id), today, ""))
        groups.updateContribution(allMine, NewContribution(id, me.id, -300_000, today, "", inBank))
        assertEquals(LinkedEntry(200_000, bank), groups.getContribution(allMine)?.personal)
    }

    @Test fun moneyGivenBack_staysThat_andTheSameMembers() = runTest {
        val (id, members) = clubWithEntries()
        val (me, an) = members
        val payout = payOut(id, an, 50_000)
        val paidIn = groups.observeContributions(id).first().first { !it.isPayout }.id
        fun input(member: Member, amount: Long) = NewContribution(id, member.id, amount, today, "")

        val results = listOf(input(an, 50_000), input(me, -50_000), input(an, 0))
            .map { runCatching { groups.updateContribution(payout, it) } } +
            runCatching { groups.updateContribution(paidIn, input(an, -50_000)) } +
            runCatching { groups.addContributions(listOf(input(me, -1), input(an, -1))) }

        assertTrue(results.all { it.exceptionOrNull() is IllegalArgumentException })
        assertEquals(450_000L, fund())
        groups.updateContribution(payout, input(an, -60_000))
        assertEquals(440_000L, fund())
    }

    @Test fun ac145_moneyThatIsNobodys_goesToEveryone_andIsNotPayingIn() = runTest {
        val (id, members) = clubWithEntries()
        val paidIn = groups.observeContributions(id).first()

        val income = groups.addExpense(newIncome(id, 500_000, members.map { it.id }, today, " Tài trợ "))

        assertEquals(1_000_000L, fund())
        assertEquals(1_000_000L, detail(id, members).fund)
        assertEquals(listOf(225_000L, 225_000L, 225_000L, 325_000L), balances(id, members))
        assertEquals(paidIn, groups.observeContributions(id).first())
        assertEquals(1, ledger.observeMonth(month).first().size)
        with(groups.observeExpenses(id).first().first()) {
            assertEquals(income, this.id)
            assertEquals(GroupExpenseKind.INCOME, kind)
            assertEquals("Tài trợ", note)
            assertNull(paidByMemberId)
        }
        assertEquals(2, groups.observeExpenses(id).first().size)

        groups.deleteExpense(income)
        assertEquals(500_000L, fund())
        assertEquals(listOf(100_000L, 100_000L, 100_000L, 200_000L), balances(id, members))
    }

    @Test fun ac146_incomeForSomeOnly_leavesTheOthersAsTheyWere() = runTest {
        val (id, members) = clubWithEntries()

        groups.addExpense(newIncome(id, 300_000, members.take(3).map { it.id }, today))

        assertEquals(800_000L, fund())
        assertEquals(List(4) { 200_000L }, balances(id, members))
    }

    @Test fun ac147_editingAnIncome_countsWhoLeftSince_andNobodyNew() = runTest {
        val (id, members) = clubWithEntries()
        val everyone = members.map { it.id }
        val income = groups.addExpense(newIncome(id, 500_000, everyone, today, "Tài trợ"))
        val people = members.dropLast(1).map { EditedMember(it.id, it.name, it.role) } +
            EditedMember(null, "Em", MemberRole.MEMBER)
        OfflineFirstGroupAdminRepository(db, FakeTimeProvider(today)).updateGroup(GroupEdit(id, "CLB", people))

        groups.updateExpense(income, newIncome(id, 600_000, everyone, today))

        val now = groups.observeMembers(id).first()
        assertEquals(listOf("Tôi", "An", "Bình", "Chi", "Em"), now.map { it.name })
        assertEquals(listOf(250_000L, 250_000L, 250_000L, 350_000L, 0L), balances(id, now))
        assertEquals(1_100_000L, fund())
        assertEquals("", groups.getExpense(income)?.note)
    }

    @Test fun income_thatDoesNotDivideEvenly_stillAddsUp() = runTest {
        val (id, members) = clubWithEntries()
        val sharers = members.take(3).map { it.id }

        val income = groups.addExpense(newIncome(id, 100_000, sharers, today))

        assertEquals(listOf(-33_334L, -33_333L, -33_333L), groups.getExpense(income)?.shares?.map { it.amount })
        assertEquals(600_000L, fund())
        assertEquals(fund(), balances(id, members).sum())
    }

    @Test fun income_whatMakesNoSense_isRefused_andNothingBecomesAnotherKind() = runTest {
        val (id, members) = clubWithEntries()
        val everyone = members.map { it.id }
        val court = groups.observeExpenses(id).first().single()
        val income = groups.addExpense(newIncome(id, 90_000, everyone, today))
        val good = newIncome(id, 90_000, everyone, today)
        val before = groups.observeExpenses(id).first()

        val results = listOf(
            good.copy(paidByMemberId = everyone[1]),
            good.copy(guestNames = listOf("Dũng")),
            good.copy(participantIds = emptyList()),
            good.copy(amount = 0),
            good.copy(amount = -90_000),
            good.copy(kind = GroupExpenseKind.SHARE_OUT, paidByMemberId = everyone[1])
        ).map { runCatching { groups.addExpense(it) } } +
            runCatching { groups.updateExpense(court.id, good) } +
            runCatching { groups.updateExpense(income, good.copy(kind = GroupExpenseKind.EXPENSE)) }

        assertTrue(results.all { it.exceptionOrNull() is IllegalArgumentException })
        assertEquals(before, groups.observeExpenses(id).first())
    }

    @Test fun editing_whatMakesNoSense_changesNothing() = runTest {
        val (id, members) = clubWithEntries()
        val stranger = groups.observeMembers(badmintonClub()).first().last()
        val contribution = groups.observeContributions(id).first().first()
        val expense = groups.observeExpenses(id).first().single()
        val everyone = members.map { it.id }

        val results = listOf(
            runCatching {
                groups.updateContribution(contribution.id, NewContribution(id, stranger.id, 1, today, ""))
            },
            runCatching {
                val input = NewContribution(stranger.groupId, stranger.id, 1, today, "")
                groups.updateContribution(contribution.id, input)
            },
            runCatching { groups.updateContribution("gone", NewContribution(id, everyone[0], 1, today, "")) },
            runCatching {
                groups.updateExpense(
                    expense.id,
                    NewGroupExpense(id, "Sân", 1, null, everyone + stranger.id, today, "")
                )
            },
            runCatching { groups.updateExpense(expense.id, NewGroupExpense(id, "Sân", 0, null, everyone, today, "")) },
            runCatching { groups.updateExpense(expense.id, NewGroupExpense(id, "Sân", -1, null, everyone, today, "")) },
            // Refused by the split, after the old shares were already taken out: they must come back.
            runCatching {
                groups.updateExpense(expense.id, NewGroupExpense(id, "Sân", 1, null, emptyList(), today, ""))
            }
        )

        assertTrue(results.all { it.exceptionOrNull() is IllegalArgumentException })
        assertEquals(contribution, groups.getContribution(contribution.id))
        assertEquals(expense, groups.getExpense(expense.id))
        assertEquals(1, ledger.observeMonth(month).first().size)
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
