package com.nxv.fundmate.core.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nxv.fundmate.core.database.entity.WalletSum
import com.nxv.fundmate.core.model.Wallet
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** AC8: a v1 install keeps its personal entries after updating to v2. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val dbName = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), FundMateDatabase::class.java)

    private val day = LocalDate.of(2026, 12, 17).toEpochDay()

    @Test fun migrate1To2_keepsTransactions_andAddsForeignKey() {
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                "INSERT INTO transactions (id, type, amount, category, note, epochDay, sourceContributionId, " +
                    "createdAt, updatedAt) VALUES ('a', 'EXPENSE', 50000, 'FOOD', 'Phở', $day, NULL, 1, 1)"
            )
            db.execSQL(
                "INSERT INTO transactions (id, type, amount, category, note, epochDay, sourceContributionId, " +
                    "createdAt, updatedAt) VALUES ('b', 'INCOME', 100000, 'SALARY', '', $day, NULL, 2, 2)"
            )
        }

        helper.runMigrationsAndValidate(dbName, 2, true).use { db ->
            db.query("SELECT COUNT(*) FROM transactions").use { cursor ->
                cursor.moveToFirst()
                assertEquals(2, cursor.getInt(0))
            }
            db.query("PRAGMA foreign_key_list(transactions)").use { cursor ->
                val tables =
                    buildList {
                        while (cursor.moveToNext()) add(cursor.getString(cursor.getColumnIndexOrThrow("table")))
                    }
                assertTrue(tables.contains("contributions"))
            }
        }
    }

    @Test fun roomOpensMigratedDatabase() = runTest {
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                "INSERT INTO transactions (id, type, amount, category, note, epochDay, sourceContributionId, " +
                    "createdAt, updatedAt) VALUES ('a', 'EXPENSE', 50000, 'FOOD', '', $day, NULL, 1, 1)"
            )
        }
        val database = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            FundMateDatabase::class.java,
            dbName
        ).addMigrations(MIGRATION_7_8, MIGRATION_10_11).allowMainThreadQueries().build()
        try {
            val rows = database.transactionDao().observeBetween(day, day).first()
            assertEquals(listOf("a"), rows.map { it.id })
            assertEquals(emptyList<Any>(), database.groupDao().observeGroupsWithFund().first())
        } finally {
            database.close()
        }
    }

    @Test fun migrate2To3_keepsGroupData() {
        helper.createDatabase(dbName, 2).use { db ->
            db.execSQL("INSERT INTO fund_groups (id, name, createdAt, updatedAt) VALUES ('g', 'CLB', 1, 1)")
            db.execSQL(
                "INSERT INTO members (id, groupId, name, role, isMe, position, createdAt, updatedAt) " +
                    "VALUES ('m', 'g', 'Tôi', 'TREASURER', 1, 0, 1, 1)"
            )
            db.execSQL(
                "INSERT INTO group_expenses (id, groupId, title, amount, paidByMemberId, epochDay, note, " +
                    "createdAt, updatedAt) VALUES ('e', 'g', 'Sân', 100000, NULL, $day, '', 1, 1)"
            )
            db.execSQL(
                "INSERT INTO expense_shares (expenseId, memberId, position, shareAmount) VALUES ('e', 'm', 0, 100000)"
            )
        }

        helper.runMigrationsAndValidate(dbName, 3, true).use { db ->
            db.query("SELECT COUNT(*) FROM expense_shares").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM guest_payments").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test fun migrate3To4_keepsData_andAddsEmptyCategories() {
        helper.createDatabase(dbName, 3).use { db ->
            db.execSQL(
                "INSERT INTO transactions (id, type, amount, category, note, epochDay, sourceContributionId, " +
                    "createdAt, updatedAt) VALUES ('a', 'EXPENSE', 50000, 'FOOD', '', $day, NULL, 1, 1)"
            )
            db.execSQL("INSERT INTO fund_groups (id, name, createdAt, updatedAt) VALUES ('g', 'CLB', 1, 1)")
        }

        helper.runMigrationsAndValidate(dbName, 4, true).use { db ->
            db.query("SELECT COUNT(*) FROM transactions").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM fund_groups").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM categories").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    /** Spec AC8.3: installing release 2 over release 1 keeps entries and added categories. */
    @Test fun migrate4To5_keepsEntriesAndCategories_andAddsEmptyBudgets() {
        helper.createDatabase(dbName, 4).use { db ->
            db.execSQL("INSERT INTO categories (id, type, name, createdAt) VALUES ('c', 'EXPENSE', 'Cầu lông', 1)")
            db.execSQL(
                "INSERT INTO transactions (id, type, amount, category, note, epochDay, sourceContributionId, " +
                    "createdAt, updatedAt) VALUES ('a', 'EXPENSE', 60000, 'c', '', $day, NULL, 1, 1)"
            )
        }

        helper.runMigrationsAndValidate(dbName, 5, true).use { db ->
            db.query("SELECT category FROM transactions").use { cursor ->
                cursor.moveToFirst()
                assertEquals("c", cursor.getString(0))
            }
            db.query("SELECT COUNT(*) FROM categories").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM budgets").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test fun migrate5To6_keepsBudgets_andAddsEmptyDebtTables() {
        helper.createDatabase(dbName, 5).use { db ->
            db.execSQL("INSERT INTO budgets (categoryId, amount, updatedAt) VALUES ('FOOD', 3000000, 1)")
        }

        helper.runMigrationsAndValidate(dbName, 6, true).use { db ->
            db.query("SELECT amount FROM budgets").use { cursor ->
                cursor.moveToFirst()
                assertEquals(3_000_000L, cursor.getLong(0))
            }
            db.query("SELECT COUNT(*) FROM debts").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test fun migrate6To7_keepsDebts_andAddsEmptySavingsTables() {
        helper.createDatabase(dbName, 6).use { db ->
            db.execSQL(
                "INSERT INTO debts (id, person, direction, amount, epochDay, note, createdAt, updatedAt) " +
                    "VALUES ('d', 'An', 'LENT', 500000, $day, '', 1, 1)"
            )
        }

        helper.runMigrationsAndValidate(dbName, 7, true).use { db ->
            db.query("SELECT COUNT(*) FROM debts").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM savings_goals").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    /** AC17: after updating, old entries are all in "Tiền mặt" and the month's totals are unchanged. */
    @Test fun ac17_migrate7To8_putsEntriesIntoCashWallet() {
        helper.createDatabase(dbName, 7).use { db ->
            db.execSQL(
                "INSERT INTO transactions (id, type, amount, category, note, epochDay, sourceContributionId, " +
                    "createdAt, updatedAt) VALUES ('a', 'EXPENSE', 50000, 'FOOD', 'Phở', $day, NULL, 1, 1)"
            )
            db.execSQL(
                "INSERT INTO transactions (id, type, amount, category, note, epochDay, sourceContributionId, " +
                    "createdAt, updatedAt) VALUES ('b', 'INCOME', 100000, 'SALARY', '', $day, NULL, 2, 2)"
            )
        }

        helper.runMigrationsAndValidate(dbName, 8, true, MIGRATION_7_8).use { db ->
            db.query("SELECT id, name, type, initialBalance, archived FROM wallets").use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals(Wallet.DEFAULT_ID, cursor.getString(0))
                assertEquals(Wallet.DEFAULT_NAME, cursor.getString(1))
                assertEquals("CASH", cursor.getString(2))
                assertEquals(0L, cursor.getLong(3))
                assertEquals(0, cursor.getInt(4))
            }
            db.query("SELECT id, walletId, note FROM transactions ORDER BY id").use { cursor ->
                val rows = buildList {
                    while (cursor.moveToNext()) {
                        add(
                            Triple(cursor.getString(0), cursor.getString(1), cursor.getString(2))
                        )
                    }
                }
                assertEquals(
                    listOf(Triple("a", Wallet.DEFAULT_ID, "Phở"), Triple("b", Wallet.DEFAULT_ID, "")),
                    rows
                )
            }
        }
    }

    @Test fun roomOpensDatabaseFromVersion7_withWalletBalance() = runTest {
        helper.createDatabase(dbName, 7).use { db ->
            db.execSQL(
                "INSERT INTO transactions (id, type, amount, category, note, epochDay, sourceContributionId, " +
                    "createdAt, updatedAt) VALUES ('a', 'EXPENSE', 50000, 'FOOD', '', $day, NULL, 1, 1)"
            )
        }
        val database = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            FundMateDatabase::class.java,
            dbName
        ).addMigrations(
            MIGRATION_7_8,
            MIGRATION_10_11
        ).addCallback(SEED_DEFAULT_WALLET).allowMainThreadQueries().build()
        try {
            val sums = database.walletDao().observeSums().first()
            assertEquals(listOf(WalletSum(Wallet.DEFAULT_ID, -50_000)), sums)
        } finally {
            database.close()
        }
    }

    @Test fun migrate8To9_keepsWallets_andAddsEmptyTransfers() {
        helper.createDatabase(dbName, 8).use { db ->
            db.execSQL(
                "INSERT INTO wallets (id, name, type, initialBalance, excludeFromTotal, archived, sortOrder, " +
                    "createdAt, updatedAt) VALUES ('cash-default', 'Tiền mặt', 'CASH', 500000, 0, 0, 0, 0, 0)"
            )
        }

        helper.runMigrationsAndValidate(dbName, 9, true).use { db ->
            db.query("SELECT initialBalance FROM wallets").use { cursor ->
                cursor.moveToFirst()
                assertEquals(500_000L, cursor.getLong(0))
            }
            db.query("SELECT COUNT(*) FROM transfers").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test fun migrate9To10_keepsWallets_withoutCardTerms() {
        helper.createDatabase(dbName, 9).use { db ->
            db.execSQL(
                "INSERT INTO wallets (id, name, type, initialBalance, excludeFromTotal, archived, sortOrder, " +
                    "createdAt, updatedAt) VALUES ('cash-default', 'Tiền mặt', 'CASH', 500000, 0, 0, 0, 0, 0)"
            )
        }

        helper.runMigrationsAndValidate(dbName, 10, true).use { db ->
            db.query("SELECT initialBalance, creditLimit, statementDay, dueDay FROM wallets").use { cursor ->
                cursor.moveToFirst()
                assertEquals(500_000L, cursor.getLong(0))
                assertTrue(cursor.isNull(1) && cursor.isNull(2) && cursor.isNull(3))
            }
        }
    }

    /** AC31: limits set before 1.2.0 keep applying to every month. */
    @Test fun migrate10To11_keepsBudgets_forEveryMonth() {
        helper.createDatabase(dbName, 10).use { db ->
            db.execSQL("INSERT INTO budgets (categoryId, amount, updatedAt) VALUES ('FOOD', 1000000, 5)")
        }

        helper.runMigrationsAndValidate(dbName, 11, true, MIGRATION_10_11).use { db ->
            db.query("SELECT id, categoryId, fromMonth, amount, updatedAt FROM budgets").use { cursor ->
                cursor.moveToFirst()
                assertEquals("FOOD@0", cursor.getString(0))
                assertEquals("FOOD", cursor.getString(1))
                assertEquals(0, cursor.getInt(2))
                assertEquals(1_000_000L, cursor.getLong(3))
                assertEquals(5L, cursor.getLong(4))
            }
        }
    }

    @Test fun migrate11To12_keepsBudgets_onEveryWallet() {
        helper.createDatabase(dbName, 11).use { db ->
            db.execSQL(
                "INSERT INTO budgets (id, categoryId, fromMonth, amount, updatedAt) VALUES ('FOOD@0', 'FOOD', 0, 9, 5)"
            )
        }

        helper.runMigrationsAndValidate(dbName, 12, true).use { db ->
            db.query("SELECT id, amount, walletId FROM budgets").use { cursor ->
                cursor.moveToFirst()
                assertEquals("FOOD@0", cursor.getString(0))
                assertEquals(9L, cursor.getLong(1))
                assertTrue(cursor.isNull(2))
            }
        }
    }

    @Test fun migrate12To13_budgetsDoNotCarryOver() {
        helper.createDatabase(dbName, 12).use { db ->
            db.execSQL(
                "INSERT INTO budgets (id, categoryId, fromMonth, amount, updatedAt) VALUES ('FOOD@0', 'FOOD', 0, 9, 5)"
            )
        }

        helper.runMigrationsAndValidate(dbName, 13, true).use { db ->
            db.query("SELECT rollover FROM budgets").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test fun migrate13To14_budgetsRunMonthly() {
        helper.createDatabase(dbName, 13).use { db ->
            db.execSQL(
                "INSERT INTO budgets (id, categoryId, fromMonth, amount, updatedAt, rollover) " +
                    "VALUES ('FOOD@0', 'FOOD', 0, 9, 5, 0)"
            )
        }

        helper.runMigrationsAndValidate(dbName, 14, true).use { db ->
            db.query("SELECT period FROM budgets").use { cursor ->
                cursor.moveToFirst()
                assertEquals("MONTH", cursor.getString(0))
            }
        }
    }

    @Test fun migrate14To15_addedCategoriesKeepDefaultIcon() {
        helper.createDatabase(dbName, 14).use { db ->
            db.execSQL("INSERT INTO categories (id, type, name, createdAt) VALUES ('c1', 'EXPENSE', 'Cầu lông', 1)")
        }

        helper.runMigrationsAndValidate(dbName, 15, true).use { db ->
            db.query("SELECT name, icon FROM categories").use { cursor ->
                cursor.moveToFirst()
                assertEquals("Cầu lông", cursor.getString(0))
                assertTrue(cursor.isNull(1))
            }
        }
    }

    @Test fun ac59_migrate15To16_keepsEntries_withoutAPayee() {
        helper.createDatabase(dbName, 15).use { db ->
            db.execSQL(
                "INSERT INTO wallets (id, name, type, initialBalance, excludeFromTotal, archived, sortOrder, " +
                    "createdAt, updatedAt) VALUES ('cash-default', 'Tiền mặt', 'CASH', 500000, 0, 0, 0, 0, 0)"
            )
            db.execSQL(
                "INSERT INTO transactions (id, type, amount, category, note, epochDay, sourceContributionId, " +
                    "walletId, createdAt, updatedAt) " +
                    "VALUES ('a', 'EXPENSE', 50000, 'FOOD', 'Phở', $day, NULL, 'cash-default', 1, 1)"
            )
        }

        helper.runMigrationsAndValidate(dbName, 16, true).use { db ->
            db.query("SELECT amount, note, payeeKey FROM transactions").use { cursor ->
                cursor.moveToFirst()
                assertEquals(50_000L, cursor.getLong(0))
                assertEquals("Phở", cursor.getString(1))
                assertTrue(cursor.isNull(2))
            }
        }
    }

    @Test fun ac59_migrate16To17_keepsWhoWasPaid_andAsksAboutNothing() {
        helper.createDatabase(dbName, 16).use { db ->
            db.execSQL(
                "INSERT INTO wallets (id, name, type, initialBalance, excludeFromTotal, archived, sortOrder, " +
                    "createdAt, updatedAt) VALUES ('cash-default', 'Tiền mặt', 'CASH', 500000, 0, 0, 0, 0, 0)"
            )
            db.execSQL(
                "INSERT INTO transactions (id, type, amount, category, note, epochDay, sourceContributionId, " +
                    "walletId, createdAt, updatedAt, payeeKey) " +
                    "VALUES ('a', 'EXPENSE', 45000, 'FOOD', 'Cô Ba', $day, NULL, 'cash-default', 1, 1, '970422:0009')"
            )
        }

        helper.runMigrationsAndValidate(dbName, 17, true).use { db ->
            db.query("SELECT amount, payeeKey, awaitingQr, askedAt FROM transactions").use { cursor ->
                cursor.moveToFirst()
                assertEquals(45_000L, cursor.getLong(0))
                assertEquals("970422:0009", cursor.getString(1))
                assertTrue(cursor.isNull(2) && cursor.isNull(3))
            }
        }
    }

    @Test fun ac121_migrate17To18_everyoneTakesPart_andEveryRowIsAnExpense() {
        helper.createDatabase(dbName, 17).use { db ->
            db.execSQL("INSERT INTO fund_groups (id, name, createdAt, updatedAt) VALUES ('g', 'CLB', 1, 1)")
            db.execSQL(
                "INSERT INTO members (id, groupId, name, role, isMe, position, createdAt, updatedAt) " +
                    "VALUES ('m', 'g', 'Tôi', 'TREASURER', 1, 0, 1, 1)"
            )
            db.execSQL(
                "INSERT INTO group_expenses (id, groupId, title, amount, paidByMemberId, epochDay, note, createdAt, " +
                    "updatedAt) VALUES ('e', 'g', 'Thuê sân', 300000, 'm', $day, '', 2, 2)"
            )
            db.execSQL(
                "INSERT INTO expense_shares (expenseId, memberId, position, shareAmount) VALUES ('e', 'm', 0, 300000)"
            )
        }

        helper.runMigrationsAndValidate(dbName, 18, true).use { db ->
            db.query("SELECT name, role, isMe, leftEpochDay FROM members").use { cursor ->
                cursor.moveToFirst()
                assertEquals("Tôi", cursor.getString(0))
                assertEquals("TREASURER", cursor.getString(1))
                assertEquals(1, cursor.getInt(2))
                assertTrue(cursor.isNull(3))
            }
            val rows = "SELECT title, amount, paidByMemberId, kind, shareAmount FROM group_expenses " +
                "JOIN expense_shares ON expenseId = id"
            db.query(rows).use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                assertEquals("Thuê sân", cursor.getString(0))
                assertEquals(300_000L, cursor.getLong(1))
                assertEquals("m", cursor.getString(2))
                assertEquals("EXPENSE", cursor.getString(3))
                assertEquals(300_000L, cursor.getLong(4))
            }
        }
    }
}
