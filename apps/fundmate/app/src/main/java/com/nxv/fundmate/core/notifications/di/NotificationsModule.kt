package com.nxv.fundmate.core.notifications.di

import com.nxv.fundmate.core.domain.BudgetNotifier
import com.nxv.fundmate.core.notifications.AndroidBudgetNotifier
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface NotificationsModule {
    @Binds
    fun bindBudgetNotifier(impl: AndroidBudgetNotifier): BudgetNotifier
}
