package com.nxv.fundmate.testing

import com.nxv.fundmate.core.preferences.UiPreferences
import kotlinx.coroutines.flow.MutableStateFlow

class FakeUiPreferences(hidden: Boolean = false) : UiPreferences {
    private val state = MutableStateFlow(hidden)
    override val balanceHidden = state

    override suspend fun setBalanceHidden(hidden: Boolean) {
        state.value = hidden
    }
}
