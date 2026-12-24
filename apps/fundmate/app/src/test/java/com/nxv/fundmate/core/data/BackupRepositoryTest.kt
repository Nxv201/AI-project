package com.nxv.fundmate.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nxv.fundmate.core.backup.BackupSerializer
import com.nxv.fundmate.core.backup.InvalidBackupException
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.SEED_DEFAULT_WALLET
import com.nxv.fundmate.core.database.entity.ContributionEntity
import com.nxv.fundmate.core.database.entity.ExpenseShareEntity
import com.nxv.fundmate.core.database.entity.GroupExpenseEntity
import com.nxv.fundmate.core.database.entity.TransactionEntity
import com.nxv.fundmate.core.model.Budget
import com.nxv.fundmate.core.model.BudgetPeriodKind
import com.nxv.fundmate.core.model.BudgetSpan
import com.nxv.fundmate.core.model.Category
import com.nxv.fundmate.core.model.CategoryIcon
import com.nxv.fundmate.core.model.CreditCardTerms
import com.nxv.fundmate.core.model.DebtDirection
import com.nxv.fundmate.core.model.DefaultCategory
import com.nxv.fundmate.core.model.EditedMember
import com.nxv.fundmate.core.model.GroupEdit
import com.nxv.fundmate.core.model.GroupExpenseKind
import com.nxv.fundmate.core.model.MemberRole
import com.nxv.fundmate.core.model.NewContribution
import com.nxv.fundmate.core.model.NewDebt
import com.nxv.fundmate.core.model.NewGroup
import com.nxv.fundmate.core.model.NewGroupExpense
import com.nxv.fundmate.core.model.NewMember
import com.nxv.fundmate.core.model.NewTransaction
import com.nxv.fundmate.core.model.NewTransfer
import com.nxv.fundmate.core.model.NewWallet
import com.nxv.fundmate.core.model.TransactionType
import com.nxv.fundmate.core.model.Wallet
import com.nxv.fundmate.core.model.WalletType
import com.nxv.fundmate.testing.FakeTimeProvider
import com.nxv.fundmate.testing.addContribution
import com.nxv.fundmate.testing.newIncome
import com.nxv.fundmate.testing.observeBudgets
import com.nxv.fundmate.testing.setBudget
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupRepositoryTest {
    private val today = LocalDate.of(2026, 12, 17)
    private val opened = mutableListOf<FundMateDatabase>()

    private class App(val db: FundMateDatabase, time: FakeTimeProvider) {
        val ledger =
            OfflineFirstLedgerRepository(db.transactionDao(), db.categoryDao(), db.budgetDao(), db.walletDao(), time)
        val wallets = OfflineFirstWalletRepository(db, db.walletDao(), time)
        val groups = OfflineFirstGroupRepository(db, db.groupDao(), db.contributionDao(), db.groupExpenseDao(), time)
        val admin = OfflineFirstGroupAdminRepository(db, time)
        val backup = BackupRepository(db, db.backupDao(), time)
        val debts = OfflineFirstDebtRepository(db, db.debtDao(), time)
        val savings = OfflineFirstSavingsRepository(db, db.savingsDao(), time)
    }

    private fun newApp(): App {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), FundMateDatabase::class.java)
            .addCallback(SEED_DEFAULT_WALLET)
            .allowMainThreadQueries()
            .build()
        opened += db
        return App(db, FakeTimeProvider(today))
    }

    @After fun tearDown() = opened.forEach { it.close() }

    /** Personal entries, an added category, and a group with a "me" contribution, an expense and a guest. */
    private suspend fun App.fill() {
        val badminton = ledger.addCategory(TransactionType.EXPENSE, "Cầu lông")
        ledger.setBudget(Category.FOOD, 3_000_000)
        ledger.setBudget(badminton, 500_000)
        val loan = debts.addDebt(NewDebt("An", DebtDirection.LENT, 500_000, today, ""))
        debts.addPayment(loan, 200_000, today)
        val car = savings.addGoal("Mua xe", 20_000_000)
        savings.deposit(car, 5_000_000)
        ledger.add(NewTransaction(TransactionType.INCOME, 10_000_000, Category.SALARY, "", today))
        ledger.add(NewTransaction(TransactionType.EXPENSE, 60_000, badminton, "Vợt", today.minusMonths(1)))
        val groupId = groups.createGroup(
            NewGroup(
                "CLB",
                listOf(NewMember("Tôi", MemberRole.TREASURER, isMe = true), NewMember("An", MemberRole.MEMBER, false))
            )
        )
        val members = groups.observeMembers(groupId).first()
        members.forEach { groups.addContribution(NewContribution(groupId, it.id, 200_000, today, "")) }
        groups.addExpense(
            NewGroupExpense(
                groupId,
                "Sân",
                300_000,
                null,
                members.map {
                    it.id
                },
                today,
                "",
                guestNames = listOf("Dũng")
            )
        )
    }

    @Test fun ac5_1_exportContainsEverything() = runTest {
        val app = newApp().apply { fill() }

        val json = JSONObject(app.backup.export())

        assertEquals("FundMate", json.getString("app"))
        assertEquals(1, json.getJSONArray("categories").length())
        // Salary + racket + the personal entry created by "me" contributing.
        assertEquals(3, json.getJSONArray("transactions").length())
        assertEquals(1, json.getJSONArray("groups").length())
        assertEquals(2, json.getJSONArray("members").length())
        assertEquals(2, json.getJSONArray("contributions").length())
        assertEquals(1, json.getJSONArray("groupExpenses").length())
        assertEquals(2, json.getJSONArray("expenseShares").length())
        assertEquals(1, json.getJSONArray("guestPayments").length())
        assertEquals(2, json.getJSONArray("budgets").length())
        assertEquals(1, json.getJSONArray("debts").length())
        assertEquals(1, json.getJSONArray("debtPayments").length())
        assertEquals(1, json.getJSONArray("savingsGoals").length())
        assertEquals(1, json.getJSONArray("savingsMoves").length())
    }

    @Test fun ac5_2_importIntoEmptyApp_restoresEverything() = runTest {
        val source = newApp().apply { fill() }
        val file = source.backup.export()

        val target = newApp()
        target.backup.import(file)

        assertEquals(BackupSerializer.decode(file), BackupSerializer.decode(target.backup.export()))
        val december = target.ledger.observeMonth(YearMonth.of(2026, 12)).first()
        assertEquals(2, december.size)
        assertEquals(
            source.ledger.observeCategories().first(),
            target.ledger.observeCategories().first()
        )
        // AC16: savings goals come back too.
        assertEquals(source.savings.observeGoals().first(), target.savings.observeGoals().first())
        // AC12: debts and their payments come back too.
        assertEquals(source.debts.observeDebts().first(), target.debts.observeDebts().first())
        // AC8.1: budgets come back too.
        assertEquals(source.ledger.observeBudgets().first(), target.ledger.observeBudgets().first())
        val group = target.groups.observeGroups().first().single()
        // 400.000 contributed − 300.000 court + 100.000 from the guest.
        assertEquals(200_000L, group.fund)
    }

    @Test fun importReplacesExistingData() = runTest {
        val file = newApp().apply { fill() }.backup.export()
        val target = newApp()
        target.ledger.add(NewTransaction(TransactionType.EXPENSE, 1_000, Category.FOOD, "", today))

        target.backup.import(file)

        assertEquals(BackupSerializer.decode(file), BackupSerializer.decode(target.backup.export()))
    }

    @Test fun ac5_3_brokenFiles_areRejected_andDataIsKept() = runTest {
        val target = newApp().apply { fill() }
        val before = BackupSerializer.decode(target.backup.export())
        val good = JSONObject(newApp().apply { fill() }.backup.export())

        val broken = listOf(
            "not json at all",
            "{}",
            JSONObject(good.toString()).put("formatVersion", 99).toString(),
            JSONObject(good.toString()).put("app", "Other").toString(),
            JSONObject(good.toString()).apply { remove("transactions") }.toString(),
            JSONObject(good.toString()).apply {
                getJSONArray("transactions").getJSONObject(0).put("type", "GIFT")
            }.toString(),
            JSONObject(good.toString()).apply {
                getJSONArray("transactions").getJSONObject(0).put("category", "MISSING")
            }.toString(),
            JSONObject(good.toString()).apply {
                getJSONArray("transactions").getJSONObject(0).put("walletId", "ghost")
            }.toString(),
            JSONObject(good.toString()).apply {
                getJSONArray("wallets").getJSONObject(0).put("type", "GOLD")
            }.toString(),
            JSONObject(good.toString()).apply { remove("wallets") }.toString(),
            JSONObject(good.toString()).apply {
                getJSONArray("transfers").put(
                    JSONObject().put("id", "x").put("fromWalletId", Wallet.DEFAULT_ID).put("toWalletId", "ghost")
                        .put("amount", 1).put("epochDay", 0).put("note", "").put("createdAt", 0).put("updatedAt", 0)
                )
            }.toString(),
            // Valid shape, but a contribution points at a member that is not in the file: fails mid-write.
            JSONObject(good.toString()).apply {
                getJSONArray("contributions").getJSONObject(0).put("memberId", "ghost")
            }.toString(),
            good.toString().substring(0, good.toString().length / 2)
        )

        broken.forEachIndexed { index, text ->
            try {
                target.backup.import(text)
                fail("Case $index was accepted")
            } catch (expected: InvalidBackupException) {
                assertTrue(expected.message.orEmpty().isNotEmpty())
            }
            assertEquals("Case $index changed data", before, BackupSerializer.decode(target.backup.export()))
        }
    }

    @Test fun ac8_2_releaseOneFile_restoresDataWithoutBudgets() = runTest {
        val v2 = JSONObject(newApp().apply { fill() }.backup.export())
        val v1 = JSONObject(v2.toString()).put("formatVersion", 1).apply {
            remove("budgets")
            remove("debts")
            remove("debtPayments")
            remove("savingsGoals")
            remove("savingsMoves")
        }
        val target = newApp()
        target.ledger.setBudget(Category.FOOD, 1_000)

        target.backup.import(v1.toString())

        val restored = BackupSerializer.decode(target.backup.export())
        assertEquals(1, restored.categories.size)
        assertEquals(3, restored.transactions.size)
        assertTrue(target.ledger.observeBudgets().first().isEmpty())
    }

    @Test(expected = InvalidBackupException::class)
    fun budgetForUnknownCategory_isRejected() = runTest {
        val json = JSONObject(newApp().apply { fill() }.backup.export())
        json.getJSONArray("budgets").getJSONObject(0).put("categoryId", "SALARY")
        newApp().backup.import(json.toString())
    }

    /** AC33: a budget from a file made before budgets had months applies to every month. */
    @Test fun ac33_fileBeforeBudgetMonths_budgetsApplyToEveryMonth() = runTest {
        val v7 = JSONObject(newApp().apply { fill() }.backup.export()).put("formatVersion", 7)
        val budgets = v7.getJSONArray("budgets")
        for (i in 0 until budgets.length()) budgets.getJSONObject(i).remove("fromMonth")
        val target = newApp()

        target.backup.import(v7.toString())

        val food = Budget(Category.FOOD, 3_000_000)
        assertTrue(food in target.ledger.observeBudgets(YearMonth.of(1990, 1)).first().categories)
        assertTrue(food in target.ledger.observeBudgets(YearMonth.of(2026, 12)).first().categories)
        assertEquals(0, BackupSerializer.decode(target.backup.export()).budgets.first().fromMonth)
    }

    @Test fun budgetMonthsAndOverallLimit_roundTrip() = runTest {
        val source = newApp()
        source.ledger.setBudget(Budget.ALL_EXPENSES_ID, 9_000_000, YearMonth.of(2026, 11))
        source.ledger.setBudget(Category.FOOD.id, 1_000_000, YearMonth.of(2026, 11))
        source.ledger.removeBudget(Category.FOOD.id, YearMonth.of(2026, 12))
        val target = newApp()

        target.backup.import(source.backup.export())

        for (month in listOf(YearMonth.of(2026, 11), YearMonth.of(2026, 12))) {
            assertEquals(source.ledger.observeBudgets(month).first(), target.ledger.observeBudgets(month).first())
        }
        assertTrue(target.ledger.observeBudgets(YearMonth.of(2026, 12)).first().categories.isEmpty())
    }

    @Test fun walletBudgets_roundTrip() = runTest {
        val source = newApp()
        val dec = YearMonth.of(2026, 12)
        source.ledger.setBudget(Category.FOOD.id, 700_000, dec, Wallet.DEFAULT_ID)
        val target = newApp()

        target.backup.import(source.backup.export())

        assertEquals(
            listOf(Budget(Category.FOOD, 700_000)),
            target.ledger.observeBudgets(dec, Wallet.DEFAULT_ID).first().categories
        )
        assertTrue(target.ledger.observeBudgets(dec).first().isEmpty)
    }

    @Test fun rollover_roundTrips_andOlderFilesHaveNone() = runTest {
        val source = newApp()
        val dec = YearMonth.of(2026, 12)
        source.ledger.setBudget(Category.FOOD.id, 700_000, dec, rollover = true)
        val target = newApp()

        target.backup.import(source.backup.export())
        assertTrue(Category.FOOD.id in target.ledger.observeBudgets(dec).first().rollover)

        val v9 = JSONObject(source.backup.export()).put("formatVersion", 9)
        v9.getJSONArray("budgets").getJSONObject(0).remove("rollover")
        val old = newApp()
        old.backup.import(v9.toString())
        assertTrue(old.ledger.observeBudgets(dec).first().rollover.isEmpty())
    }

    @Test(expected = InvalidBackupException::class)
    fun budgetForUnknownWallet_isRejected() = runTest {
        val source = newApp()
        source.ledger.setBudget(Category.FOOD.id, 700_000, YearMonth.of(2026, 12), Wallet.DEFAULT_ID)
        val json = JSONObject(source.backup.export())
        json.getJSONArray("budgets").getJSONObject(0).put("walletId", "nope")
        newApp().backup.import(json.toString())
    }

    @Test fun ac12_releaseTwoFile_restoresBudgetsWithoutDebts() = runTest {
        val v3 = JSONObject(newApp().apply { fill() }.backup.export())
        val v2 = JSONObject(v3.toString()).put("formatVersion", 2).apply {
            remove("debts")
            remove("debtPayments")
            remove("savingsGoals")
            remove("savingsMoves")
        }
        val target = newApp()

        target.backup.import(v2.toString())

        assertEquals(2, target.ledger.observeBudgets().first().size)
        assertTrue(target.debts.observeDebts().first().isEmpty())
    }

    @Test fun ac16_releaseThreeFile_restoresDebtsWithoutSavings() = runTest {
        val v4 = JSONObject(newApp().apply { fill() }.backup.export())
        val v3 = JSONObject(v4.toString()).put("formatVersion", 3).apply {
            remove("savingsGoals")
            remove("savingsMoves")
        }
        val target = newApp()

        target.backup.import(v3.toString())

        assertEquals(1, target.debts.observeDebts().first().size)
        assertTrue(target.savings.observeGoals().first().isEmpty())
    }

    /** AC25: wallets, which entry is in which wallet, and so every balance come back. */
    @Test fun ac25_walletsAndBalances_roundTrip() = runTest {
        val source = newApp().apply { fill() }
        val bank = source.wallets.add(NewWallet("Vietcombank", WalletType.BANK, 5_000_000, excludeFromTotal = true))
        source.ledger.add(NewTransaction(TransactionType.EXPENSE, 200_000, Category.FOOD, "", today, bank))
        source.wallets.addTransfer(NewTransfer(Wallet.DEFAULT_ID, bank, 100_000, today))
        source.wallets.setArchived(bank, archived = true)

        val target = newApp()
        target.backup.import(source.backup.export())

        assertEquals(source.wallets.observeBalances().first(), target.wallets.observeBalances().first())
        val restored = target.wallets.observeBalances().first().single { it.wallet.id == bank }
        // 5.000.000 − 200.000 spent + 100.000 moved in.
        assertEquals(4_900_000L, restored.balance)
        assertEquals(
            source.wallets.observeTransfers(YearMonth.from(today)).first(),
            target.wallets.observeTransfers(YearMonth.from(today)).first()
        )
        assertTrue(restored.wallet.archived)
    }

    /** AC25: a file from before wallets puts every entry into "Tiền mặt". */
    @Test fun ac25_releaseFourFile_putsEntriesIntoCash() = runTest {
        val v5 = JSONObject(newApp().apply { fill() }.backup.export())
        val v4 = JSONObject(v5.toString()).put("formatVersion", 4).apply {
            remove("wallets")
            remove("transfers")
            val entries = getJSONArray("transactions")
            for (i in 0 until entries.length()) entries.getJSONObject(i).remove("walletId")
        }
        val target = newApp()
        target.wallets.add(NewWallet("Momo", WalletType.E_WALLET, 0))

        target.backup.import(v4.toString())

        val wallets = target.wallets.observeBalances().first()
        assertEquals(listOf(Wallet.DEFAULT_ID), wallets.map { it.wallet.id })
        // 10.000.000 salary − 60.000 racket − 200.000 contributed by "me".
        assertEquals(9_740_000L, wallets.single().balance)
    }

    /** AC30: a backup keeps a card's limit and days; a version 6 file (no cards) still reads. */
    @Test fun ac30_creditCard_roundTrips_andVersionSixFileReads() = runTest {
        val source = newApp()
        val terms = CreditCardTerms(creditLimit = 20_000_000, statementDay = 25, dueDay = 10)
        val visa = source.wallets.add(NewWallet("Visa", WalletType.CREDIT_CARD, -1_000_000, creditCard = terms))
        val json = source.backup.export()
        val target = newApp()

        target.backup.import(json)

        val restored = target.wallets.observeBalances().first().single { it.wallet.id == visa }
        assertEquals(terms, restored.wallet.creditCard)
        assertEquals(1_000_000L, restored.cardDebt)

        val v6 = JSONObject(newApp().apply { fill() }.backup.export()).put("formatVersion", 6)
        val older = newApp()
        older.backup.import(v6.toString())
        assertTrue(older.wallets.observeBalances().first().all { it.wallet.creditCard == null })
    }

    @Test fun creditCardWithoutLimit_isRejected() = runTest {
        val source = newApp()
        source.wallets.add(
            NewWallet("Visa", WalletType.CREDIT_CARD, 0, creditCard = CreditCardTerms(20_000_000, 25, 10))
        )
        val broken = JSONObject(source.backup.export()).apply {
            val list = getJSONArray("wallets")
            for (i in 0 until list.length()) list.getJSONObject(i).remove("creditLimit")
        }

        try {
            newApp().backup.import(broken.toString())
            fail("Expected InvalidBackupException")
        } catch (_: InvalidBackupException) {
        }
    }

    /** AC44: weekly, quarterly and yearly limits round-trip; files from before them only hold monthly ones. */
    @Test fun periodLimits_roundTrip_andOlderFilesAreMonthly() = runTest {
        val source = newApp()
        val week = BudgetSpan.of(BudgetPeriodKind.WEEK, LocalDate.of(2026, 12, 20))
        source.ledger.setBudget(Category.FOOD.id, 500_000, week, null, false)
        source.ledger.setBudget(Category.FOOD.id, 2_000_000, YearMonth.of(2026, 12))
        val target = newApp()

        target.backup.import(source.backup.export())
        assertEquals(500_000L, target.ledger.observeBudgets(week, null, 1).first().categories.single().amount)
        assertEquals(
            2_000_000L,
            target.ledger.observeBudgets(YearMonth.of(2026, 12)).first().categories.single().amount
        )

        val v10 = JSONObject(source.backup.export()).put("formatVersion", 10)
        val budgets = v10.getJSONArray("budgets")
        for (i in 0 until budgets.length()) budgets.getJSONObject(i).remove("period")
        val old = newApp()
        old.backup.import(v10.toString())
        assertTrue(old.ledger.observeBudgets(week, null, 1).first().isEmpty)
    }

    /** AC61: a backup keeps who was paid by QR code; a version 12 file, without payees, still reads. */
    @Test fun ac61_payee_roundTrips_andVersionTwelveFileReads() = runTest {
        val source = newApp().apply { fill() }
        source.ledger.add(
            NewTransaction(TransactionType.EXPENSE, 45_000, Category.FOOD, "Cô Ba", today, payeeKey = "970422:0009")
        )
        suspend fun App.payees() = ledger.observeMonth(YearMonth.from(today)).first().map { it.payeeKey }
        val target = newApp()

        target.backup.import(source.backup.export())
        assertEquals(source.payees(), target.payees())
        assertEquals("970422:0009", target.payees().filterNotNull().single())

        val v12 = JSONObject(newApp().apply { fill() }.backup.export()).put("formatVersion", 12)
        val older = newApp()
        older.backup.import(v12.toString())
        assertTrue(older.payees().isNotEmpty() && older.payees().all { it == null })
    }

    @Test fun ac61_unconfirmedPayment_leavesItsCodeOutOfTheFile_andComesBackAsPaid() = runTest {
        val source = newApp()
        source.ledger.add(
            NewTransaction(TransactionType.EXPENSE, 45_000, Category.FOOD, "Cô Ba", today, awaitingQr = "000201CODE")
        )
        val file = source.backup.export()
        val target = newApp()

        target.backup.import(file)

        assertFalse("000201CODE" in file)
        assertFalse(target.ledger.observeMonth(YearMonth.from(today)).first().single().isAwaitingPayment)
    }

    /** AC47: icons of added categories survive a backup; older files and unknown icons read as no icon. */
    @Test fun ac47_categoryIcons_roundTrip_andOldFilesStillImport() = runTest {
        val source = newApp()
        val badminton = source.ledger.addCategory(TransactionType.EXPENSE, "Cầu lông", CategoryIcon.BADMINTON)
        val coffee = source.ledger.addCategory(TransactionType.EXPENSE, "Cà phê")
        val target = newApp()

        target.backup.import(source.backup.export())
        val icons = target.ledger.observeCategories().first().associate { it.id to it.icon }
        assertEquals(CategoryIcon.BADMINTON, icons[badminton.id])
        assertEquals(null, icons[coffee.id])

        val v11 = JSONObject(source.backup.export()).put("formatVersion", 11)
        val categories = v11.getJSONArray("categories")
        for (i in 0 until categories.length()) categories.getJSONObject(i).remove("icon")
        val old = newApp()
        old.backup.import(v11.toString())
        assertTrue(old.ledger.observeCategories().first().all { it.icon == null })

        val newer = JSONObject(source.backup.export())
        newer.getJSONArray("categories").getJSONObject(0).put("icon", "ROCKET_FROM_THE_FUTURE")
        val fromNewer = newApp()
        fromNewer.backup.import(newer.toString())
        assertTrue(fromNewer.ledger.observeCategories().first().all { it.icon == null })
    }

    /**
     * A group An has left, with money paid back to both members, income nobody owns, a balance of 1đ left to the group
     * (for two people, so one share is 0) and a debt the group carried.
     */
    private suspend fun App.fillWithEveryKindOfGroupEntry() {
        fill()
        val dao = db.backupDao()
        val (me, an) = dao.members()
        val group = me.groupId
        val day = today.toEpochDay()
        db.memberDao().update(listOf(an.copy(leftEpochDay = day, role = MemberRole.MEMBER.name)))
        dao.insertContributions(
            listOf(
                ContributionEntity("back-an", group, an.id, -100_000, day, "", 9, 9),
                ContributionEntity("back-me", group, me.id, -50_000, day, "", 9, 9)
            )
        )
        dao.insertTransactions(
            listOf(
                TransactionEntity(
                    "booked", "INCOME", 50_000, DefaultCategory.OTHER_INCOME.name, "CLB trả lại", day,
                    sourceContributionId = "back-me", walletId = Wallet.DEFAULT_ID, createdAt = 9, updatedAt = 9
                )
            )
        )
        dao.insertGroupExpenses(
            listOf(
                GroupExpenseEntity("income", group, "Thu khác", -300_000, null, day, "Tài trợ", 10, 10, "INCOME"),
                GroupExpenseEntity("left", group, "Để lại cho nhóm", -1, an.id, day, "", 11, 11, "SHARE_OUT"),
                GroupExpenseEntity("debt", group, "Nhóm gánh phần nợ", 40_000, an.id, day, "", 12, 12, "SHARE_OUT")
            )
        )
        dao.insertExpenseShares(
            listOf(
                ExpenseShareEntity("income", me.id, 0, -150_000),
                ExpenseShareEntity("income", an.id, 1, -150_000),
                ExpenseShareEntity("left", me.id, 0, -1),
                ExpenseShareEntity("left", an.id, 1, 0),
                ExpenseShareEntity("debt", me.id, 0, 40_000)
            )
        )
    }

    private suspend fun App.groupRows(): List<Any> = with(db.backupDao()) {
        members() + contributions() + groupExpenses() + expenseShares() + transactions()
    }

    @Test fun ac122_everyKindOfGroupEntry_roundTrips() = runTest {
        val source = newApp().apply { fillWithEveryKindOfGroupEntry() }
        val target = newApp()

        target.backup.import(source.backup.export())

        assertEquals(source.groupRows(), target.groupRows())
        val group = target.groups.observeGroups().first().single()
        // 200.000 as in fill(), minus 150.000 paid back, plus 300.000 of income.
        assertEquals(350_000L, group.fund)
        val contributions = target.groups.observeContributions(group.group.id).first()
        assertEquals(setOf("back-an", "back-me"), contributions.filter { it.isPayout }.map { it.id }.toSet())
        assertEquals(50_000L, contributions.single { it.id == "back-me" }.personal?.amount)
        val kinds = target.groups.observeExpenses(group.group.id).first().associate { it.id to it.kind }
        assertEquals(GroupExpenseKind.INCOME, kinds["income"])
        assertEquals(GroupExpenseKind.SHARE_OUT, kinds["left"])
        assertEquals(1, kinds.values.count { it == GroupExpenseKind.EXPENSE })
    }

    @Test fun ac150_oneDongLeftToThreePeople_andIncome_roundTrip() = runTest {
        val source = newApp().apply { fill() }
        val (me, an) = source.db.backupDao().members()
        source.groups.addExpense(NewGroupExpense(me.groupId, "Nước", 99_999, null, listOf(an.id), today, ""))
        val people = listOf(EditedMember(me.id, me.name, MemberRole.TREASURER)) +
            listOf("Bình", "Em").map { EditedMember(null, it, MemberRole.MEMBER) }
        source.admin.updateGroup(GroupEdit(me.groupId, "CLB", people))
        val staying = source.groups.observeMembers(me.groupId).first().filter { it.isActive }.map { it.id }
        source.admin.shareOutBalance(me.groupId, an.id, staying)
        source.groups.addExpense(newIncome(me.groupId, 100_000, staying, today, "Tài trợ"))
        val target = newApp()

        target.backup.import(source.backup.export())

        assertEquals(source.groupRows(), target.groupRows())
        val balances = target.admin.memberBalances(me.groupId).associate { it.member.name to it.balance }
        assertEquals(mapOf("Tôi" to 133_335L, "An" to 0L, "Bình" to 33_333L, "Em" to 33_333L), balances)
        assertEquals(balances.values.sum(), target.groups.observeGroups().first().single().fund)
    }

    @Test fun ac122_versionThirteenFile_hasNobodyWhoLeft_andOnlyExpenses() = runTest {
        val v13 = JSONObject(newApp().apply { fill() }.backup.export()).put("formatVersion", 13)
        v13.getJSONArray("groupExpenses").getJSONObject(0).remove("kind")
        // Version 13 read a contribution of 0, so it has to survive the next export too.
        v13.getJSONArray("contributions").getJSONObject(0).put("amount", 0)
        val target = newApp()

        target.backup.import(v13.toString())
        val again = newApp().apply { backup.import(target.backup.export()) }

        assertTrue(again.db.backupDao().members().all { it.leftEpochDay == null })
        assertEquals("EXPENSE", again.db.backupDao().groupExpenses().single().kind)
        assertEquals(target.groupRows(), again.groupRows())
    }

    @Test fun ac122_filesWithAmountsThatMakeNoSense_areRejected_andDataIsKept() = runTest {
        val target = newApp().apply { fill() }
        val before = target.groupRows()
        val good = newApp().apply { fillWithEveryKindOfGroupEntry() }.backup.export()
        val old = newApp().apply { fill() }.backup.export()
        val court = JSONObject(good).row("groupExpenses", "title", "Sân").getString("id")
        fun JSONObject.expense(id: String) = row("groupExpenses", "id", id)
        fun JSONObject.share(id: String) = row("expenseShares", "expenseId", id)
        fun JSONObject.me() = row("members", "isMe", "true")

        val brokenRows = mapOf<String, JSONObject.() -> Unit>(
            "expense below 0" to { expense(court).put("amount", -300_000) },
            "expense with a share below 0" to { share(court).put("amount", -1) },
            "income with a share above 0" to { share("income").put("amount", 1) },
            "income above 0" to { expense("income").put("amount", 1) },
            "income somebody paid" to { expense("income").put("paidByMemberId", share("debt").getString("memberId")) },
            "debt with a share below 0" to { share("debt").put("amount", -1) },
            "balance of nobody" to { expense("left").put("paidByMemberId", JSONObject.NULL) },
            "balance of 0" to { expense("left").put("amount", 0) },
            "me having left" to { me().put("leftEpochDay", 20_000) },
            "unknown kind" to { expense("income").put("kind", "GIFT") },
            "share of a missing expense" to { share("debt").put("expenseId", "ghost") }
        )
        val negative = JSONObject(old).put("formatVersion", 13)
        negative.getJSONArray("contributions").getJSONObject(0).put("amount", -1)
        val broken = brokenRows.mapValues { (_, edit) -> JSONObject(good).apply(edit) } +
            ("contribution below 0 in version 13" to negative)

        broken.forEach { (case, file) ->
            try {
                target.backup.import(file.toString())
                fail("Accepted: $case")
            } catch (expected: InvalidBackupException) {
                assertTrue(expected.message.orEmpty().isNotEmpty())
            }
            assertEquals(case, before, target.groupRows())
        }
    }

    private fun JSONObject.row(table: String, key: String, value: String): JSONObject {
        val rows = getJSONArray(table)
        return (0 until rows.length()).map(rows::getJSONObject).first { it.getString(key) == value }
    }
}
