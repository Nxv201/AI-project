package com.nxv.fundmate.testing

import com.nxv.fundmate.core.preferences.BudgetSettings
import kotlinx.coroutines.flow.MutableStateFlow

class FakeBudgetSettings(startDay: Int = 1, alerts: Boolean = true) : BudgetSettings {
    override val startDay = MutableStateFlow(startDay)
    override val alertsEnabled = MutableStateFlow(alerts)

    override suspend fun setAlertsEnabled(enabled: Boolean) {
        alertsEnabled.value = enabled
    }

    override suspend fun setStartDay(day: Int) {
        startDay.value = day
    }
}
