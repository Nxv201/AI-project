package com.nxv.fundmate.core.database.di

import android.content.Context
import androidx.room.Room
import com.nxv.fundmate.core.database.FundMateDatabase
import com.nxv.fundmate.core.database.MIGRATION_10_11
import com.nxv.fundmate.core.database.MIGRATION_7_8
import com.nxv.fundmate.core.database.SEED_DEFAULT_WALLET
import com.nxv.fundmate.core.database.dao.BackupDao
import com.nxv.fundmate.core.database.dao.BudgetDao
import com.nxv.fundmate.core.database.dao.CategoryDao
import com.nxv.fundmate.core.database.dao.ContributionDao
import com.nxv.fundmate.core.database.dao.DebtDao
import com.nxv.fundmate.core.database.dao.GroupDao
import com.nxv.fundmate.core.database.dao.GroupExpenseDao
import com.nxv.fundmate.core.database.dao.SavingsDao
import com.nxv.fundmate.core.database.dao.TransactionDao
import com.nxv.fundmate.core.database.dao.WalletDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
@Suppress("TooManyFunctions") // One provider per DAO.
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FundMateDatabase =
        Room.databaseBuilder(context, FundMateDatabase::class.java, FundMateDatabase.NAME)
            .addMigrations(MIGRATION_7_8, MIGRATION_10_11)
            .addCallback(SEED_DEFAULT_WALLET)
            .build()

    @Provides
    fun provideTransactionDao(database: FundMateDatabase): TransactionDao = database.transactionDao()

    @Provides
    fun provideGroupDao(database: FundMateDatabase): GroupDao = database.groupDao()

    @Provides
    fun provideContributionDao(database: FundMateDatabase): ContributionDao = database.contributionDao()

    @Provides
    fun provideGroupExpenseDao(database: FundMateDatabase): GroupExpenseDao = database.groupExpenseDao()

    @Provides
    fun provideCategoryDao(database: FundMateDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideBackupDao(database: FundMateDatabase): BackupDao = database.backupDao()

    @Provides
    fun provideBudgetDao(database: FundMateDatabase): BudgetDao = database.budgetDao()

    @Provides
    fun provideDebtDao(database: FundMateDatabase): DebtDao = database.debtDao()

    @Provides
    fun provideSavingsDao(database: FundMateDatabase): SavingsDao = database.savingsDao()

    @Provides
    fun provideWalletDao(database: FundMateDatabase): WalletDao = database.walletDao()
}
