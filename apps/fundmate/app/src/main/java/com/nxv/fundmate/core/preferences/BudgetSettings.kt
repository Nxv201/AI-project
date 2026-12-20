package com.nxv.fundmate.core.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.nxv.fundmate.core.model.BudgetPeriod
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** How budget months are counted. Kept on the device like [UiPreferences]. */
interface BudgetSettings {
    /** The day a budget month starts, 1..[BudgetPeriod.MAX_START_DAY]; 1 (the calendar month) by default. */
    val startDay: Flow<Int>

    suspend fun setStartDay(day: Int)

    /** "Báo khi vượt ngân sách"; on by default. */
    val alertsEnabled: Flow<Boolean>

    suspend fun setAlertsEnabled(enabled: Boolean)
}

class DataStoreBudgetSettings @Inject constructor(private val store: DataStore<Preferences>) : BudgetSettings {
    override val startDay: Flow<Int> =
        store.data.map { (it[START_DAY] ?: 1).coerceIn(1, BudgetPeriod.MAX_START_DAY) }

    override suspend fun setStartDay(day: Int) {
        require(day in 1..BudgetPeriod.MAX_START_DAY) { "day must be 1..${BudgetPeriod.MAX_START_DAY}" }
        store.edit { it[START_DAY] = day }
    }

    override val alertsEnabled: Flow<Boolean> = store.data.map { it[ALERTS] ?: true }

    override suspend fun setAlertsEnabled(enabled: Boolean) {
        store.edit { it[ALERTS] = enabled }
    }

    private companion object {
        val START_DAY = intPreferencesKey("budget_start_day")
        val ALERTS = booleanPreferencesKey("budget_alerts")
    }
}
