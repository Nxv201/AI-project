package com.nxv.fundmate.core.banking.di

import com.nxv.fundmate.core.banking.AndroidBankLauncher
import com.nxv.fundmate.core.payment.BankLauncher
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface BankingModule {
    @Binds
    fun bindBankLauncher(impl: AndroidBankLauncher): BankLauncher
}
