package com.nxv.fundmate.testing

import com.nxv.fundmate.core.preferences.UiPreferences
import kotlinx.coroutines.flow.MutableStateFlow

class FakeUiPreferences(hidden: Boolean = false, calendar: Boolean = false) : UiPreferences {
    private val state = MutableStateFlow(hidden)
    override val balanceHidden = state

    override suspend fun setBalanceHidden(hidden: Boolean) {
        state.value = hidden
    }

    private val calendarState = MutableStateFlow(calendar)
    override val ledgerCalendar = calendarState

    override suspend fun setLedgerCalendar(calendar: Boolean) {
        calendarState.value = calendar
    }
}
