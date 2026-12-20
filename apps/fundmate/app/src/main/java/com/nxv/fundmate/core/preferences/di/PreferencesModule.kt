package com.nxv.fundmate.core.preferences.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.nxv.fundmate.core.preferences.BudgetSettings
import com.nxv.fundmate.core.preferences.DataStoreBudgetSettings
import com.nxv.fundmate.core.preferences.DataStoreUiPreferences
import com.nxv.fundmate.core.preferences.UiPreferences
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface PreferencesModule {
    @Binds
    @Singleton
    fun bindUiPreferences(impl: DataStoreUiPreferences): UiPreferences

    @Binds
    @Singleton
    fun bindBudgetSettings(impl: DataStoreBudgetSettings): BudgetSettings

    companion object {
        private const val STORE_NAME = "ui_prefs"

        @Provides
        @Singleton
        fun provideUiDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
            PreferenceDataStoreFactory.create { context.preferencesDataStoreFile(STORE_NAME) }
    }
}
