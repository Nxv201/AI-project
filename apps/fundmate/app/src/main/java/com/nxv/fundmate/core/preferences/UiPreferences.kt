package com.nxv.fundmate.core.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Display-only settings kept on the device. Not part of the backup: they say how the app looks, not what it holds. */
interface UiPreferences {
    /** True when the balance card shows dots instead of amounts. Shown by default. */
    val balanceHidden: Flow<Boolean>

    suspend fun setBalanceHidden(hidden: Boolean)
}

class DataStoreUiPreferences @Inject constructor(private val store: DataStore<Preferences>) : UiPreferences {
    override val balanceHidden: Flow<Boolean> = store.data.map { it[BALANCE_HIDDEN] ?: false }

    override suspend fun setBalanceHidden(hidden: Boolean) {
        store.edit { it[BALANCE_HIDDEN] = hidden }
    }

    private companion object {
        val BALANCE_HIDDEN = booleanPreferencesKey("balance_hidden")
    }
}
