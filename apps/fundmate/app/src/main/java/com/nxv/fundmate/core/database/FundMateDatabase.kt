package com.nxv.fundmate.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import com.nxv.fundmate.core.database.dao.ContributionDao
import com.nxv.fundmate.core.database.dao.GroupDao
import com.nxv.fundmate.core.database.dao.GroupExpenseDao
import com.nxv.fundmate.core.database.dao.TransactionDao
import com.nxv.fundmate.core.database.entity.ContributionEntity
import com.nxv.fundmate.core.database.entity.ExpenseShareEntity
import com.nxv.fundmate.core.database.entity.GroupEntity
import com.nxv.fundmate.core.database.entity.GroupExpenseEntity
import com.nxv.fundmate.core.database.entity.GuestPaymentEntity
import com.nxv.fundmate.core.database.entity.MemberEntity
import com.nxv.fundmate.core.database.entity.TransactionEntity

/**
 * v1: personal ledger. v2: groups, members, contributions, group expenses and shares, plus the
 * foreign key from a personal entry to the contribution that created it. v3: guest payments.
 */
@Database(
    entities = [
        TransactionEntity::class,
        GroupEntity::class,
        MemberEntity::class,
        ContributionEntity::class,
        GroupExpenseEntity::class,
        ExpenseShareEntity::class,
        GuestPaymentEntity::class
    ],
    version = 3,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3)
    ]
)
abstract class FundMateDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao

    abstract fun groupDao(): GroupDao

    abstract fun contributionDao(): ContributionDao

    abstract fun groupExpenseDao(): GroupExpenseDao

    companion object {
        const val NAME = "fundmate.db"
    }
}
