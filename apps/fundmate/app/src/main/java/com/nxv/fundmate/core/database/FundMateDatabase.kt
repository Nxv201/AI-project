package com.nxv.fundmate.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import com.nxv.fundmate.core.database.dao.BackupDao
import com.nxv.fundmate.core.database.dao.BudgetDao
import com.nxv.fundmate.core.database.dao.CategoryDao
import com.nxv.fundmate.core.database.dao.ContributionDao
import com.nxv.fundmate.core.database.dao.DebtDao
import com.nxv.fundmate.core.database.dao.GroupDao
import com.nxv.fundmate.core.database.dao.GroupExpenseDao
import com.nxv.fundmate.core.database.dao.MemberDao
import com.nxv.fundmate.core.database.dao.SavingsDao
import com.nxv.fundmate.core.database.dao.TransactionDao
import com.nxv.fundmate.core.database.dao.TransferDao
import com.nxv.fundmate.core.database.dao.WalletDao
import com.nxv.fundmate.core.database.entity.BudgetEntity
import com.nxv.fundmate.core.database.entity.CategoryEntity
import com.nxv.fundmate.core.database.entity.ContributionEntity
import com.nxv.fundmate.core.database.entity.DebtEntity
import com.nxv.fundmate.core.database.entity.DebtPaymentEntity
import com.nxv.fundmate.core.database.entity.ExpenseShareEntity
import com.nxv.fundmate.core.database.entity.GroupEntity
import com.nxv.fundmate.core.database.entity.GroupExpenseEntity
import com.nxv.fundmate.core.database.entity.GuestPaymentEntity
import com.nxv.fundmate.core.database.entity.MemberEntity
import com.nxv.fundmate.core.database.entity.SavingsGoalEntity
import com.nxv.fundmate.core.database.entity.SavingsMoveEntity
import com.nxv.fundmate.core.database.entity.TransactionEntity
import com.nxv.fundmate.core.database.entity.TransferEntity
import com.nxv.fundmate.core.database.entity.WalletEntity

/**
 * v1: personal ledger. v2: groups, members, contributions, group expenses and shares, plus the
 * foreign key from a personal entry to the contribution that created it. v3: guest payments.
 * v4: categories the user added. v5: monthly budgets per expense category.
 * v6: personal debts and their repayments. v7: savings goals and money moved in or out.
 * v8: wallets; every personal entry belongs to one ([MIGRATION_7_8] moves old entries to "Tiền mặt").
 * v9: transfers between wallets. v10: credit card terms on wallets.
 * v11: budgets with a start month and an overall limit ([MIGRATION_10_11]). v12: budgets for one wallet.
 * v13: budgets that carry what is left over to the next month.
 * v14: budgets by week, quarter or year besides month. v15: an icon on categories the user added.
 * v16: who was paid, on entries made from a QR code. v17: payments nobody has confirmed yet.
 * v18: the day a member left their group, and what kind of row a group expense is.
 */
@Database(
    entities = [
        TransactionEntity::class,
        GroupEntity::class,
        MemberEntity::class,
        ContributionEntity::class,
        GroupExpenseEntity::class,
        ExpenseShareEntity::class,
        GuestPaymentEntity::class,
        CategoryEntity::class,
        BudgetEntity::class,
        DebtEntity::class,
        DebtPaymentEntity::class,
        SavingsGoalEntity::class,
        SavingsMoveEntity::class,
        WalletEntity::class,
        TransferEntity::class
    ],
    version = 18,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 8, to = 9),
        AutoMigration(from = 9, to = 10),
        AutoMigration(from = 11, to = 12),
        AutoMigration(from = 12, to = 13),
        AutoMigration(from = 13, to = 14),
        AutoMigration(from = 14, to = 15),
        AutoMigration(from = 15, to = 16),
        AutoMigration(from = 16, to = 17),
        AutoMigration(from = 17, to = 18)
    ]
)
abstract class FundMateDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao

    abstract fun groupDao(): GroupDao

    abstract fun memberDao(): MemberDao

    abstract fun contributionDao(): ContributionDao

    abstract fun groupExpenseDao(): GroupExpenseDao

    abstract fun categoryDao(): CategoryDao

    abstract fun backupDao(): BackupDao

    abstract fun budgetDao(): BudgetDao

    abstract fun debtDao(): DebtDao

    abstract fun savingsDao(): SavingsDao

    abstract fun walletDao(): WalletDao

    abstract fun transferDao(): TransferDao

    companion object {
        const val NAME = "fundmate.db"
    }
}
