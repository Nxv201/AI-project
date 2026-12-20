package com.nxv.fundmate.testing

import com.nxv.fundmate.core.preferences.BudgetSettings
import kotlinx.coroutines.flow.MutableStateFlow

class FakeBudgetSettings(startDay: Int = 1) : BudgetSettings {
    override val startDay = MutableStateFlow(startDay)

    override suspend fun setStartDay(day: Int) {
        startDay.value = day
    }
}
