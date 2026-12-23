package com.nxv.fundmate.core.data.di

import com.nxv.fundmate.core.data.DebtRepository
import com.nxv.fundmate.core.data.GroupAdminRepository
import com.nxv.fundmate.core.data.GroupRepository
import com.nxv.fundmate.core.data.LedgerRepository
import com.nxv.fundmate.core.data.OfflineFirstDebtRepository
import com.nxv.fundmate.core.data.OfflineFirstGroupAdminRepository
import com.nxv.fundmate.core.data.OfflineFirstGroupRepository
import com.nxv.fundmate.core.data.OfflineFirstLedgerRepository
import com.nxv.fundmate.core.data.OfflineFirstSavingsRepository
import com.nxv.fundmate.core.data.OfflineFirstWalletRepository
import com.nxv.fundmate.core.data.SavingsRepository
import com.nxv.fundmate.core.data.SystemTimeProvider
import com.nxv.fundmate.core.data.TimeProvider
import com.nxv.fundmate.core.data.WalletRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface DataModule {
    @Binds
    @Singleton
    fun bindLedgerRepository(impl: OfflineFirstLedgerRepository): LedgerRepository

    @Binds
    @Singleton
    fun bindGroupRepository(impl: OfflineFirstGroupRepository): GroupRepository

    @Binds
    @Singleton
    fun bindGroupAdminRepository(impl: OfflineFirstGroupAdminRepository): GroupAdminRepository

    @Binds
    @Singleton
    fun bindDebtRepository(impl: OfflineFirstDebtRepository): DebtRepository

    @Binds
    @Singleton
    fun bindSavingsRepository(impl: OfflineFirstSavingsRepository): SavingsRepository

    @Binds
    @Singleton
    fun bindWalletRepository(impl: OfflineFirstWalletRepository): WalletRepository

    @Binds
    fun bindTimeProvider(impl: SystemTimeProvider): TimeProvider
}
