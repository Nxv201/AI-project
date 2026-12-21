package com.nxv.fundmate.feature.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxv.fundmate.core.preferences.UiPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Whether the ledger shows the day list or the month calendar. Remembered across launches. */
@HiltViewModel
class LedgerViewModeViewModel @Inject constructor(private val preferences: UiPreferences) : ViewModel() {
    val viewMode: StateFlow<LedgerViewMode> = preferences.ledgerCalendar
        .map { if (it) LedgerViewMode.CALENDAR else LedgerViewMode.LIST }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LedgerViewMode.LIST)

    fun onChange(mode: LedgerViewMode) {
        viewModelScope.launch { preferences.setLedgerCalendar(mode == LedgerViewMode.CALENDAR) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
